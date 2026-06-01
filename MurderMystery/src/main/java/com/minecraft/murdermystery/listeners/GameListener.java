package com.minecraft.murdermystery.listeners;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.ArenaState;
import com.minecraft.murdermystery.arena.GamePlayer;
import com.minecraft.murdermystery.arena.Role;
import com.minecraft.murdermystery.game.GameEndManager;
import com.minecraft.murdermystery.utils.Logger;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.inventory.ItemStack;

public class GameListener implements Listener {
    private final MurderMysteryPlugin plugin;

    public GameListener(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        
        Player victim = (Player) event.getEntity();
        GamePlayer victimGP = plugin.getArenaManager().getGamePlayer(victim.getUniqueId());
        
        if (victimGP == null || victimGP.getArena() == null) return;
        Arena arena = victimGP.getArena();
        
        if (!arena.getState().isInGame()) {
            event.setCancelled(true);
            return;
        }

        if (!victimGP.isAlive() || victimGP.getRole() == Role.SPECTATOR) {
            event.setCancelled(true);
            return;
        }

        Player attacker = null;
        GamePlayer attackerGP = null;
        GameEndManager.DeathCause deathCause = null;

        if (event.getDamager() instanceof Player) {
            attacker = (Player) event.getDamager();
            attackerGP = plugin.getArenaManager().getGamePlayer(attacker.getUniqueId());
            
            if (attackerGP == null || !attackerGP.isAlive()) {
                event.setCancelled(true);
                return;
            }

            ItemStack weapon = attacker.getInventory().getItemInMainHand();
            boolean isThrownSword = event.getDamage() >= 50.0;
            
            if ((plugin.getGameItemManager().isMurdererSword(weapon) || isThrownSword) && attackerGP.getRole() == Role.MURDERER) {
                event.setDamage(100.0);
                deathCause = GameEndManager.DeathCause.MURDERED;
            } else {
                event.setCancelled(true);
                return;
            }
            
        } else if (event.getDamager() instanceof Arrow) {
            Arrow arrow = (Arrow) event.getDamager();
            
            if (arrow.getShooter() instanceof Player) {
                attacker = (Player) arrow.getShooter();
                attackerGP = plugin.getArenaManager().getGamePlayer(attacker.getUniqueId());
                
                if (attackerGP == null || !attackerGP.isAlive()) {
                    event.setCancelled(true);
                    return;
                }

                if (attackerGP.getRole() == Role.DETECTIVE) {
                    event.setDamage(100.0);
                    deathCause = GameEndManager.DeathCause.SHOT_BY_DETECTIVE;
                } else if (attackerGP.getRole() == Role.INNOCENT) {
                    event.setDamage(100.0);
                    deathCause = GameEndManager.DeathCause.SHOT_BY_INNOCENT;
                } else {
                    event.setCancelled(true);
                    return;
                }
                
                // If an innocent/detective shoots an innocent/detective, kill the shooter too
                if (victimGP.getRole() != Role.MURDERER && (attackerGP.getRole() == Role.DETECTIVE || attackerGP.getRole() == Role.INNOCENT)) {
                    attacker.sendTitle(
                        ChatColor.translateAlternateColorCodes('&', "&c你杀死了平民！"),
                        ChatColor.translateAlternateColorCodes('&', "&e作为惩罚，你也死亡了。"),
                        10, 70, 20
                    );
                    
                    victim.sendTitle(
                        ChatColor.translateAlternateColorCodes('&', "&c&l你死了"),
                        ChatColor.translateAlternateColorCodes('&', "&7被队友误杀！"),
                        10, 60, 20
                    );
                    
                    final Player finalAttacker = attacker;
                    final GamePlayer finalAttackerGP = attackerGP;
                    final Arena finalArena = arena;
                    
                    org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
                        if (finalAttackerGP.isAlive()) {
                            // Attacker kills themselves as punishment (self-kill)
                            handlePlayerDeath(finalAttacker, finalAttackerGP, null, null, finalArena, GameEndManager.DeathCause.TEAM_KILL_PENALTY);
                            // Check win conditions after attacker dies (important for team-kill scenarios)
                            checkWinConditions(finalArena, finalAttackerGP);
                        }
                    });
                }
            }
        }

        if (event.getFinalDamage() >= victim.getHealth() && event.getDamage() < 100.0) {
            // Only handle death here if it wasn't already handled by the instant kill logic
            event.setCancelled(true);
            handlePlayerDeath(victim, victimGP, attacker, attackerGP, arena, deathCause);
        } else if (event.getDamage() >= 100.0) {
            // For instant kills (sword/bow), we always handle death
            event.setCancelled(true);
            handlePlayerDeath(victim, victimGP, attacker, attackerGP, arena, deathCause);
        }
    }

    private void handlePlayerDeath(Player victim, GamePlayer victimGP, Player killer, 
                                   GamePlayer killerGP, Arena arena, GameEndManager.DeathCause cause) {
        
        victimGP.addDeath();
        victimGP.setRole(Role.SPECTATOR);
        
        // Reset kill streak for victim
        plugin.getRewardManager().resetKillStreak(victim.getUniqueId());
        
        victim.setGameMode(GameMode.ADVENTURE);
        victim.setAllowFlight(true);
        victim.setFlying(true);
        
        // Hide spectator from all players
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            p.hidePlayer(plugin, victim);
        }
        
        // Show other spectators to the new spectator if configured
        boolean seeOtherSpectators = plugin.getConfigManager().getMainConfig().getBoolean("Spectator.SeeOtherSpectators", true);
        if (seeOtherSpectators) {
            for (GamePlayer gp : arena.getPlayers().values()) {
                if (gp.getRole() == Role.SPECTATOR && !gp.getUuid().equals(victim.getUniqueId())) {
                    Player otherSpec = plugin.getServer().getPlayer(gp.getUuid());
                    if (otherSpec != null) {
                        victim.showPlayer(plugin, otherSpec);
                    }
                }
            }
        }
        
        // 检查是否持有侦探之弓并掉落（正义之弓不掉落）
        boolean dropBow = plugin.getConfigManager().getMainConfig()
            .getBoolean("Bow.Detective.DropOnDeath", true);
        if (dropBow) {
            boolean hasDetectiveBow = false;
            for (ItemStack item : victim.getInventory().getContents()) {
                if (item != null && plugin.getGameItemManager().isDetectiveBow(item)) {
                    hasDetectiveBow = true;
                    break;
                }
            }
            
            // 只掉落侦探之弓，正义之弓（用金锭购买）不掉落
            if (hasDetectiveBow) {
                ItemStack detectiveBow = plugin.getGameItemManager().createDetectiveBow();
                victim.getWorld().dropItemNaturally(victim.getLocation(), detectiveBow);
                arena.setDetectiveBowDropped(true);
                arena.setDetectiveBowLocation(victim.getLocation());
                
                giveDetectiveBowCompass(arena);
            }
        }
        
        victim.getInventory().clear();
        
        plugin.getGameItemManager().giveRoleItems(victim, victimGP, false);

        if (killerGP != null) {
            killerGP.setKills(killerGP.getKills() + 1);
            
            // Play knife kill effect if killed with melee weapon
            if (cause == GameEndManager.DeathCause.MURDERED) {
                com.minecraft.murdermystery.database.PlayerStats killerStats = 
                    plugin.getArenaManager().getPlayerStatsCache(killer.getUniqueId());
                if (killerStats != null) {
                    String selectedKnife = killerStats.getSelectedKnife();
                    plugin.getKnifeManager().playKillEffect(killer, victim, selectedKnife);
                }
            }
            
            // Reward kill
            boolean isTeamKill = (cause == GameEndManager.DeathCause.SHOT_BY_INNOCENT && victimGP.getRole() != Role.MURDERER) ||
                                 (cause == GameEndManager.DeathCause.SHOT_BY_DETECTIVE && victimGP.getRole() != Role.MURDERER);
            plugin.getRewardManager().rewardKill(killer, killerGP, arena.getId(), isTeamKill);
            
            // Special rewards
            if (cause == GameEndManager.DeathCause.SHOT_BY_INNOCENT && victimGP.getRole() == Role.MURDERER) {
                // Innocent killed murderer with bow
                plugin.getRewardManager().rewardSpecialEvent(killer, "DetectiveBow.KillMurdererWithBow");
            } else if (cause == GameEndManager.DeathCause.SHOT_BY_DETECTIVE && victimGP.getRole() == Role.MURDERER) {
                // Detective killed murderer with bow
                plugin.getRewardManager().rewardSpecialEvent(killer, "Detective.KillMurderer");
            }
        }

        plugin.getGameEndManager().sendDeathMessage(arena, victimGP, killerGP, cause);

        if (plugin.getCorpseManager() != null) {
            plugin.getCorpseManager().spawnCorpse(victim, victim.getLocation(), arena);
        }

        checkAndGiveMurdererCompass(arena);
        checkWinConditions(arena, killerGP);
    }

    private void checkWinConditions(Arena arena, GamePlayer lastKiller) {
        // 防止重复调用endGame（ArenaManager也会检查胜利条件）
        if (arena.getState() == ArenaState.ENDING) {
            return;
        }
        
        long aliveMurderers = arena.getPlayers().values().stream()
            .filter(gp -> gp.isAlive() && gp.getRole() == Role.MURDERER)
            .count();
        
        long aliveInnocents = arena.getPlayers().values().stream()
            .filter(gp -> gp.isAlive() && (gp.getRole() == Role.DETECTIVE || gp.getRole() == Role.INNOCENT))
            .count();

        if (aliveMurderers == 0) {
            plugin.getGameEndManager().endGame(arena, 
                GameEndManager.EndReason.INNOCENT_WIN_KILLED_MURDERER, lastKiller);
        } else if (aliveInnocents == 0) {
            plugin.getGameEndManager().endGame(arena, 
                GameEndManager.EndReason.MURDERER_WIN_KILLED_ALL, null);
        }
    }

    @EventHandler
    public void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        
        Player player = (Player) event.getEntity();
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        if (gp == null || gp.getArena() == null) return;
        
        if (!gp.getArena().getState().isInGame() || !gp.isAlive()) {
            event.setCancelled(true);
        }

        if (event.getCause() == EntityDamageEvent.DamageCause.FALL ||
            event.getCause() == EntityDamageEvent.DamageCause.VOID) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        if (gp != null && gp.getArena() != null) {
            event.setDeathMessage(null);
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        if (gp != null && gp.getArena() != null) {
            // Cancel ALL item drops for players in an arena unless specifically allowed
            event.setCancelled(true);
            
            if (gp.getArena().getState().isGameActive()) {
                ItemStack item = event.getItemDrop().getItemStack();
                
                // Only allow dropping detective bow if configured
                if (item.getType() == Material.BOW && plugin.getGameItemManager().isDetectiveBow(item)) {
                    boolean allowDrop = plugin.getConfigManager().getMainConfig()
                        .getBoolean("Bow.Detective.AllowDrop", false);
                    if (allowDrop) {
                        event.setCancelled(false);
                    }
                }
            }
        }
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        if (gp == null || gp.getArena() == null) return;
        
        // Prevent spectators and non-active players from interacting with the world
        if (gp.getRole() == Role.SPECTATOR || !gp.getArena().getState().isGameActive()) {
            event.setCancelled(true);
        }
        
        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) return;

        String displayName = ChatColor.stripColor(item.getItemMeta().getDisplayName());

        if (gp.getRole() == Role.MURDERER && plugin.getGameItemManager().isMurdererSword(item)) {
            if (event.getAction().name().contains("RIGHT")) {
                plugin.getThrowingSword().throwSword(player);
                event.setCancelled(true);
            }
            return;
        }

        // 快速开始物品
        if (plugin.getGameItemManager().isQuickStartItem(item)) {
            if (event.getAction().name().contains("RIGHT")) {
                Arena arena = gp.getArena();
                if (arena != null && (arena.getState() == ArenaState.WAITING || arena.getState() == ArenaState.STARTING)) {
                    if (arena.getCurrentCountdown() <= 5 && arena.getState() == ArenaState.STARTING) {
                        player.sendMessage("§c游戏倒计时已经很快了！");
                        // 收回物品
                        player.getInventory().setItem(event.getHand() == org.bukkit.inventory.EquipmentSlot.HAND ? 
                            player.getInventory().getHeldItemSlot() : 40, null);
                        event.setCancelled(true);
                        return;
                    }
                    if (arena.getPlayerCount() >= arena.getMinPlayers()) {
                        // 设置5秒倒计时
                        arena.setCurrentCountdown(5);
                        arena.setState(ArenaState.STARTING);
                        
                        // 立即更新所有人的经验条
                        for (GamePlayer gamePlayer : arena.getPlayers().values()) {
                            Player p = org.bukkit.Bukkit.getPlayer(gamePlayer.getUuid());
                            if (p != null && p.isOnline()) {
                                p.setLevel(5);
                            }
                        }
                        
                        arena.broadcast("§a" + player.getName() + " §e启动了快速开始！游戏将在 §65秒 §e后开始！");
                        
                        // 收回所有拥有此权限玩家的快速开始物品
                        for (GamePlayer gamePlayer : arena.getPlayers().values()) {
                            Player p = org.bukkit.Bukkit.getPlayer(gamePlayer.getUuid());
                            if (p != null && p.isOnline()) {
                                for (int i = 0; i < p.getInventory().getSize(); i++) {
                                    org.bukkit.inventory.ItemStack invItem = p.getInventory().getItem(i);
                                    if (plugin.getGameItemManager().isQuickStartItem(invItem)) {
                                        p.getInventory().setItem(i, null);
                                    }
                                }
                            }
                        }
                    } else {
                        player.sendMessage("§c人数不足，无法开始！(需要 " + arena.getMinPlayers() + " 人)");
                    }
                }
                event.setCancelled(true);
            }
            return;
        }

        if (item.getType() == Material.EMERALD && displayName.contains("商店")) {
            if (event.getAction().name().contains("RIGHT")) {
                plugin.getShopGUI().openMainShop(player);
                event.setCancelled(true);
            }
        }

        if (gp.getRole() == Role.SPECTATOR) {
            handleSpectatorInteraction(player, gp, item);
        }
        
        if (item.getType() == Material.RED_BED && displayName.contains("返回大厅")) {
            if (event.getAction().name().contains("RIGHT") || event.getAction().name().contains("LEFT")) {
                // If we're already on the lobby server, just leave the arena
                if (plugin.isLobbyServer()) {
                    plugin.getArenaManager().leaveArena(player);
                } else {
                    plugin.getArenaManager().sendToLobbyServer(player);
                    // Delay leaving the arena slightly to ensure BungeeCord message is sent
                    org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (player.isOnline()) {
                            plugin.getArenaManager().leaveArena(player);
                        }
                    }, 10L);
                }
                event.setCancelled(true);
            }
        }
        
        if (item.getType() == Material.SLIME_BALL && displayName.contains("再来一局")) {
            if (event.getAction().name().contains("RIGHT") || event.getAction().name().contains("LEFT")) {
                // 先保存游戏模式，因为 leaveArena 会把 gp.getArena() 设为 null
                String gameMode = gp.getArena() != null ? gp.getArena().getGameMode() : "CLASSIC";
                plugin.getArenaManager().leaveArena(player);
                boolean joined = plugin.getArenaManager().joinBestArena(player, gameMode);
                // joinBestArena 内部已处理失败时传送回大厅，这里只需记录结果
                if (!joined) {
                    Logger.info("Player " + player.getName() + " failed to join new arena, sent to lobby");
                }
                event.setCancelled(true);
            }
        }
    }

    private void handleSpectatorInteraction(Player player, GamePlayer gp, ItemStack item) {
        if (item.getType() == Material.COMPASS) {
            plugin.getGuiManager().openGUI(player, 
                new com.minecraft.murdermystery.gui.SpectatorTeleportGUI(player, plugin, gp.getArena()));
        } else if (item.getType() == Material.COMPARATOR) {
            plugin.getGuiManager().openGUI(player, 
                new com.minecraft.murdermystery.gui.SpectatorSettingsGUI(player, plugin));
        } else if (item.getType() == Material.SLIME_BALL) {
            // 先保存游戏模式，因为 leaveArena 会把 gp.getArena() 设为 null
            String gameMode = gp.getArena() != null ? gp.getArena().getGameMode() : "CLASSIC";
            plugin.getArenaManager().leaveArena(player);
            boolean joined = plugin.getArenaManager().joinBestArena(player, gameMode);
            // joinBestArena 内部已处理失败时传送回大厅，这里只需记录结果
            if (!joined) {
                Logger.info("Player " + player.getName() + " failed to join new arena, sent to lobby");
            }
        } else if (item.getType() == Material.RED_BED) {
            if (plugin.isLobbyServer()) {
                plugin.getArenaManager().leaveArena(player);
            } else {
                plugin.getArenaManager().sendToLobbyServer(player);
                // Delay leaving the arena slightly to ensure BungeeCord message is sent
                org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline()) {
                        plugin.getArenaManager().leaveArena(player);
                    }
                }, 10L);
            }
        }
    }

    @EventHandler
    public void onArrowPickup(PlayerPickupArrowEvent event) {
        Player player = event.getPlayer();
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        if (gp != null && gp.getArena() != null) {
            if (gp.getRole() == Role.DETECTIVE) {
                event.setCancelled(true);
            }
        }
    }
    
    @EventHandler
    public void onEntityPickupItem(org.bukkit.event.entity.EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        
        Player player = (Player) event.getEntity();
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        if (gp == null || gp.getArena() == null) return;
        
        ItemStack item = event.getItem().getItemStack();
        String displayName = item.hasItemMeta() && item.getItemMeta().hasDisplayName() ? 
            ChatColor.stripColor(item.getItemMeta().getDisplayName()) : "";
            
        if (plugin.getGameItemManager().isMurdererSword(item)) {
            event.setCancelled(true);
            return;
        }
        
        if (plugin.getGameItemManager().isDetectiveBow(item)) {
            // 旁观者不能捡起侦探之弓
            if (gp.getRole() == Role.SPECTATOR) {
                event.setCancelled(true);
                return;
            }
            
            String restriction = plugin.getConfigManager().getMainConfig()
                .getString("Bow.Detective.PickupRestriction", "NO_MURDERER");
            
            boolean canPickup = true;
            
            switch (restriction.toUpperCase()) {
                case "NO_MURDERER":
                    if (gp.getRole() == Role.MURDERER) {
                        canPickup = false;
                    }
                    break;
                    
                case "INNOCENT_ONLY":
                    if (gp.getRole() != Role.INNOCENT && gp.getRole() != Role.DETECTIVE) {
                        canPickup = false;
                    }
                    break;
                    
                case "ANYONE":
                    break;
                    
                default:
                    if (gp.getRole() == Role.MURDERER) {
                        canPickup = false;
                    }
                    break;
            }
            
            if (!canPickup) {
                event.setCancelled(true);
                // Set pickup delay to prevent spam
                event.getItem().setPickupDelay(20);
            } else {
                player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                    "&a你拾取了侦探之弓！保护好平民！"));
                
                // 移除背包中的正义之弓（如果有的话），确保只使用侦探之弓
                for (ItemStack invItem : player.getInventory().getContents()) {
                    if (invItem != null && plugin.getGameItemManager().isInnocentBow(invItem)) {
                        player.getInventory().remove(invItem);
                    }
                }
                
                // Reward picking up detective bow as innocent
                if (gp.getRole() == Role.INNOCENT) {
                    plugin.getRewardManager().rewardSpecialEvent(player, "DetectiveBow.PickupAsBystander");
                }
                
                // 给捡起侦探之弓的平民发放一支箭（无限附魔需要至少一支箭才能射出）
                boolean hasArrow = false;
                for (ItemStack invItem : player.getInventory().getContents()) {
                    if (invItem != null && invItem.getType() == Material.ARROW) {
                        hasArrow = true;
                        break;
                    }
                }
                if (!hasArrow) {
                    player.getInventory().setItem(7, new ItemStack(Material.ARROW, 1));
                }
                
                gp.getArena().setDetectiveBowDropped(false);
                gp.getArena().setDetectiveBowLocation(null);
                
                removeDetectiveBowCompass(gp.getArena());
            }
        }
    }
    
    private void giveDetectiveBowCompass(Arena arena) {
        for (GamePlayer gp : arena.getPlayers().values()) {
            if (gp.isAlive() && gp.getRole() == Role.INNOCENT) {
                Player player = plugin.getServer().getPlayer(gp.getUuid());
                if (player != null && player.isOnline()) {
                    ItemStack compass = plugin.getGameItemManager().createBowTrackerCompass();
                    player.getInventory().addItem(compass);
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                        "&e侦探之弓已掉落！使用指南针追踪它的位置！"));
                }
            }
        }
    }
    
    private void removeDetectiveBowCompass(Arena arena) {
        for (GamePlayer gp : arena.getPlayers().values()) {
            if (gp.isAlive()) {
                Player player = plugin.getServer().getPlayer(gp.getUuid());
                if (player != null && player.isOnline()) {
                    for (ItemStack item : player.getInventory().getContents()) {
                        if (item != null && plugin.getGameItemManager().isBowTrackerCompass(item)) {
                            player.getInventory().remove(item);
                        }
                    }
                }
            }
        }
    }
    
    private void checkAndGiveMurdererCompass(Arena arena) {
        long aliveGoodGuys = arena.getPlayers().values().stream()
            .filter(gp -> gp.isAlive() && (gp.getRole() == Role.INNOCENT || gp.getRole() == Role.DETECTIVE))
            .count();
        
        long aliveMurderers = arena.getPlayers().values().stream()
            .filter(gp -> gp.isAlive() && gp.getRole() == Role.MURDERER)
            .count();
        
        if (aliveGoodGuys == 1 && aliveMurderers >= 1) {
            GamePlayer lastGoodGuy = arena.getPlayers().values().stream()
                .filter(gp -> gp.isAlive() && (gp.getRole() == Role.INNOCENT || gp.getRole() == Role.DETECTIVE))
                .findFirst()
                .orElse(null);
            
            if (lastGoodGuy != null) {
                for (GamePlayer gp : arena.getPlayers().values()) {
                    if (gp.isAlive() && gp.getRole() == Role.MURDERER) {
                        Player murderer = plugin.getServer().getPlayer(gp.getUuid());
                        if (murderer != null && murderer.isOnline()) {
                            boolean alreadyHasTracker = false;
                            for (ItemStack item : murderer.getInventory().getContents()) {
                                if (item != null && plugin.getGameItemManager().isPlayerTrackerCompass(item)) {
                                    alreadyHasTracker = true;
                                    break;
                                }
                            }
                            
                            if (!alreadyHasTracker) {
                                ItemStack compass = plugin.getGameItemManager().createPlayerTrackerCompass();
                                murderer.getInventory().setItem(4, compass);
                                murderer.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                                    "&c最后一名好人！使用指南针追踪他的位置！"));
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onBlockBreak(org.bukkit.event.block.BlockBreakEvent event) {
        Player player = event.getPlayer();
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        if (gp != null && gp.getArena() != null) {
            if (!player.hasPermission("murdermystery.setup")) {
                event.setCancelled(true);
            } else if (!plugin.getSetupToolManager().isInToolSession(player)) {
                // If they are admin but not in setup mode, we still cancel breaking map blocks
                event.setCancelled(true);
            }
        }
    }
    
    @EventHandler
    public void onBlockPlace(org.bukkit.event.block.BlockPlaceEvent event) {
        Player player = event.getPlayer();
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        if (gp != null && gp.getArena() != null) {
            if (!player.hasPermission("murdermystery.setup")) {
                event.setCancelled(true);
            }
        }
    }
    
    @EventHandler
    public void onInventoryClick(org.bukkit.event.inventory.InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        if (gp != null && gp.getArena() != null) {
            // Lock inventory completely in waiting/starting/ending or if spectator
            if (!gp.getArena().getState().isInGame() || gp.getRole() == Role.SPECTATOR) {
                event.setCancelled(true);
                return;
            }
            
            // In-game, prevent moving all game items to maintain slot positions
            ItemStack currentItem = event.getCurrentItem();
            ItemStack cursorItem = event.getCursor();
            
            // Check current item
            if (currentItem != null && isGameItem(currentItem)) {
                event.setCancelled(true);
                return;
            }
            
            // Check cursor item
            if (cursorItem != null && isGameItem(cursorItem)) {
                event.setCancelled(true);
                return;
            }
        }
    }
    
    private boolean isGameItem(ItemStack item) {
        if (item == null || !item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) {
            return false;
        }
        
        String name = ChatColor.stripColor(item.getItemMeta().getDisplayName());
        
        // Check for all game-related items that should not be moved
        return name.contains("追踪器") || 
               name.contains("返回大厅") || 
               name.contains("再来一局") ||
               name.contains("商店") ||
               name.contains("快速开始") ||
               plugin.getGameItemManager().isMurdererSword(item) ||
               plugin.getGameItemManager().isDetectiveBow(item) ||
               plugin.getGameItemManager().isInnocentBow(item) ||
               plugin.getGameItemManager().isPlayerTrackerCompass(item) ||
               plugin.getGameItemManager().isBowTrackerCompass(item);
    }
}
