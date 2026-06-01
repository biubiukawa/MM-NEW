package com.minecraft.murdermystery.game;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.ArenaState;
import com.minecraft.murdermystery.arena.GamePlayer;
import com.minecraft.murdermystery.arena.Role;
import com.minecraft.murdermystery.database.PlayerStats;
import com.minecraft.murdermystery.utils.Logger;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class GameEndManager {
    private final MurderMysteryPlugin plugin;

    public GameEndManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }

    public enum EndReason {
        MURDERER_WIN_KILLED_ALL("杀手杀死了所有人。"),
        INNOCENT_WIN_KILLED_MURDERER("杀手已被阻止！"),
        TIME_UP("时间到！"),
        NOT_ENOUGH_PLAYERS("人数不足。竞技场强制结束！");

        private final String message;

        EndReason(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }
    }

    public void endGame(Arena arena, EndReason reason, GamePlayer hero) {
        arena.setState(ArenaState.ENDING);

        // Stop KReplay recording
        if (arena.getReplayId() != null) {
            try {
                if (Bukkit.getPluginManager().getPlugin("KReplay") != null || 
                    Bukkit.getPluginManager().getPlugin("AdvancedReplay") != null) {
                    me.jumper251.replay.api.ReplayAPI.getInstance().stopReplay(arena.getReplayId(), true);
                    com.minecraft.murdermystery.utils.Logger.info("Stopped recording replay for arena " + arena.getId() + " with ID: " + arena.getReplayId());
                }
            } catch (Exception e) {
                com.minecraft.murdermystery.utils.Logger.warning("Failed to stop replay for arena " + arena.getId() + ": " + e.getMessage());
            }
            arena.setReplayId(null);
        }

        // Use allGamePlayers to include players who quit during the game
        java.util.Map<java.util.UUID, GamePlayer> allPlayers = arena.getAllGamePlayers().isEmpty() 
            ? arena.getPlayers() 
            : arena.getAllGamePlayers();
        
        List<GamePlayer> murderers = allPlayers.values().stream()
            .filter(gp -> gp.getAssignedRole() == Role.MURDERER)
            .collect(Collectors.toList());
        
        List<GamePlayer> detectives = allPlayers.values().stream()
            .filter(gp -> gp.getAssignedRole() == Role.DETECTIVE)
            .collect(Collectors.toList());

        boolean murderersWin = reason == EndReason.MURDERER_WIN_KILLED_ALL;
        
        // Launch victory fireworks celebration
        if (murderersWin) {
            plugin.getVictoryFireworks().celebrateMurdererVictory(arena);
        } else if (reason == EndReason.INNOCENT_WIN_KILLED_MURDERER) {
            plugin.getVictoryFireworks().celebrateGoodGuysVictory(arena);
        }

        for (GamePlayer gp : arena.getPlayers().values()) {
            Player player = plugin.getServer().getPlayer(gp.getUuid());
            if (player == null) continue;

            boolean playerWin = (murderersWin && gp.getAssignedRole() == Role.MURDERER)
                             || (!murderersWin && gp.getAssignedRole() != Role.MURDERER);

            displayGameSummary(player, arena, reason, murderers, detectives, hero, playerWin);

            PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(gp.getUuid());
            if (stats != null) {
                // Update total games and wins
                stats.setTotalGames(stats.getTotalGames() + 1);
                if (playerWin) {
                    stats.setTotalWins(stats.getTotalWins() + 1);
                }
                
                // Update total kills, deaths, gold (from GamePlayer)
                stats.setTotalKills(stats.getTotalKills() + gp.getKills());
                stats.setTotalDeaths(stats.getTotalDeaths() + gp.getDeaths());
                stats.setTotalGold(stats.getTotalGold() + gp.getGoldCollected());
                
                // Update longest survival time
                long survivalTime = gp.getSurvivalTime();
                if (survivalTime > stats.getLongestSurvival()) {
                    stats.setLongestSurvival(survivalTime);
                }
                
                // Calculate rewards using RewardManager
                calculateAndApplyRewards(player, gp, arena, playerWin, stats);

                
                // Update role specific stats and Hypixel-style chance weights
                switch (gp.getAssignedRole()) {
                    case MURDERER:
                        stats.setMurdererGames(stats.getMurdererGames() + 1);
                        if (playerWin) stats.setMurdererWins(stats.getMurdererWins() + 1);
                        // Reset murderer weight, increase detective weight
                        stats.setMurdererChanceWeight(1);
                        stats.setDetectiveChanceWeight(stats.getDetectiveChanceWeight() + 1);
                        break;
                    case DETECTIVE:
                        stats.setDetectiveGames(stats.getDetectiveGames() + 1);
                        if (playerWin) stats.setDetectiveWins(stats.getDetectiveWins() + 1);
                        // Increase murderer weight, reset detective weight
                        stats.setMurdererChanceWeight(stats.getMurdererChanceWeight() + 1);
                        stats.setDetectiveChanceWeight(1);
                        break;
                    case INNOCENT:
                        stats.setInnocentGames(stats.getInnocentGames() + 1);
                        if (playerWin) stats.setInnocentWins(stats.getInnocentWins() + 1);
                        // Increase both weights
                        stats.setMurdererChanceWeight(stats.getMurdererChanceWeight() + 1);
                        stats.setDetectiveChanceWeight(stats.getDetectiveChanceWeight() + 1);
                        break;
                    default:
                        break;
                }

                // Save stats - 使用统一的安全保存与同步方法
                plugin.getArenaManager().saveAndSyncPlayerStats(gp.getUuid());
            }
            
            if (gp.isAlive()) {
                player.getInventory().clear();
                
                org.bukkit.inventory.ItemStack playAgain = plugin.getGameItemManager().createItem(
                    org.bukkit.Material.SLIME_BALL,
                    org.bukkit.ChatColor.translateAlternateColorCodes('&', "&a&l再来一局 &7(右键)"),
                    java.util.Arrays.asList(
                        org.bukkit.ChatColor.translateAlternateColorCodes('&', "&7立即匹配新游戏")
                    )
                );
                
                org.bukkit.inventory.ItemStack returnLobby = plugin.getGameItemManager().createItem(
                    org.bukkit.Material.RED_BED,
                    org.bukkit.ChatColor.translateAlternateColorCodes('&', "&c&l返回大厅 &7(右键)"),
                    java.util.Arrays.asList(
                        org.bukkit.ChatColor.translateAlternateColorCodes('&', "&7离开当前游戏并返回等待大厅")
                    )
                );
                
                player.getInventory().setItem(7, playAgain);
                player.getInventory().setItem(8, returnLobby);
                player.updateInventory();
            }
        }

        arena.broadcast(ChatColor.translateAlternateColorCodes('&',
            "&a&m--------------------------------------------------"));

        final int totalSeconds = plugin.getConfigManager().getMainConfig()
                .getInt("PostGame.EndingCountdown", 15);
        final String gameMode = arena.getGameMode();

        new BukkitRunnable() {
            int timeLeft = totalSeconds;

            @Override
            public void run() {
                if (timeLeft <= 0) {
                    cancel();
                    handlePostGame(arena, gameMode);
                    return;
                }
                for (GamePlayer gp : new ArrayList<>(arena.getPlayers().values())) {
                    Player p = plugin.getServer().getPlayer(gp.getUuid());
                    if (p != null && p.isOnline()) {
                        p.setLevel(timeLeft);
                        p.setExp(Math.min(1f, (float) timeLeft / totalSeconds));
                    }
                }
                timeLeft--;
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    private void handlePostGame(Arena arena, String gameMode) {
        boolean playAgain = plugin.getConfigManager().getMainConfig()
                .getBoolean("PostGame.PlayAgain", false);

        List<GamePlayer> arenaPlayers = new ArrayList<>(arena.getPlayers().values());

        plugin.getArenaManager().resetArena(arena);

        for (GamePlayer gp : arenaPlayers) {
            Player p = plugin.getServer().getPlayer(gp.getUuid());
            if (p == null || !p.isOnline()) continue;
            p.setLevel(0);
            p.setExp(0f);
            if (playAgain) {
                boolean joined = plugin.getArenaManager().joinBestArena(p, gameMode);
                if (!joined) {
                    // 再来一局失败，回退到返回大厅
                    Logger.warning("Player " + p.getName() + " failed to join another arena, sending to lobby");
                    sendPlayerToLobby(p);
                }
            } else {
                sendPlayerToLobby(p);
            }
        }
    }

    private void sendPlayerToLobby(Player player) {
        // 如果已经在 lobby 服务器，直接离开竞技场
        if (plugin.isLobbyServer()) {
            plugin.getArenaManager().leaveArena(player);
        } else {
            plugin.getArenaManager().sendToLobbyServer(player);
            // 延迟离开竞技场，确保 BungeeCord 消息已发送
            new BukkitRunnable() {
                @Override
                public void run() {
                    if (player.isOnline()) {
                        plugin.getArenaManager().leaveArena(player);
                    }
                }
            }.runTaskLater(plugin, 10L);
        }
    }

    private void sendToServer(Player player, String serverName) {
        try {
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF("Connect");
            out.writeUTF(serverName);
            player.sendPluginMessage(plugin, "BungeeCord", out.toByteArray());
        } catch (Exception e) {
            com.minecraft.murdermystery.utils.Logger.error("BungeeCord connect failed: " + e.getMessage());
        }
    }

    private void displayGameSummary(Player player, Arena arena, EndReason reason, 
                                    List<GamePlayer> murderers, List<GamePlayer> detectives, 
                                    GamePlayer hero, boolean playerWin) {
        
        player.sendMessage("");
        player.sendMessage(centerText("&a&m--------------------------------------------------"));
        player.sendMessage(centerText("&6&l密室杀手"));
        player.sendMessage("");

        String summary = reason.getMessage();
        player.sendMessage(centerText("&e" + summary));
        
        String winLoseMessage = playerWin ? "&a你赢了" : "&c你输了";
        player.sendMessage(centerText(winLoseMessage));
        player.sendMessage("");

        String detectiveList = detectives.stream()
            .map(gp -> {
                if (!gp.isAlive()) {
                    return "&m" + gp.getName() + "&r&7";
                } else {
                    return gp.getName();
                }
            })
            .collect(Collectors.joining("  "));
        if (detectiveList.isEmpty()) detectiveList = "无";
        
        player.sendMessage(centerText("&7侦探: " + detectiveList));

        String murdererList = murderers.stream()
            .map(gp -> {
                if (!gp.isAlive()) {
                    return "&m" + gp.getName() + "&r&7";
                } else {
                    return gp.getName();
                }
            })
            .collect(Collectors.joining("  "));
        if (murdererList.isEmpty()) murdererList = "无";
        
        player.sendMessage(centerText("&7杀手: " + murdererList));
            
        if (hero != null) {
            player.sendMessage(centerText("&b英雄: " + hero.getName()));
        }
        player.sendMessage("");
        player.sendMessage(centerText("&a&m--------------------------------------------------"));
    }

    private String centerText(String text) {
        String uncolored = ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&', text));
        int totalWidth = 53; // Approximate Minecraft chat line width character limit
        int textWidth = uncolored.length();
        int padWidth = (totalWidth - textWidth) / 2;
        
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < padWidth; i++) {
            builder.append(" ");
        }
        builder.append(ChatColor.translateAlternateColorCodes('&', text));
        return builder.toString();
    }

    public void sendDeathMessage(Arena arena, GamePlayer victim, GamePlayer killer, DeathCause cause) {
        if (cause == null) return;
        
        Player victimPlayer = plugin.getServer().getPlayer(victim.getUuid());
        Player killerPlayer = killer != null ? plugin.getServer().getPlayer(killer.getUuid()) : null;
        
        switch (cause) {
            case MURDERED:
                // 凶手击杀：只广播通用消息，不透露受害者身份
                arena.broadcast(ChatColor.translateAlternateColorCodes('&', "&c凶手杀死了一名玩家！"));
                
                if (victimPlayer != null) {
                    victimPlayer.sendTitle(
                        ChatColor.translateAlternateColorCodes('&', "&c&l你死了"),
                        ChatColor.translateAlternateColorCodes('&', "&7杀手杀了你！"),
                        10, 60, 20
                    );
                }
                break;
                
            case SHOT_BY_DETECTIVE:
                // 侦探击杀好人：不广播，只私聊双方
                if (victim.getRole() != Role.MURDERER) {
                    if (killerPlayer != null) {
                        killerPlayer.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                            "&c你错杀了一名无辜玩家 " + getPlayerName(victim) + "！"));
                    }
                    if (victimPlayer != null) {
                        victimPlayer.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                            "&c你被侦探误杀了！"));
                    }
                } else {
                    // 侦探击杀凶手：广播
                    arena.broadcast(ChatColor.translateAlternateColorCodes('&', 
                        "&b侦探 &7击杀了 &c凶手&7！"));
                }
                break;
                
            case SHOT_BY_INNOCENT:
                if (victim.getRole() == Role.MURDERER) {
                    // 好人击杀凶手：广播
                    arena.broadcast(ChatColor.translateAlternateColorCodes('&', 
                        "&a" + getPlayerName(killer) + " &7击杀了 &c凶手&7！"));
                } else {
                    // 好人误杀队友：不广播，只私聊双方
                    if (killerPlayer != null) {
                        killerPlayer.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                            "&c你错杀了一名无辜玩家 " + getPlayerName(victim) + "！"));
                    }
                    if (victimPlayer != null) {
                        victimPlayer.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                            "&c你被队友误杀了！"));
                    }
                }
                break;
                
            case TEAM_KILL_PENALTY:
                // 因误杀队友而受到的惩罚死亡
                if (victimPlayer != null) {
                    victimPlayer.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                        "&c由于错杀无辜玩家，你受到了惩罚并死亡！"));
                }
                break;
        }
    }

    private String getPlayerName(GamePlayer gp) {
        Player player = plugin.getServer().getPlayer(gp.getUuid());
        return player != null ? player.getName() : "Unknown";
    }

    public enum DeathCause {
        MURDERED,
        SHOT_BY_DETECTIVE,
        SHOT_BY_INNOCENT,
        TEAM_KILL_PENALTY
    }
    
    /**
     * 计算并应用奖励
     */
    private void calculateAndApplyRewards(Player player, GamePlayer gp, Arena arena, boolean playerWin, PlayerStats stats) {
        // Reward survival time
        long survivalSeconds = gp.getSurvivalTime() / 1000;
        plugin.getRewardManager().rewardSurvival(player, survivalSeconds);
        
        // Reward surviving to end
        if (gp.isAlive()) {
            plugin.getRewardManager().rewardSurviveToEnd(player);
        }
        
        // Reward game result
        boolean isDraw = false; // Can be extended for draw conditions
        plugin.getRewardManager().rewardGameResult(player, playerWin, isDraw, gp.getAssignedRole());
        
        // Role-specific rewards
        checkRoleSpecificRewards(player, gp, arena, playerWin);
        
        // Get reward summary
        com.minecraft.murdermystery.reward.RewardSummary summary = plugin.getRewardManager().getRewardSummary(player.getUniqueId());
        
        // Apply rewards to stats
        stats.addExperience(summary.getTotalExperience());
        stats.setCoins(stats.getCoins() + summary.getTotalCoins());
        
        // Display reward summary
        if (plugin.getConfigManager().getRewardsConfig().getBoolean("Display.ShowRewardSummary", true)) {
            displayRewardSummary(player, summary, stats);
        }
        
        // Clean up
        plugin.getRewardManager().clearPlayer(player.getUniqueId());
    }
    
    /**
     * 检查角色特定奖励
     */
    private void checkRoleSpecificRewards(Player player, GamePlayer gp, Arena arena, boolean playerWin) {
        java.util.Map<String, Object> conditions = new java.util.HashMap<>();
        
        switch (gp.getAssignedRole()) {
            case DETECTIVE:
                if (playerWin) {
                    // Count alive innocents
                    long aliveInnocents = arena.getPlayers().values().stream()
                        .filter(p -> p.isAlive() && p.getRole() == com.minecraft.murdermystery.arena.Role.INNOCENT)
                        .count();
                    conditions.put("MinInnocentsAlive", (int) aliveInnocents);
                    plugin.getRewardManager().rewardRoleSpecific(player, gp.getAssignedRole(), "ProtectInnocents", conditions);
                }
                break;
                
            case MURDERER:
                if (playerWin) {
                    // Quick victory check
                    long gameSeconds = (System.currentTimeMillis() - arena.getGameStartTime()) / 1000;
                    conditions.put("MaxSeconds", (int) gameSeconds);
                    plugin.getRewardManager().rewardRoleSpecific(player, gp.getAssignedRole(), "QuickVictory", conditions);
                    
                    // Perfect game (all killed, murderer alive)
                    if (gp.isAlive() && gp.getDeaths() == 0) {
                        plugin.getRewardManager().rewardSpecialEvent(player, "PerfectGame");
                    }
                }
                break;
                
            case INNOCENT:
                // Check for clutch kill (last innocent kills murderer)
                if (playerWin && gp.getKills() > 0) {
                    long aliveInnocentsAtEnd = arena.getPlayers().values().stream()
                        .filter(p -> p.isAlive() && (p.getRole() == com.minecraft.murdermystery.arena.Role.INNOCENT || 
                                                      p.getRole() == com.minecraft.murdermystery.arena.Role.DETECTIVE))
                        .count();
                    if (aliveInnocentsAtEnd == 1) {
                        plugin.getRewardManager().rewardSpecialEvent(player, "ClutchKill");
                    }
                }
                break;
                
            default:
                break;
        }
    }
    
    /**
     * 展示奖励汇总
     */
    private void displayRewardSummary(Player player, com.minecraft.murdermystery.reward.RewardSummary summary, PlayerStats stats) {
        if (!summary.hasRewards()) return;
        
        player.sendMessage("");
        player.sendMessage(ChatColor.translateAlternateColorCodes('&', "&6&l========== &e&l奖励汇总 &6&l=========="));
        player.sendMessage("");
        
        // Display each reward entry
        for (com.minecraft.murdermystery.reward.RewardSummary.RewardEntry entry : summary.getEntries()) {
            StringBuilder line = new StringBuilder("  &7• &f" + entry.getDescription() + " &8→ ");
            
            if (entry.hasExperience()) {
                String color = entry.getExperience() > 0 ? "&a" : "&c";
                line.append(color).append(entry.getExperience() > 0 ? "+" : "")
                    .append(entry.getExperience()).append(" &b经验 ");
            }
            
            if (entry.hasCoins()) {
                String color = entry.getCoins() > 0 ? "&a" : "&c";
                line.append(color).append(entry.getCoins() > 0 ? "+" : "")
                    .append(entry.getCoins()).append(" &e硬币");
            }
            
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', line.toString()));
        }
        
        player.sendMessage("");
        player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
            "  &6总计: &a+" + summary.getTotalExperience() + " &b经验 &7| &a+" + summary.getTotalCoins() + " &e硬币"));
        
        // Show new level if leveled up
        int oldLevel = stats.getLevel();
        int newExp = stats.getExperience();
        int newLevel = stats.getLevel();
        
        if (newLevel > oldLevel) {
            player.sendMessage("");
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "  &6&l★ &e&l等级提升! &6&l" + oldLevel + " &7→ &6&l" + newLevel + " &6&l★"));
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        }
        
        player.sendMessage("");
        player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
            "  &7当前等级: &6" + stats.getLevel() + " &8| &7经验: &b" + stats.getExperience() + "&7/&b" + stats.getExperienceForNextLevel()));
        player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
            "  &7硬币余额: &e" + stats.getCoins()));
        player.sendMessage(ChatColor.translateAlternateColorCodes('&', "&6&l================================"));
        player.sendMessage("");
    }
}
