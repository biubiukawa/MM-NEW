package com.minecraft.murdermystery.arena;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Getter
@Setter
public class Arena {
    
    private final String id;
    private final String mapName;
    private final MurderMysteryPlugin plugin;
    
    private ArenaState state;
    private Map<UUID, GamePlayer> players;
    private Map<UUID, GamePlayer> allGamePlayers;
    private List<ArenaLocation> spawnPoints;
    private ArenaLocation lobbySpawn;
    private List<ArenaLocation> goldSpawnPoints;
    
    private int minPlayers;
    private int maxPlayers;
    private int startingCountdown;
    private int gameTime;
    
    private int currentCountdown;
    private long gameStartTime;
    
    private int murdererCount;
    private int detectiveCount;
    
    private List<UUID> spawnedGold;
    
    private String gameMode;
    private String displayName;
    private UUID arenaUUID;
    private ArenaLocation spectatorSpawn;
    private boolean active;
    
    @Getter
    @Setter
    private String replayId = null;
    
    private boolean detectiveBowDropped = false;
    private Location detectiveBowLocation;
    
    public Arena(String id, String mapName, MurderMysteryPlugin plugin) {
        this.id = id;
        this.mapName = mapName;
        this.plugin = plugin;
        this.state = ArenaState.WAITING;
        this.players = new ConcurrentHashMap<>();
        this.allGamePlayers = new ConcurrentHashMap<>();
        this.spawnPoints = new ArrayList<>();
        this.goldSpawnPoints = new ArrayList<>();
        this.spawnedGold = new ArrayList<>();
        this.minPlayers = 2;
        this.maxPlayers = 16;
        this.startingCountdown = 20;
        this.gameTime = 300;
        this.gameMode = "CLASSIC";
        this.displayName = mapName;
        this.arenaUUID = UUID.randomUUID();
        this.active = false;
        this.detectiveBowDropped = false;
        this.detectiveBowLocation = null;
    }
    
    public boolean addPlayer(GamePlayer player) {
        if (!canJoin()) {
            return false;
        }
        
        if (players.size() >= maxPlayers) {
            return false;
        }
        
        players.put(player.getUuid(), player);
        player.setArena(this);
        return true;
    }
    
    public void removePlayer(UUID uuid) {
        GamePlayer player = players.remove(uuid);
        if (player != null) {
            player.setArena(null);
        }
    }
    
    public GamePlayer getPlayer(UUID uuid) {
        return players.get(uuid);
    }
    
    public List<GamePlayer> getAlivePlayers() {
        return players.values().stream()
                .filter(GamePlayer::isAlive)
                .collect(Collectors.toList());
    }
    
    public List<GamePlayer> getPlayersByRole(Role role) {
        return players.values().stream()
                .filter(p -> p.getRole() == role)
                .collect(Collectors.toList());
    }
    
    public List<GamePlayer> getAlivePlayersByRole(Role role) {
        return players.values().stream()
                .filter(p -> p.getRole() == role && p.isAlive())
                .collect(Collectors.toList());
    }
    
    public int getPlayerCount() {
        return players.size();
    }
    
    public int getAlivePlayerCount() {
        return (int) players.values().stream()
                .filter(GamePlayer::isAlive)
                .count();
    }
    
    public boolean canJoin() {
        return active && state.isJoinable() && players.size() < maxPlayers && state != ArenaState.RESETTING;
    }
    
    public boolean canStart() {
        return state == ArenaState.WAITING && players.size() >= minPlayers;
    }
    
    public void setState(ArenaState newState) {
        this.state = newState;
        if (plugin.getRedisManager() != null && plugin.getRedisManager().isConnected()) {
            plugin.getRedisManager().publishArenaUpdate(this);
        }
    }
    
    public void broadcast(String message) {
        players.keySet().forEach(uuid -> {
            Player player = plugin.getServer().getPlayer(uuid);
            if (player != null && player.isOnline()) {
                player.sendMessage(message);
            }
        });
    }
    
    public void broadcastTitle(String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        players.keySet().forEach(uuid -> {
            Player player = plugin.getServer().getPlayer(uuid);
            if (player != null && player.isOnline()) {
                player.sendTitle(title, subtitle, fadeIn, stay, fadeOut);
            }
        });
    }
    
    public ArenaLocation getRandomSpawnPoint() {
        if (spawnPoints.isEmpty()) {
            return lobbySpawn;
        }
        return spawnPoints.get(new Random().nextInt(spawnPoints.size()));
    }
    
    public ArenaLocation getRandomGoldSpawnPoint() {
        if (goldSpawnPoints.isEmpty()) {
            return null;
        }
        return goldSpawnPoints.get(new Random().nextInt(goldSpawnPoints.size()));
    }
    
    public Map<String, Object> toRedisData() {
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("mapName", mapName);
        data.put("state", state.name());
        data.put("gameMode", gameMode);
        data.put("playerCount", players.size());
        data.put("maxPlayers", maxPlayers);
        data.put("minPlayers", minPlayers);
        data.put("serverName", plugin.getServerName());
        data.put("displayName", displayName != null ? displayName : mapName);
        data.put("arenaUUID", arenaUUID != null ? arenaUUID.toString() : "");
        data.put("active", active);
        data.put("timestamp", System.currentTimeMillis());
        return data;
    }
    
    public String getArenaId() {
        return this.id;
    }
    
    public String getServerName() {
        return plugin.getServerName();
    }
    
    public void saveToConfig(FileConfiguration config) {
        String path = "arenas." + id + ".";
        config.set(path + "mapName", mapName);
        config.set(path + "minPlayers", minPlayers);
        config.set(path + "maxPlayers", maxPlayers);
        config.set(path + "startingCountdown", startingCountdown);
        config.set(path + "gameTime", gameTime);
        config.set(path + "gameMode", gameMode);
        config.set(path + "displayName", displayName != null ? displayName : mapName);
        if (arenaUUID == null) {
            arenaUUID = UUID.randomUUID();
        }
        config.set(path + "arenaUUID", arenaUUID.toString());
        config.set(path + "active", active);
        config.set(path + "murdererCount", murdererCount);
        config.set(path + "detectiveCount", detectiveCount);
        
        if (lobbySpawn != null) {
            config.set(path + "lobbySpawn", lobbySpawn.serialize());
        }
        
        if (spectatorSpawn != null) {
            config.set(path + "spectatorSpawn", spectatorSpawn.serialize());
        }
        
        List<Map<String, Object>> spawns = new ArrayList<>();
        for (ArenaLocation loc : spawnPoints) {
            spawns.add(loc.toMap());
        }
        config.set(path + "spawnPoints", spawns);
        
        List<Map<String, Object>> goldSpawns = new ArrayList<>();
        for (ArenaLocation loc : goldSpawnPoints) {
            goldSpawns.add(loc.toMap());
        }
        config.set(path + "goldSpawnPoints", goldSpawns);
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Arena arena = (Arena) o;
        return id.equals(arena.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
