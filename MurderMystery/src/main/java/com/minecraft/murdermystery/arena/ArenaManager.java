package com.minecraft.murdermystery.arena;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.database.PlayerStats;
import com.minecraft.murdermystery.utils.Logger;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class ArenaManager {
    
    private final MurderMysteryPlugin plugin;
    private final Map<String, Arena> arenas;
    private final Map<UUID, GamePlayer> players;
    private final Map<UUID, PlayerStats> statsCache;
    private final Map<UUID, PlayerStats> baselineStatsCache; // 存储玩家加入时的原始DB值，用于计算增量
    private final Map<String, Map<String, Object>> remoteArenas;
    private final Map<UUID, String> pendingJoins;
    
    private BukkitTask updateTask;
    private final Random random = new Random();
    
    public ArenaManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
        this.arenas = new ConcurrentHashMap<>();
        this.players = new ConcurrentHashMap<>();
        this.statsCache = new ConcurrentHashMap<>();
        this.baselineStatsCache = new ConcurrentHashMap<>();
        this.remoteArenas = new ConcurrentHashMap<>();
        this.pendingJoins = new ConcurrentHashMap<>();
    }
    
    public void initialize() {
        if (plugin.isLobbyServer()) {
            Logger.info("Lobby server detected - skipping local arena loading, using Redis remote arenas only.");
        } else {
            loadArenas();
        }
        startUpdateTask();
        startRedisPublishTask();
        Logger.success("ArenaManager initialized with " + arenas.size() + " arenas");
    }
    
    private void startRedisPublishTask() {
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            if (plugin.getRedisManager() != null && plugin.getRedisManager().isConnected()) {
                // Publish local arenas to Redis
                for (Arena arena : arenas.values()) {
                    if (arena.isActive()) {
                        plugin.getRedisManager().publishArenaUpdate(arena);
                    }
                }
                
                // Cleanup stale remote arenas (older than 10 seconds)
                long now = System.currentTimeMillis();
                remoteArenas.entrySet().removeIf(entry -> {
                    Map<String, Object> data = entry.getValue();
                    Number timestamp = (Number) data.get("timestamp");
                    if (timestamp == null) return true;
                    return (now - timestamp.longValue()) > 10000;
                });
            }
        }, 40L, 40L); // Publish every 2 seconds
    }
    
    private void loadArenas() {
        ConfigurationSection arenasSection = plugin.getConfigManager().getArenasConfig()
                .getConfigurationSection("arenas");
        
        if (arenasSection == null) {
            Logger.warning("No arenas configured!");
            return;
        }
        
        for (String arenaId : arenasSection.getKeys(false)) {
            try {
                ConfigurationSection arenaSection = arenasSection.getConfigurationSection(arenaId);
                if (arenaSection == null) continue;
                
                String mapName = arenaSection.getString("mapName", arenaId);
                Arena arena = new Arena(arenaId, mapName, plugin);
                
                arena.setMinPlayers(arenaSection.getInt("minPlayers", 2));
                arena.setMaxPlayers(arenaSection.getInt("maxPlayers", 16));
                arena.setStartingCountdown(arenaSection.getInt("startingCountdown", 20));
                arena.setGameTime(arenaSection.getInt("gameTime", 300));
                arena.setGameMode(arenaSection.getString("gameMode", "CLASSIC"));
                
                String displayName = arenaSection.getString("displayName", mapName);
                arena.setDisplayName(displayName);
                arena.setActive(arenaSection.getBoolean("active", false));
                
                String uuidStr = arenaSection.getString("arenaUUID");
                boolean needsSave = false;
                if (uuidStr != null && !uuidStr.isEmpty()) {
                    try { 
                        arena.setArenaUUID(UUID.fromString(uuidStr)); 
                    } catch (Exception e) {
                        Logger.warning("Invalid UUID for arena " + arenaId + ", generating new one");
                        UUID newUUID = UUID.randomUUID();
                        arena.setArenaUUID(newUUID);
                        arenaSection.set("arenaUUID", newUUID.toString());
                        needsSave = true;
                    }
                } else {
                    UUID newUUID = UUID.randomUUID();
                    arena.setArenaUUID(newUUID);
                    arenaSection.set("arenaUUID", newUUID.toString());
                    needsSave = true;
                    Logger.info("Generated new UUID for arena " + arenaId + ": " + newUUID);
                }
                
                if (needsSave) {
                    plugin.getConfigManager().saveArenasConfig();
                }
                
                if (arenaSection.contains("lobbySpawn")) {
                    ArenaLocation lobbySpawn = ArenaLocation.deserialize(arenaSection.getString("lobbySpawn"));
                    arena.setLobbySpawn(lobbySpawn);
                }
                
                if (arenaSection.contains("spectatorSpawn")) {
                    ArenaLocation spectatorSpawn = ArenaLocation.deserialize(arenaSection.getString("spectatorSpawn"));
                    arena.setSpectatorSpawn(spectatorSpawn);
                }
                
                if (arenaSection.contains("spawnPoints")) {
                    List<Map<?, ?>> spawnPoints = arenaSection.getMapList("spawnPoints");
                    for (Map<?, ?> map : spawnPoints) {
                        try {
                            String worldName = (String) map.get("world");
                            double x = ((Number) map.get("x")).doubleValue();
                            double y = ((Number) map.get("y")).doubleValue();
                            double z = ((Number) map.get("z")).doubleValue();
                            float yaw = ((Number) map.get("yaw")).floatValue();
                            float pitch = ((Number) map.get("pitch")).floatValue();
                            arena.getSpawnPoints().add(new ArenaLocation(worldName, x, y, z, yaw, pitch));
                        } catch (Exception ignored) {}
                    }
                }
                
                if (arenaSection.contains("goldSpawnPoints")) {
                    List<Map<?, ?>> goldPoints = arenaSection.getMapList("goldSpawnPoints");
                    for (Map<?, ?> map : goldPoints) {
                        try {
                            String worldName = (String) map.get("world");
                            double x = ((Number) map.get("x")).doubleValue();
                            double y = ((Number) map.get("y")).doubleValue();
                            double z = ((Number) map.get("z")).doubleValue();
                            float yaw = ((Number) map.get("yaw")).floatValue();
                            float pitch = ((Number) map.get("pitch")).floatValue();
                            arena.getGoldSpawnPoints().add(new ArenaLocation(worldName, x, y, z, yaw, pitch));
                        } catch (Exception ignored) {}
                    }
                }
                
                arenas.put(arenaId, arena);
                Logger.info("Loaded arena: " + arenaId + " (" + mapName + ")");
            } catch (Exception e) {
                Logger.error("Failed to load arena " + arenaId + ": " + e.getMessage());
            }
        }
    }
    
    private void startUpdateTask() {
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Arena arena : arenas.values()) {
                updateArenaState(arena);
            }
        }, 20L, 20L);
    }
    
    private void updateArenaState(Arena arena) {
        switch (arena.getState()) {
            case WAITING:
                if (arena.canStart()) {
                    arena.setState(ArenaState.STARTING);
                    arena.setCurrentCountdown(arena.getStartingCountdown());
                }
                
                int totalPlayersWaiting = arena.getPlayerCount();
                int murderersWaiting = calculateMurdererCount(totalPlayersWaiting, arena.getGameMode());
                int detectivesWaiting = calculateDetectiveCount(totalPlayersWaiting, arena.getGameMode());
                
                for (GamePlayer gp : arena.getPlayers().values()) {
                    Player p = Bukkit.getPlayer(gp.getUuid());
                    if (p != null && p.isOnline()) {
                        plugin.getScoreboardManager().updateScoreboard(p, arena);
                    }
                }
                
                for (GamePlayer gp : arena.getPlayers().values()) {
                    Player p = Bukkit.getPlayer(gp.getUuid());
                    if (p != null && p.isOnline()) {
                        // Display action bar even in WAITING state
                        String probBar = buildRoleProbabilityBar(
                                gp.getUuid(), arena,
                                murderersWaiting, detectivesWaiting);
                        p.spigot().sendMessage(
                            net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                            net.md_5.bungee.api.chat.TextComponent.fromLegacyText(probBar));
                            
                        plugin.getScoreboardManager().updateScoreboard(p, arena);
                        plugin.getScoreboardManager().updateTabList(p, arena);
                    }
                }
                break;
                
            case STARTING:
                int countdown = arena.getCurrentCountdown() - 1;
                arena.setCurrentCountdown(countdown);

                float xpFraction = arena.getStartingCountdown() > 0
                        ? Math.min(1f, Math.max(0f, (float) countdown / arena.getStartingCountdown())) : 0f;
                int totalPlayersNow = arena.getPlayerCount();
                int murderersNeeded  = calculateMurdererCount(totalPlayersNow, arena.getGameMode());
                int detectivesNeeded = calculateDetectiveCount(totalPlayersNow, arena.getGameMode());
                
                for (GamePlayer gpXp : arena.getPlayers().values()) {
                    Player pXp = Bukkit.getPlayer(gpXp.getUuid());
                    if (pXp != null && pXp.isOnline()) {
                        pXp.setLevel(Math.max(0, countdown));
                        pXp.setExp(xpFraction);
                        String probBar = buildRoleProbabilityBar(
                                gpXp.getUuid(), arena,
                                murderersNeeded, detectivesNeeded);
                        pXp.spigot().sendMessage(
                            net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                            net.md_5.bungee.api.chat.TextComponent.fromLegacyText(probBar));
                            
                        plugin.getScoreboardManager().updateScoreboard(pXp, arena);
                        plugin.getScoreboardManager().updateTabList(pXp, arena);
                    }
                }

                if (countdown <= 0 || arena.getPlayerCount() >= arena.getMaxPlayers()) {
                    startGame(arena);
                } else if (arena.getPlayerCount() < arena.getMinPlayers()) {
                    arena.setState(ArenaState.WAITING);
                    arena.broadcast("§c人数不足，等待更多玩家...");
                    for (GamePlayer gpRst : arena.getPlayers().values()) {
                        Player pRst = Bukkit.getPlayer(gpRst.getUuid());
                        if (pRst != null && pRst.isOnline()) { pRst.setLevel(0); pRst.setExp(0f); }
                    }
                } else if (countdown == 10 || countdown == 5 || countdown <= 3) {
                    arena.broadcast("§e游戏将在 §6" + countdown + " §e秒后开始！");
                }
                break;
                
            case IN_GAME:
                // Update scoreboards
                for (GamePlayer gp : arena.getPlayers().values()) {
                    Player p = Bukkit.getPlayer(gp.getUuid());
                    if (p != null && p.isOnline()) {
                        plugin.getScoreboardManager().updateScoreboard(p, arena);
                        plugin.getScoreboardManager().updateTabList(p, arena);
                    }
                }
                
                if (arena.getGameStartTime() > 0) {
                    long elapsed = (System.currentTimeMillis() - arena.getGameStartTime()) / 1000L;
                    if (elapsed >= arena.getGameTime()) {
                        plugin.getGameEndManager().endGame(arena,
                            com.minecraft.murdermystery.game.GameEndManager.EndReason.TIME_UP, null);
                    }
                }
                break;
                
            case ENDING:
                // Update scoreboards
                for (GamePlayer gp : arena.getPlayers().values()) {
                    Player p = Bukkit.getPlayer(gp.getUuid());
                    if (p != null && p.isOnline()) {
                        plugin.getScoreboardManager().updateScoreboard(p, arena);
                        plugin.getScoreboardManager().updateTabList(p, arena);
                    }
                }
                break;
                
            case RESETTING:
                break;
        }
    }
    
    private void startGame(Arena arena) {
        arena.setState(ArenaState.IN_GAME);
        long gameStartTime = System.currentTimeMillis();
        arena.setGameStartTime(gameStartTime);
        arena.broadcast("§a游戏开始！");
        
        // Start KReplay recording
        try {
            if (Bukkit.getPluginManager().getPlugin("KReplay") != null || 
                Bukkit.getPluginManager().getPlugin("AdvancedReplay") != null) {
                
                String replayName = "MM_" + arena.getId() + "_" + System.currentTimeMillis();
                arena.setReplayId(replayName);
                
                List<Player> arenaPlayers = new ArrayList<>();
                for (GamePlayer gp : arena.getPlayers().values()) {
                    Player p = Bukkit.getPlayer(gp.getUuid());
                    if (p != null && p.isOnline()) {
                        arenaPlayers.add(p);
                    }
                }
                
                String worldName = arena.getSpawnPoints().isEmpty() ? arena.getMapName() : arena.getSpawnPoints().get(0).getWorldName();
                me.jumper251.replay.api.ReplayAPI.getInstance().recordReplay(replayName, Bukkit.getConsoleSender(), arenaPlayers, worldName);
                com.minecraft.murdermystery.utils.Logger.info("Started recording replay for arena " + arena.getId() + " with ID: " + replayName);
            }
        } catch (Exception e) {
            com.minecraft.murdermystery.utils.Logger.warning("Failed to start replay for arena " + arena.getId() + ": " + e.getMessage());
        }
        
        assignRoles(arena);
        
        // Track all players at game start (including those who may quit later)
        // Also set joinTime to game start time (not arena join time)
        arena.getAllGamePlayers().clear();
        for (GamePlayer gp : arena.getPlayers().values()) {
            gp.setJoinTime(gameStartTime); // Set survival time start point
            arena.getAllGamePlayers().put(gp.getUuid(), gp);
        }
        
        teleportPlayers(arena);
        
        // Initialize reward tracking for all players
        for (GamePlayer gp : arena.getPlayers().values()) {
            plugin.getRewardManager().initializePlayer(gp.getUuid());
        }
        
        // Clear arena-specific tracking
        plugin.getRewardManager().clearArenaTracking(arena.getId());
        
        // Give items immediately, except for the murderer's sword
        for (GamePlayer gp : arena.getPlayers().values()) {
            Player player = Bukkit.getPlayer(gp.getUuid());
            if (player != null && player.isOnline()) {
                plugin.getGameItemManager().giveRoleItems(player, gp, false);
            }
        }
        
        // Handle murderer sword delay
        int swordDelay = plugin.getConfigManager().getMainConfig().getInt("Game.SwordDelay", 5);
        if (swordDelay > 0) {
            new org.bukkit.scheduler.BukkitRunnable() {
                int timeLeft = swordDelay;

                @Override
                public void run() {
                    if (!arena.getState().isInGame()) {
                        cancel();
                        return;
                    }

                    if (timeLeft > 0) {
                        if (timeLeft <= 5) {
                            arena.broadcast("§e凶手将在 §c" + timeLeft + " §e秒后获得武器！");
                        }
                        timeLeft--;
                    } else {
                        arena.broadcast("§c凶手已获得武器！");
                        for (GamePlayer gp : arena.getPlayers().values()) {
                            if (gp.getRole() == Role.MURDERER) {
                                Player player = Bukkit.getPlayer(gp.getUuid());
                                if (player != null && player.isOnline()) {
                                    plugin.getGameItemManager().giveMurdererItems(player);
                                }
                            }
                        }
                        cancel();
                    }
                }
            }.runTaskTimer(plugin, 0L, 20L);
        } else {
            for (GamePlayer gp : arena.getPlayers().values()) {
                if (gp.getRole() == Role.MURDERER) {
                    Player player = Bukkit.getPlayer(gp.getUuid());
                    if (player != null && player.isOnline()) {
                        plugin.getGameItemManager().giveMurdererItems(player);
                    }
                }
            }
        }
        
        com.minecraft.murdermystery.game.CompassTracker tracker = 
            new com.minecraft.murdermystery.game.CompassTracker(plugin, arena);
        tracker.runTaskTimer(plugin, 20L, 20L);

        plugin.getGoldSpawnManager().startGoldSpawning(arena);
    }
    
    private void assignRoles(Arena arena) {
        List<GamePlayer> availablePlayers = new ArrayList<>(arena.getPlayers().values());
        
        int totalPlayers = availablePlayers.size();
        String gameMode = arena.getGameMode();
        
        int murdererCount = calculateMurdererCount(totalPlayers, gameMode);
        int detectiveCount = calculateDetectiveCount(totalPlayers, gameMode);
        
        // 分配凶手 (加权随机)
        for (int i = 0; i < murdererCount && !availablePlayers.isEmpty(); i++) {
            GamePlayer selected = selectByWeight(availablePlayers, Role.MURDERER);
            selected.setRole(Role.MURDERER);
            selected.setAssignedRole(Role.MURDERER);
            availablePlayers.remove(selected);
        }
        
        // 分配侦探 (加权随机)
        for (int i = 0; i < detectiveCount && !availablePlayers.isEmpty(); i++) {
            GamePlayer selected = selectByWeight(availablePlayers, Role.DETECTIVE);
            selected.setRole(Role.DETECTIVE);
            selected.setAssignedRole(Role.DETECTIVE);
            availablePlayers.remove(selected);
        }
        
        // 剩余的玩家全部为平民
        for (GamePlayer gp : availablePlayers) {
            gp.setRole(Role.INNOCENT);
            gp.setAssignedRole(Role.INNOCENT);
        }
        
        arena.setMurdererCount(murdererCount);
        arena.setDetectiveCount(detectiveCount);

        for (GamePlayer gp : arena.getPlayers().values()) {
            Player p = Bukkit.getPlayer(gp.getUuid());
            if (p == null) continue;
            switch (gp.getRole()) {
                case MURDERER:
                    p.sendTitle("§c§l凶手", "§7消灭所有人，不被发现！", 10, 70, 20);
                    p.sendMessage("§c§l你是凶手！§7消灭所有人但不被发现。");
                    break;
                case DETECTIVE:
                    p.sendTitle("§b§l侦探", "§7找出并阻止凶手！", 10, 70, 20);
                    p.sendMessage("§b§l你是侦探！§7找出并阻止凶手。");
                    break;
                case INNOCENT:
                    p.sendTitle("§a§l平民", "§7生存下去，揭露凶手！", 10, 70, 20);
                    p.sendMessage("§a§l你是平民！§7生存下去并揭露凶手。");
                    break;
                default:
                    break;
            }
        }
    }

    private GamePlayer selectByWeight(List<GamePlayer> players, Role role) {
        double totalWeight = 0;
        Map<GamePlayer, Double> weights = new HashMap<>();
        
        for (GamePlayer gp : players) {
            com.minecraft.murdermystery.database.PlayerStats stats = getPlayerStatsCache(gp.getUuid());
            
            double w = 1.0;
            if (stats != null) {
                if (role == Role.MURDERER) {
                    w = stats.getMurdererChanceWeight();
                } else if (role == Role.DETECTIVE) {
                    w = stats.getDetectiveChanceWeight();
                }
            }
            
            weights.put(gp, w);
            totalWeight += w;
        }
        
        double r = random.nextDouble() * totalWeight;
        double countWeight = 0;
        for (Map.Entry<GamePlayer, Double> entry : weights.entrySet()) {
            countWeight += entry.getValue();
            if (countWeight >= r) {
                return entry.getKey();
            }
        }
        return players.get(players.size() - 1);
    }
    
    /**
     * 在等待阶段 Action Bar 显示当前玩家被匹配到各职业的概率。
     * 算法 (Hypixel 机制)：每个玩家对每个职业持有一个累积权重
     *   - 初始权重 = 1
     *   - 如果本局为平民，下局杀手和侦探权重各 +1
     *   - 如果本局为杀手，下局杀手权重重置为 1
     *   - 如果本局为侦探，下局侦探权重重置为 1
     * 最终概率 = 自己权重 / 全场玩家相同职业权重之和
     */
    private String buildRoleProbabilityBar(UUID uuid, Arena arena,
                                           int murderCount, int detectiveCount) {
        double totalWM = 0;
        double totalWD = 0;
        double myWM = 0;
        double myWD = 0;

        for (GamePlayer gp : arena.getPlayers().values()) {
            com.minecraft.murdermystery.database.PlayerStats stats = getPlayerStatsCache(gp.getUuid());
            
            double wM = stats != null ? stats.getMurdererChanceWeight() : 1.0;
            double wD = stats != null ? stats.getDetectiveChanceWeight() : 1.0;

            totalWM += wM;
            totalWD += wD;

            if (gp.getUuid().equals(uuid)) {
                myWM = wM;
                myWD = wD;
            }
        }

        double pM = totalWM > 0 ? (myWM / totalWM) * murderCount : 0;
        double pD = totalWD > 0 ? (myWD / totalWD) * detectiveCount : 0;
        
        // 防止概率超过100%
        pM = Math.min(1.0, pM);
        pD = Math.min(1.0, pD);

        int pmPct = (int) Math.round(pM * 100);
        int pdPct = (int) Math.round(pD * 100);

        return "§c凶手 " + pmPct + "% §8| §b侦探 " + pdPct + "%";
    }

    private int calculateMurdererCount(int totalPlayers, String gameMode) {
        if (totalPlayers < 2) return 0;
        
        // Double mode (MULTI) has 2x murderers
        boolean isDoubleMode = "MULTI".equalsIgnoreCase(gameMode);
        int multiplier = isDoubleMode ? 2 : 1;
        
        int baseCount;
        if (totalPlayers <= 5) baseCount = 1;
        else if (totalPlayers <= 10) baseCount = 2;
        else if (totalPlayers <= 15) baseCount = 3;
        else baseCount = Math.max(1, totalPlayers / 5);
        
        return Math.min(baseCount * multiplier, totalPlayers - 1);
    }
    
    private int calculateDetectiveCount(int totalPlayers, String gameMode) {
        if (totalPlayers < 3) return 0;
        
        // Double mode (MULTI) has 2x detectives
        boolean isDoubleMode = "MULTI".equalsIgnoreCase(gameMode);
        int multiplier = isDoubleMode ? 2 : 1;
        
        int baseCount;
        if (totalPlayers <= 3) baseCount = 1;
        else if (totalPlayers <= 8) baseCount = 1;
        else if (totalPlayers <= 12) baseCount = 2;
        else baseCount = Math.max(1, totalPlayers / 6);
        
        return Math.min(baseCount * multiplier, totalPlayers - 1);
    }
    
    private void teleportPlayers(Arena arena) {
        List<ArenaLocation> availableSpawns = new ArrayList<>(arena.getSpawnPoints());
        java.util.Collections.shuffle(availableSpawns);
        int spawnIndex = 0;
        
        for (GamePlayer gp : arena.getPlayers().values()) {
            Player player = Bukkit.getPlayer(gp.getUuid());
            if (player != null && player.isOnline()) {
                ArenaLocation spawn = null;
                if (!availableSpawns.isEmpty()) {
                    spawn = availableSpawns.get(spawnIndex % availableSpawns.size());
                    spawnIndex++;
                } else {
                    spawn = arena.getLobbySpawn();
                }
                
                if (spawn != null && spawn.toLocation() != null) {
                    player.teleport(spawn.toLocation());
                }
            }
        }
    }
    
    public boolean joinArena(Player player, String arenaId) {
        Arena arena = arenas.get(arenaId);
        if (arena == null) {
            player.sendMessage("§c竞技场不存在！");
            return false;
        }
        
        if (!arena.canJoin()) {
            player.sendMessage("§c竞技场无法加入！");
            return false;
        }
        
        GamePlayer gamePlayer = getOrCreateGamePlayer(player);
        if (gamePlayer.isInArena()) {
            player.sendMessage("§c你已经在游戏中了！");
            return false;
        }
        
        if (arena.addPlayer(gamePlayer)) {
            players.put(player.getUniqueId(), gamePlayer);
            
            ArenaLocation lobbySpawn = arena.getLobbySpawn();
            if (lobbySpawn != null && lobbySpawn.toLocation() != null) {
                player.teleport(lobbySpawn.toLocation());
            }
            
            // Give waiting items like the bed to leave
            // 如果达到最少人数，给有权限的玩家快速开始物品
            boolean canQuickStart = arena.getPlayerCount() >= arena.getMinPlayers();
            plugin.getGameItemManager().giveWaitingItems(player, canQuickStart);
            
            // 更新所有等待中玩家的物品（人数变化时）
            if (arena.getState() == ArenaState.WAITING) {
                for (GamePlayer otherGP : arena.getPlayers().values()) {
                    Player otherPlayer = plugin.getServer().getPlayer(otherGP.getUuid());
                    if (otherPlayer != null && !otherPlayer.equals(player)) {
                        plugin.getGameItemManager().giveWaitingItems(otherPlayer, canQuickStart);
                    }
                }
            }
            
            // Reset player stats
            player.setHealth(player.getMaxHealth());
            player.setFoodLevel(20);
            player.setLevel(0);
            player.setExp(0f);
            player.setGameMode(org.bukkit.GameMode.ADVENTURE);
            
            if (arena.getState() == ArenaState.WAITING || arena.getState() == ArenaState.STARTING) {
                arena.broadcast("§a" + player.getName() + " §e加入了游戏！ §7(" + 
                        arena.getPlayerCount() + "/" + arena.getMaxPlayers() + ")");
            } else if (arena.getState().isInGame()) {
                player.sendMessage("§e你已作为旁观者加入游戏！");
            }
            
            return true;
        }
        
        return false;
    }
    
    public void leaveArena(Player player) {
        GamePlayer gamePlayer = players.remove(player.getUniqueId());
        if (gamePlayer != null && gamePlayer.isInArena()) {
            Arena arena = gamePlayer.getArena();
            boolean wasAlive = gamePlayer.isAlive();
            
            if (arena.getState().isInGame() && wasAlive) {
                handlePlayerLeaveInGame(player, gamePlayer, arena);
            }
            
            arena.removePlayer(player.getUniqueId());
            
            if (arena.getState() == ArenaState.WAITING || arena.getState() == ArenaState.STARTING) {
                arena.broadcast("§c" + player.getName() + " §e离开了游戏！");
            }
            
            // Clear scoreboard
            player.setScoreboard(Bukkit.getScoreboardManager().getNewScoreboard());
            
            // Show player again in case they were a spectator
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                p.showPlayer(plugin, player);
                player.showPlayer(plugin, p);
            }
            
            if (arena.getState().isInGame()) {
                checkGameStatusAfterLeave(arena);
            }
        }
        
        // 保存玩家统计数据到数据库并清理缓存
        PlayerStats localStats = statsCache.get(player.getUniqueId());
        if (localStats != null) {
            // 先加载数据库最新数据，合并后再保存（防止覆盖其他服务器写入的数据）
            plugin.getDatabaseManager().loadPlayerStats(player.getUniqueId())
                .thenAccept(dbStats -> {
                    // 合并数据：取最大值或累加
                    mergePlayerStats(localStats, dbStats);
                    // 保存合并后的数据
                    plugin.getDatabaseManager().savePlayerStats(dbStats)
                        .thenRun(() -> statsCache.remove(player.getUniqueId()));
                });
        }
    }
    
    private void handlePlayerLeaveInGame(Player player, GamePlayer gamePlayer, Arena arena) {
        // Mark player as dead when they quit during game
        if (gamePlayer.isAlive()) {
            gamePlayer.addDeath();
        }
        
        // Apply quit penalty
        if (plugin.getConfigManager().getRewardsConfig().getBoolean("Penalties.Enabled", true)) {
            plugin.getRewardManager().initializePlayer(player.getUniqueId());
            int expPenalty = plugin.getConfigManager().getRewardsConfig().getInt("Penalties.QuitEarly.Experience", -50);
            int coinsPenalty = plugin.getConfigManager().getRewardsConfig().getInt("Penalties.QuitEarly.Coins", -20);
            
            // Apply penalty directly to stats
            PlayerStats stats = getPlayerStatsCache(player.getUniqueId());
            if (stats != null) {
                stats.addExperience(expPenalty);
                stats.setCoins(Math.max(0, stats.getCoins() + coinsPenalty));
            }
        }
        
        boolean dropBow = plugin.getConfigManager().getMainConfig()
            .getBoolean("Bow.Detective.DropOnDeath", true);
        
        if (dropBow) {
            for (org.bukkit.inventory.ItemStack item : player.getInventory().getContents()) {
                if (item != null && plugin.getGameItemManager().isDetectiveBow(item)) {
                    org.bukkit.inventory.ItemStack detectiveBow = plugin.getGameItemManager().createDetectiveBow();
                    player.getWorld().dropItemNaturally(player.getLocation(), detectiveBow);
                    arena.setDetectiveBowDropped(true);
                    arena.setDetectiveBowLocation(player.getLocation());
                    
                    giveDetectiveBowCompassToInnocents(arena);
                    break;
                }
            }
        }
    }
    
    private void checkGameStatusAfterLeave(Arena arena) {
        checkAndEndGameIfNeeded(arena);
    }
    
    private void checkAndEndGameIfNeeded(Arena arena) {
        // 防止重复调用endGame
        if (arena.getState() == com.minecraft.murdermystery.arena.ArenaState.ENDING) {
            return;
        }
        
        long aliveMurderers = arena.getPlayers().values().stream()
            .filter(gp -> gp.isAlive() && gp.getRole() == com.minecraft.murdermystery.arena.Role.MURDERER)
            .count();
        
        long aliveInnocents = arena.getPlayers().values().stream()
            .filter(gp -> gp.isAlive() && (gp.getRole() == com.minecraft.murdermystery.arena.Role.DETECTIVE || 
                                           gp.getRole() == com.minecraft.murdermystery.arena.Role.INNOCENT))
            .count();
        
        if (aliveMurderers == 0 && aliveInnocents == 0) {
            plugin.getGameEndManager().endGame(arena, 
                com.minecraft.murdermystery.game.GameEndManager.EndReason.NOT_ENOUGH_PLAYERS, null);
            arena.setState(com.minecraft.murdermystery.arena.ArenaState.ENDING);
        } else if (aliveMurderers == 0) {
            plugin.getGameEndManager().endGame(arena, 
                com.minecraft.murdermystery.game.GameEndManager.EndReason.INNOCENT_WIN_KILLED_MURDERER, null);
            arena.setState(com.minecraft.murdermystery.arena.ArenaState.ENDING);
        } else if (aliveInnocents == 0) {
            plugin.getGameEndManager().endGame(arena, 
                com.minecraft.murdermystery.game.GameEndManager.EndReason.MURDERER_WIN_KILLED_ALL, null);
            arena.setState(com.minecraft.murdermystery.arena.ArenaState.ENDING);
        }
    }
    
    private void giveDetectiveBowCompassToInnocents(Arena arena) {
        for (com.minecraft.murdermystery.arena.GamePlayer gp : arena.getPlayers().values()) {
            if (gp.isAlive() && gp.getRole() == com.minecraft.murdermystery.arena.Role.INNOCENT) {
                org.bukkit.entity.Player player = plugin.getServer().getPlayer(gp.getUuid());
                if (player != null && player.isOnline()) {
                    org.bukkit.inventory.ItemStack compass = plugin.getGameItemManager().createBowTrackerCompass();
                    player.getInventory().addItem(compass);
                    player.sendMessage(org.bukkit.ChatColor.translateAlternateColorCodes('&', 
                        "&e侦探之弓已掉落！使用指南针追踪它的位置！"));
                }
            }
        }
        
        checkAndGiveMurdererCompassOnLeave(arena);
    }
    
    private void checkAndGiveMurdererCompassOnLeave(Arena arena) {
        long aliveGoodGuys = arena.getPlayers().values().stream()
            .filter(gp -> gp.isAlive() && (gp.getRole() == com.minecraft.murdermystery.arena.Role.INNOCENT || gp.getRole() == com.minecraft.murdermystery.arena.Role.DETECTIVE))
            .count();
        
        if (aliveGoodGuys == 1) {
            com.minecraft.murdermystery.arena.GamePlayer lastGoodGuy = arena.getPlayers().values().stream()
                .filter(gp -> gp.isAlive() && (gp.getRole() == com.minecraft.murdermystery.arena.Role.INNOCENT || gp.getRole() == com.minecraft.murdermystery.arena.Role.DETECTIVE))
                .findFirst()
                .orElse(null);
            
            if (lastGoodGuy != null) {
                for (com.minecraft.murdermystery.arena.GamePlayer gp : arena.getPlayers().values()) {
                    if (gp.isAlive() && gp.getRole() == com.minecraft.murdermystery.arena.Role.MURDERER) {
                        org.bukkit.entity.Player murderer = plugin.getServer().getPlayer(gp.getUuid());
                        if (murderer != null && murderer.isOnline()) {
                            boolean alreadyHasTracker = false;
                            for (org.bukkit.inventory.ItemStack item : murderer.getInventory().getContents()) {
                                if (item != null && plugin.getGameItemManager().isPlayerTrackerCompass(item)) {
                                    alreadyHasTracker = true;
                                    break;
                                }
                            }
                            
                            if (!alreadyHasTracker) {
                                org.bukkit.inventory.ItemStack compass = plugin.getGameItemManager().createPlayerTrackerCompass();
                                murderer.getInventory().setItem(4, compass);
                                murderer.sendMessage(org.bukkit.ChatColor.translateAlternateColorCodes('&', 
                                    "&c最后一名好人！使用指南针追踪他的位置！"));
                            }
                        }
                    }
                }
            }
        }
    }
    
    public GamePlayer getGamePlayer(UUID uuid) {
        return players.get(uuid);
    }
    
    public GamePlayer getOrCreateGamePlayer(Player player) {
        return players.computeIfAbsent(player.getUniqueId(), uuid -> {
            GamePlayer gp = new GamePlayer(player);
            loadPlayerStats(player.getUniqueId());
            return gp;
        });
    }
    
    public Arena getArena(String id) {
        return arenas.get(id);
    }
    
    public Collection<Arena> getArenas() {
        return arenas.values();
    }
    
    public List<Arena> getJoinableArenas() {
        return arenas.values().stream()
                .filter(Arena::canJoin)
                .collect(Collectors.toList());
    }
    
    public Arena findBestArena(Player player) {
        return getJoinableArenas().stream()
                .max(Comparator.comparingInt(Arena::getPlayerCount))
                .orElse(null);
    }
    
    public boolean joinBestArena(Player player, String gameMode) {
        if (plugin.isLobbyServer()) {
            return connectToRemoteArena(player, gameMode);
        }

        List<Arena> matchingArenas = getJoinableArenas().stream()
                .filter(arena -> arena.getGameMode().equalsIgnoreCase(gameMode))
                .collect(Collectors.toList());

        if (matchingArenas.isEmpty()) {
            player.sendMessage("§c当前没有可用的 §e" + gameMode + " §c竞技场！将您送回大厅...");
            sendToLobbyServer(player);
            return false;
        }

        Arena bestArena = weightedSelectLocalArena(matchingArenas);
        if (bestArena != null) {
            return joinArena(player, bestArena.getId());
        } else {
            player.sendMessage("§c当前没有可用的 §e" + gameMode + " §c竞技场！将您送回大厅...");
            sendToLobbyServer(player);
            return false;
        }
    }

    private boolean connectToRemoteArena(Player player, String gameMode) {
        return connectToRemoteArena(player, gameMode, null);
    }

    private boolean connectToRemoteArena(Player player, String gameMode, String displayNameFilter) {
        List<Map<String, Object>> candidates = new ArrayList<>();

        for (Map<String, Object> data : remoteArenas.values()) {
            String arenaGameMode = (String) data.get("gameMode");
            String state         = (String) data.get("state");
            Object activeObj     = data.get("active");

            if (arenaGameMode == null || !arenaGameMode.equalsIgnoreCase(gameMode)) continue;
            if (state == null || (!state.equals("WAITING") && !state.equals("STARTING"))) continue;
            if (activeObj instanceof Boolean && !(Boolean) activeObj) continue;

            if (displayNameFilter != null) {
                String dn = (String) data.get("displayName");
                if (dn == null) dn = (String) data.get("mapName");
                if (!displayNameFilter.equals(dn)) continue;
            }

            Number playerCount = (Number) data.get("playerCount");
            Number maxPlayers  = (Number) data.get("maxPlayers");
            int count = playerCount != null ? playerCount.intValue() : 0;
            int max   = maxPlayers  != null ? maxPlayers.intValue()  : 16;
            if (count >= max) continue;

            candidates.add(data);
        }

        Map<String, Object> selected = weightedSelectArena(candidates);

        if (selected == null) {
            player.sendMessage("§c当前没有可用的 §e" + gameMode + " §c竞技场！将您送回大厅...");
            sendToLobbyServer(player);
            return false;
        }

        String targetServer  = (String) selected.get("serverName");
        String targetArenaId = (String) selected.get("id");

        if (targetServer == null || targetArenaId == null) {
            player.sendMessage("§c无法解析目标服务器信息！");
            return false;
        }

        if (plugin.getRedisManager() != null && plugin.getRedisManager().isConnected()) {
            Map<String, Object> actionData = new HashMap<>();
            actionData.put("playerUUID",  player.getUniqueId().toString());
            actionData.put("playerName",  player.getName());
            actionData.put("targetArena", targetArenaId);
            plugin.getRedisManager().publishPlayerAction("JOIN_ARENA_REQUEST", actionData);
        }

        connectViaBungeeCord(player, targetServer);
        return true;
    }

    /**
     * 加权随机选择竞技场：人多的权重更高，空竞技场有少量基础权重。
     */
    private Map<String, Object> weightedSelectArena(List<Map<String, Object>> candidates) {
        if (candidates.isEmpty()) return null;
        if (candidates.size() == 1) return candidates.get(0);

        int[] weights = new int[candidates.size()];
        int total = 0;
        for (int i = 0; i < candidates.size(); i++) {
            Number cnt = (Number) candidates.get(i).getOrDefault("playerCount", 0);
            int count = cnt.intValue();
            weights[i] = count == 0 ? 1 : count * 5;
            total += weights[i];
        }

        int r = random.nextInt(total);
        int cum = 0;
        for (int i = 0; i < candidates.size(); i++) {
            cum += weights[i];
            if (r < cum) return candidates.get(i);
        }
        return candidates.get(candidates.size() - 1);
    }

    public boolean joinBestArenaForMap(Player player, String gameMode, String displayName) {
        if (plugin.isLobbyServer()) {
            return connectToRemoteArena(player, gameMode, displayName);
        }
        List<Arena> candidates = getJoinableArenas().stream()
                .filter(a -> a.getGameMode().equalsIgnoreCase(gameMode)
                          && displayName.equals(a.getDisplayName()))
                .collect(Collectors.toList());
        Arena selected = weightedSelectLocalArena(candidates);
        return selected != null && joinArena(player, selected.getId());
    }

    private Arena weightedSelectLocalArena(List<Arena> candidates) {
        if (candidates.isEmpty()) return null;
        if (candidates.size() == 1) return candidates.get(0);
        int[] weights = new int[candidates.size()];
        int total = 0;
        for (int i = 0; i < candidates.size(); i++) {
            int count = candidates.get(i).getPlayerCount();
            weights[i] = count == 0 ? 1 : count * 5;
            total += weights[i];
        }
        int r = random.nextInt(total);
        int cum = 0;
        for (int i = 0; i < candidates.size(); i++) {
            cum += weights[i];
            if (r < cum) return candidates.get(i);
        }
        return candidates.get(candidates.size() - 1);
    }

    private void connectViaBungeeCord(Player player, String serverName) {
        try {
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeUTF("Connect");
            out.writeUTF(serverName);
            player.sendPluginMessage(plugin, "BungeeCord", out.toByteArray());
        } catch (Exception e) {
            Logger.error("Failed to send BungeeCord connect message: " + e.getMessage());
        }
    }
    
    public Map<String, Map<String, Object>> getRemoteArenas() {
        return Collections.unmodifiableMap(remoteArenas);
    }

    public void resetArena(Arena arena) {
        for (UUID uuid : new ArrayList<>(arena.getPlayers().keySet())) {
            arena.removePlayer(uuid);
            players.remove(uuid);
            // 清理统计数据缓存，强制下次重新加载最新数据
            statsCache.remove(uuid);
        }
        arena.getAllGamePlayers().clear();
        arena.getSpawnedGold().clear();
        arena.setDetectiveBowDropped(false);
        arena.setDetectiveBowLocation(null);
        arena.setCurrentCountdown(0);
        
        // 停止金锭生成
        plugin.getGoldSpawnManager().stopGoldSpawning(arena);
        
        // 先进入 RESETTING 状态，延迟10秒后再进入 WAITING
        // 防止玩家"再来一局"立即匹配到这个刚清场的竞技场
        // 在这10秒空闲期间清理竞技场实体（尸体、箭矢、掉落物等）
        arena.setState(ArenaState.RESETTING);
        Logger.info("Arena " + arena.getId() + " entering RESETTING state for 10 seconds...");
        
        // 清理尸体（在RESETTING期间，玩家已被传送走）
        if (plugin.getCorpseManager() != null) {
            plugin.getCorpseManager().removeCorpsesForArena(arena);
        }
        
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
            arena.setState(ArenaState.WAITING);
            Logger.info("Arena " + arena.getId() + " reset to WAITING.");
        }, 200L); // 10秒 = 200 ticks
        
        // Clean up arrows and dropped items
        Set<org.bukkit.World> arenaWorlds = new java.util.HashSet<>();
        if (arena.getLobbySpawn() != null && arena.getLobbySpawn().toLocation() != null) {
            arenaWorlds.add(arena.getLobbySpawn().toLocation().getWorld());
        }
        for (ArenaLocation loc : arena.getSpawnPoints()) {
            if (loc.toLocation() != null) arenaWorlds.add(loc.toLocation().getWorld());
        }
        
        for (org.bukkit.World world : arenaWorlds) {
            if (world == null) continue;
            for (org.bukkit.entity.Entity entity : world.getEntities()) {
                if (entity instanceof org.bukkit.entity.Arrow || entity instanceof org.bukkit.entity.Item) {
                    // Only remove if it's somewhat close to an arena spawn point to avoid affecting other arenas too much
                    // Alternatively, remove all if each arena has its own world
                    // For safety, let's just clear arrows and items that are within 150 blocks of any spawn point
                    boolean closeToArena = false;
                    if (arena.getLobbySpawn() != null && arena.getLobbySpawn().toLocation() != null && 
                        entity.getWorld().equals(arena.getLobbySpawn().toLocation().getWorld()) &&
                        entity.getLocation().distanceSquared(arena.getLobbySpawn().toLocation()) < 22500) { // 150^2
                        closeToArena = true;
                    }
                    if (!closeToArena) {
                        for (ArenaLocation loc : arena.getSpawnPoints()) {
                            if (loc.toLocation() != null && entity.getWorld().equals(loc.toLocation().getWorld()) &&
                                entity.getLocation().distanceSquared(loc.toLocation()) < 22500) {
                                closeToArena = true;
                                break;
                            }
                        }
                    }
                    
                    if (closeToArena) {
                        entity.remove();
                    }
                }
            }
        }
    }

    public void sendToServer(Player player, String serverName) {
        connectViaBungeeCord(player, serverName);
    }

    /**
     * 发送玩家到匹配 LobbyPattern 的随机大厅服务器
     * 异步执行，避免阻塞主线程
     */
    public void sendToLobbyServer(Player player) {
        // 异步获取大厅服务器列表，避免Redis调用阻塞主线程
        org.bukkit.Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<String> lobbyServers = getLobbyServers();
            
            // 回到主线程执行传送操作
            org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                
                if (lobbyServers.isEmpty()) {
                    Logger.warning("No lobby servers found matching LobbyPattern!");
                    player.sendMessage("§c无法找到可用的大厅服务器！");
                    // 降级：直接离开竞技场
                    leaveArena(player);
                    return;
                }
                
                // 随机选择一个大厅服务器
                String selectedLobby = lobbyServers.get(random.nextInt(lobbyServers.size()));
                Logger.info("Sending player " + player.getName() + " to lobby server: " + selectedLobby);
                connectViaBungeeCord(player, selectedLobby);
            });
        });
    }
    
    /**
     * 获取所有匹配 LobbyPattern 的服务器名称列表
     * 注意：此方法应在异步线程中调用，避免阻塞主线程
     */
    private List<String> getLobbyServers() {
        // 优先从 Redis 获取大厅服务器列表
        if (plugin.getRedisManager() != null && plugin.getRedisManager().isConnected()) {
            try {
                List<String> redisLobbies = plugin.getRedisManager().getLobbyServersFromRedis();
                if (!redisLobbies.isEmpty()) {
                    return redisLobbies;
                }
            } catch (Exception e) {
                Logger.warning("Failed to get lobby servers from Redis: " + e.getMessage());
                // 继续使用降级方案
            }
        }
        
        // 降级：从远程竞技场数据中筛选匹配 LobbyPattern 的服务器
        List<String> lobbyServers = new ArrayList<>();
        String lobbyPattern = plugin.getConfigManager().getMainConfig().getString("Server.LobbyPattern", "(?i)lobby-.*");
        
        for (Map<String, Object> data : remoteArenas.values()) {
            String serverName = (String) data.get("serverName");
            if (serverName != null && serverName.matches(lobbyPattern)) {
                if (!lobbyServers.contains(serverName)) {
                    lobbyServers.add(serverName);
                }
            }
        }
        
        return lobbyServers;
    }

    public void updateRemoteArenaInfo(Map<String, Object> data) {
        String arenaId = (String) data.get("id");
        String serverName = (String) data.get("serverName");
        if (arenaId != null && serverName != null) {
            String uniqueKey = serverName + ":" + arenaId;
            remoteArenas.put(uniqueKey, data);
        }
    }
    
    public Arena createArena(String id, String mapName, String displayName) {
        Arena arena = new Arena(id, mapName, plugin);
        arena.setDisplayName(displayName);
        arenas.put(id, arena);
        saveArena(arena);
        Logger.info("Created new arena: " + id + " (" + displayName + ")");
        return arena;
    }

    public void saveArena(Arena arena) {
        FileConfiguration config = plugin.getConfigManager().getArenasConfig();
        arena.saveToConfig(config);
        plugin.getConfigManager().saveArenasConfig();
        Logger.info("Saved arena: " + arena.getId());
    }

    public boolean deleteArena(String id) {
        Arena arena = arenas.remove(id);
        if (arena == null) return false;
        FileConfiguration config = plugin.getConfigManager().getArenasConfig();
        config.set("arenas." + id, null);
        plugin.getConfigManager().saveArenasConfig();
        Logger.info("Deleted arena: " + id);
        return true;
    }

    public void handleRemotePlayerAction(String action, Map<String, Object> data) {
        if ("JOIN_ARENA_REQUEST".equals(action)) {
            String uuidStr = (String) data.get("playerUUID");
            String targetArenaId = (String) data.get("targetArena");
            if (uuidStr == null || targetArenaId == null) return;

            UUID playerUUID;
            try {
                playerUUID = UUID.fromString(uuidStr);
            } catch (IllegalArgumentException e) {
                return;
            }

            // Store the pending join
            pendingJoins.put(playerUUID, targetArenaId);
            
            // Clean up if player doesn't join within 30 seconds
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                pendingJoins.remove(playerUUID, targetArenaId);
            }, 600L);
        }
    }
    
    /**
     * Called from PlayerSpawnLocationEvent (fires before the player is placed in the world).
     * Returns the lobbySpawn of the pending arena so the player spawns there directly,
     * avoiding any flash of their previous logout location.
     * Does NOT consume the pendingJoins entry — handlePlayerJoin still needs it.
     */
    public org.bukkit.Location getPendingSpawnLocation(UUID playerUUID) {
        String pendingArenaId = pendingJoins.get(playerUUID); // peek, don't remove
        if (pendingArenaId == null) return null;
        Arena arena = arenas.get(pendingArenaId);
        if (arena == null) return null;
        ArenaLocation lobbySpawn = arena.getLobbySpawn();
        return (lobbySpawn != null) ? lobbySpawn.toLocation() : null;
    }

    public void handlePlayerJoin(Player player) {
        String pendingArenaId = pendingJoins.remove(player.getUniqueId());
        if (pendingArenaId != null) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    joinArena(player, pendingArenaId);
                }
            }, 10L); // Small delay to allow player fully spawning before teleporting
        }
    }
    
    public PlayerStats getPlayerStatsCache(UUID uuid) {
        PlayerStats stats = statsCache.get(uuid);
        // 如果缓存中没有数据，立即从数据库加载
        if (stats == null) {
            Logger.warning("Player stats not in cache for " + uuid + ", loading synchronously...");
            try {
                // 同步加载数据（阻塞等待）
                stats = plugin.getDatabaseManager().loadPlayerStats(uuid).get();
                if (stats != null) {
                    statsCache.put(uuid, stats);
                    baselineStatsCache.put(uuid, clonePlayerStats(stats));
                }
            } catch (Exception e) {
                Logger.error("Failed to load player stats for " + uuid + ": " + e.getMessage());
                // 返回默认数据
                stats = new PlayerStats(uuid);
            }
        }
        return stats;
    }
    
    public void removePlayerStatsCache(UUID uuid) {
        statsCache.remove(uuid);
        baselineStatsCache.remove(uuid);
    }
    
    public PlayerStats getBaselineStatsCache(UUID uuid) {
        return baselineStatsCache.get(uuid);
    }

    /**
     * 将 source 的数据复制到 target
     */
    public void copyStats(PlayerStats source, PlayerStats target) {
        target.setTotalGames(source.getTotalGames());
        target.setTotalWins(source.getTotalWins());
        target.setTotalKills(source.getTotalKills());
        target.setTotalDeaths(source.getTotalDeaths());
        target.setTotalGold(source.getTotalGold());
        target.setMurdererGames(source.getMurdererGames());
        target.setMurdererWins(source.getMurdererWins());
        target.setDetectiveGames(source.getDetectiveGames());
        target.setDetectiveWins(source.getDetectiveWins());
        target.setInnocentGames(source.getInnocentGames());
        target.setInnocentWins(source.getInnocentWins());
        target.setCoins(source.getCoins());
        target.setLevel(source.getLevel());
        target.setExperience(source.getExperience());
        target.setLongestSurvival(source.getLongestSurvival());
        target.setMurdererChanceWeight(source.getMurdererChanceWeight());
        target.setDetectiveChanceWeight(source.getDetectiveChanceWeight());
        target.setSelectedDeathWord(source.getSelectedDeathWord());
        target.setSelectedKnife(source.getSelectedKnife());
        
        target.getUnlockedDeathWords().clear();
        target.getUnlockedDeathWords().addAll(source.getUnlockedDeathWords());
        
        target.getUnlockedKnives().clear();
        target.getUnlockedKnives().addAll(source.getUnlockedKnives());
    }

    /**
     * 同步玩家数据并更新本地缓存与基准值（用于玩家在线时，如游戏结束、购买物品后）
     * 这样可以防止玩家不下线连续保存时产生的数据双倍计算问题。
     */
    public void saveAndSyncPlayerStats(UUID uuid) {
        PlayerStats localStats = statsCache.get(uuid);
        if (localStats == null) return;
        
        plugin.getDatabaseManager().loadPlayerStats(uuid)
            .thenAccept(dbStats -> {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    PlayerStats currentLocal = statsCache.get(uuid);
                    if (currentLocal == null) return; // 玩家已下线
                    
                    mergePlayerStats(currentLocal, dbStats);
                    plugin.getDatabaseManager().savePlayerStats(dbStats);
                    
                    // 将合并后的最新数据覆盖本地，并重置基准值，防止下次计算增量时重复计算
                    copyStats(dbStats, currentLocal);
                    baselineStatsCache.put(uuid, clonePlayerStats(currentLocal));
                });
            });
    }

    /**
     * 合并本地统计数据到数据库统计数据
     * 累加增量数据，保留最大值，防止覆盖其他服务器写入的数据
     */
    public void mergeStatsInto(PlayerStats local, PlayerStats db) {
        mergePlayerStats(local, db);
    }
    
    /**
     * 合并本地统计数据到数据库统计数据（内部实现）
     * 
     * 关键修复：使用增量合并而不是Math.max，避免数据丢失
     * 问题场景：玩家在竞技场服务器玩完游戏，本地缓存基于旧的DB值修改，但此时DB可能已被其他服务器更新
     * 解决方案：检测本地缓存的"原始基准"，计算增量，然后将增量应用到最新DB值上
     */
    private void mergePlayerStats(PlayerStats local, PlayerStats db) {
        if (local == null || db == null) return;
        
        // 获取本地缓存的原始基准值（玩家加入时从DB加载的值）
        PlayerStats baseline = baselineStatsCache.get(local.getUuid());
        
        if (baseline != null) {
            // 有基准值，计算增量并应用到最新DB值
            // 游戏场数与战绩：累加增量
            db.setTotalGames(db.getTotalGames() + (local.getTotalGames() - baseline.getTotalGames()));
            db.setTotalWins(db.getTotalWins() + (local.getTotalWins() - baseline.getTotalWins()));
            db.setTotalKills(db.getTotalKills() + (local.getTotalKills() - baseline.getTotalKills()));
            db.setTotalDeaths(db.getTotalDeaths() + (local.getTotalDeaths() - baseline.getTotalDeaths()));
            db.setTotalGold(db.getTotalGold() + (local.getTotalGold() - baseline.getTotalGold()));
            
            db.setMurdererGames(db.getMurdererGames() + (local.getMurdererGames() - baseline.getMurdererGames()));
            db.setMurdererWins(db.getMurdererWins() + (local.getMurdererWins() - baseline.getMurdererWins()));
            db.setDetectiveGames(db.getDetectiveGames() + (local.getDetectiveGames() - baseline.getDetectiveGames()));
            db.setDetectiveWins(db.getDetectiveWins() + (local.getDetectiveWins() - baseline.getDetectiveWins()));
            db.setInnocentGames(db.getInnocentGames() + (local.getInnocentGames() - baseline.getInnocentGames()));
            db.setInnocentWins(db.getInnocentWins() + (local.getInnocentWins() - baseline.getInnocentWins()));
            
            // 金币：累加增量（支持跨服消费和奖励）
            int coinsDelta = local.getCoins() - baseline.getCoins();
            db.setCoins(db.getCoins() + coinsDelta);
            
            // 经验值：累加增量
            int baselineTotalExp = baseline.getTotalAccumulatedExperience();
            int localTotalExp = local.getTotalAccumulatedExperience();
            int expDelta = localTotalExp - baselineTotalExp;
            if (expDelta > 0) {
                db.addExperience(expDelta);
            }
            
            // 最长存活时间：取最大值
            db.setLongestSurvival(Math.max(db.getLongestSurvival(), local.getLongestSurvival()));
        } else {
            // 没有基准值（旧逻辑兼容），使用Math.max作为后备方案
            db.setTotalGames(Math.max(db.getTotalGames(), local.getTotalGames()));
            db.setTotalWins(Math.max(db.getTotalWins(), local.getTotalWins()));
            db.setTotalKills(Math.max(db.getTotalKills(), local.getTotalKills()));
            db.setTotalDeaths(Math.max(db.getTotalDeaths(), local.getTotalDeaths()));
            db.setTotalGold(Math.max(db.getTotalGold(), local.getTotalGold()));
            
            db.setMurdererGames(Math.max(db.getMurdererGames(), local.getMurdererGames()));
            db.setMurdererWins(Math.max(db.getMurdererWins(), local.getMurdererWins()));
            db.setDetectiveGames(Math.max(db.getDetectiveGames(), local.getDetectiveGames()));
            db.setDetectiveWins(Math.max(db.getDetectiveWins(), local.getDetectiveWins()));
            db.setInnocentGames(Math.max(db.getInnocentGames(), local.getInnocentGames()));
            db.setInnocentWins(Math.max(db.getInnocentWins(), local.getInnocentWins()));
            
            db.setCoins(local.getCoins());
            
            int localTotalExp = local.getTotalAccumulatedExperience();
            int dbTotalExp = db.getTotalAccumulatedExperience();
            if (localTotalExp > dbTotalExp) {
                db.setLevel(local.getLevel());
                db.setExperience(local.getExperience());
            }
            
            db.setLongestSurvival(Math.max(db.getLongestSurvival(), local.getLongestSurvival()));
        }
        
        // 死亡遗言：合并解锁集合
        db.getUnlockedDeathWords().addAll(local.getUnlockedDeathWords());
        
        // 刀具：合并解锁集合
        db.getUnlockedKnives().addAll(local.getUnlockedKnives());
        
        // 选中的死亡遗言：如果本地有选择，则使用本地的
        if (local.getSelectedDeathWord() != 0) {
            db.setSelectedDeathWord(local.getSelectedDeathWord());
        }
        
        // 选中的刀具：如果本地有选择，则使用本地的
        if (local.getSelectedKnife() != null && !local.getSelectedKnife().equals("IRON_SWORD")) {
            db.setSelectedKnife(local.getSelectedKnife());
        }
        
        // 角色概率权重：直接使用本地的最新权重（因为本地包含刚刚重置为1或+1的最新结果）
        db.setMurdererChanceWeight(local.getMurdererChanceWeight());
        db.setDetectiveChanceWeight(local.getDetectiveChanceWeight());
    }
    
    public void loadPlayerStats(UUID uuid) {
        plugin.getDatabaseManager().loadPlayerStats(uuid)
                .thenAccept(stats -> {
                    statsCache.put(uuid, stats);
                    // 创建基准值的深拷贝，用于后续计算增量
                    baselineStatsCache.put(uuid, clonePlayerStats(stats));
                });
    }
    
    /**
     * 创建PlayerStats的深拷贝，用于基准值存储
     */
    private PlayerStats clonePlayerStats(PlayerStats original) {
        if (original == null) return null;
        
        PlayerStats clone = new PlayerStats(original.getUuid());
        clone.setName(original.getName());
        clone.setTotalGames(original.getTotalGames());
        clone.setTotalWins(original.getTotalWins());
        clone.setTotalKills(original.getTotalKills());
        clone.setTotalDeaths(original.getTotalDeaths());
        clone.setTotalGold(original.getTotalGold());
        clone.setMurdererGames(original.getMurdererGames());
        clone.setMurdererWins(original.getMurdererWins());
        clone.setDetectiveGames(original.getDetectiveGames());
        clone.setDetectiveWins(original.getDetectiveWins());
        clone.setInnocentGames(original.getInnocentGames());
        clone.setInnocentWins(original.getInnocentWins());
        clone.setCoins(original.getCoins());
        clone.setLevel(original.getLevel());
        clone.setExperience(original.getExperience());
        clone.setLongestSurvival(original.getLongestSurvival());
        clone.setMurdererChanceWeight(original.getMurdererChanceWeight());
        clone.setDetectiveChanceWeight(original.getDetectiveChanceWeight());
        clone.setSelectedDeathWord(original.getSelectedDeathWord());
        clone.setSelectedKnife(original.getSelectedKnife());
        clone.setUnlockedDeathWords(new java.util.HashSet<>(original.getUnlockedDeathWords()));
        clone.setUnlockedKnives(new java.util.HashSet<>(original.getUnlockedKnives()));
        
        return clone;
    }
    
    public boolean isInArena(UUID uuid) {
        GamePlayer gp = players.get(uuid);
        return gp != null && gp.isInArena();
    }
    
    public void shutdown() {
        if (updateTask != null) {
            updateTask.cancel();
        }
        
        for (Arena arena : arenas.values()) {
            for (UUID uuid : arena.getPlayers().keySet()) {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null && player.isOnline()) {
                    leaveArena(player);
                }
            }
        }
        
        arenas.clear();
        players.clear();
    }
}
