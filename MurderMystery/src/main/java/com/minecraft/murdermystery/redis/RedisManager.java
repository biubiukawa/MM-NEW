package com.minecraft.murdermystery.redis;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.utils.Logger;
import com.google.gson.Gson;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;
import redis.clients.jedis.JedisPubSub;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RedisManager {
    
    private final MurderMysteryPlugin plugin;
    private JedisPool jedisPool;
    private final Gson gson;
    private final ExecutorService executorService;
    
    private static final String ARENA_CHANNEL = "murdermystery:arena:updates";
    private static final String PLAYER_CHANNEL = "murdermystery:player:actions";
    private static final String ARENA_KEY_PREFIX = "murdermystery:arena:";
    
    public RedisManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
        this.gson = new Gson();
        this.executorService = Executors.newFixedThreadPool(2);
    }
    
    public boolean connect() {
        try {
            String host = plugin.getConfigManager().getMainConfig().getString("Redis.Host", "localhost");
            int port = plugin.getConfigManager().getMainConfig().getInt("Redis.Port", 6379);
            String password = plugin.getConfigManager().getMainConfig().getString("Redis.Password", "");
            int timeout = plugin.getConfigManager().getMainConfig().getInt("Redis.Timeout", 2000);
            
            JedisPoolConfig poolConfig = new JedisPoolConfig();
            poolConfig.setMaxTotal(20);
            poolConfig.setMaxIdle(10);
            poolConfig.setMinIdle(5);
            poolConfig.setTestOnBorrow(true);
            poolConfig.setTestOnReturn(true);
            
            if (password.isEmpty()) {
                jedisPool = new JedisPool(poolConfig, host, port, timeout);
            } else {
                jedisPool = new JedisPool(poolConfig, host, port, timeout, password);
            }
            
            try (Jedis jedis = jedisPool.getResource()) {
                jedis.ping();
            }
            
            startSubscribers();
            
            Logger.success("Redis connection established!");
            return true;
        } catch (Exception e) {
            Logger.error("Failed to connect to Redis: " + e.getMessage());
            return false;
        }
    }
    
    public void shutdown() {
        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdownNow();
        }
        
        if (jedisPool != null && !jedisPool.isClosed()) {
            jedisPool.close();
        }
    }
    
    public void publishArenaUpdate(Arena arena) {
        if (!isConnected()) {
            return;
        }
        executorService.submit(() -> {
            try (Jedis jedis = jedisPool.getResource()) {
                Map<String, Object> data = arena.toRedisData();
                String json = gson.toJson(data);
                
                jedis.setex(ARENA_KEY_PREFIX + arena.getId(), 300, json);
                
                jedis.publish(ARENA_CHANNEL, json);
            } catch (Exception e) {
                Logger.error("Failed to publish arena update: " + e.getMessage());
            }
        });
    }
    
    public void publishPlayerAction(String action, Map<String, Object> data) {
        if (!isConnected()) {
            return;
        }
        executorService.submit(() -> {
            try (Jedis jedis = jedisPool.getResource()) {
                data.put("action", action);
                data.put("server", plugin.getServerName());
                data.put("timestamp", System.currentTimeMillis());
                
                String json = gson.toJson(data);
                jedis.publish(PLAYER_CHANNEL, json);
            } catch (Exception e) {
                Logger.error("Failed to publish player action: " + e.getMessage());
            }
        });
    }
    
    public Map<String, String> getAllArenas() {
        if (!isConnected()) {
            return Map.of();
        }
        try (Jedis jedis = jedisPool.getResource()) {
            return jedis.hgetAll("murdermystery:arenas:list");
        } catch (Exception e) {
            Logger.error("Failed to get all arenas: " + e.getMessage());
            return Map.of();
        }
    }
    
    public void publishLobbyHeartbeat() {
        if (!isConnected()) {
            return;
        }
        executorService.submit(() -> {
            try (Jedis jedis = jedisPool.getResource()) {
                Map<String, Object> data = new HashMap<>();
                data.put("serverName", plugin.getServerName());
                data.put("serverType", "lobby");
                data.put("timestamp", System.currentTimeMillis());
                String json = gson.toJson(data);
                jedis.setex("murdermystery:lobby:" + plugin.getServerName(), 60, json);
                jedis.sadd("murdermystery:lobbies", plugin.getServerName());
            } catch (Exception e) {
                Logger.error("Failed to publish lobby heartbeat: " + e.getMessage());
            }
        });
    }

    public List<String> getLobbyServersFromRedis() {
        if (!isConnected()) {
            return List.of();
        }
        
        try (Jedis jedis = jedisPool.getResource()) {
            // 设置超时时间，避免长时间阻塞
            jedis.getClient().setSoTimeout(10000); // 10秒超时
            
            Set<String> lobbies = jedis.smembers("murdermystery:lobbies");
            if (lobbies == null || lobbies.isEmpty()) {
                return List.of();
            }
            
            List<String> validLobbies = new ArrayList<>();
            String lobbyPattern = plugin.getConfigManager().getMainConfig()
                    .getString("Server.LobbyPattern", "(?i)lobby-.*");
            
            for (String lobby : lobbies) {
                try {
                    if (jedis.exists("murdermystery:lobby:" + lobby)) {
                        if (lobby.matches(lobbyPattern)) {
                            validLobbies.add(lobby);
                        }
                    } else {
                        jedis.srem("murdermystery:lobbies", lobby);
                    }
                } catch (Exception e) {
                    Logger.warning("Error checking lobby " + lobby + ": " + e.getMessage());
                    // 继续处理其他大厅
                }
            }
            return validLobbies;
        } catch (Exception e) {
            Logger.error("Failed to get lobby servers from Redis: " + e.getMessage());
            return List.of();
        }
    }

    public void removeArena(String arenaId) {
        if (!isConnected()) {
            return;
        }
        executorService.submit(() -> {
            try (Jedis jedis = jedisPool.getResource()) {
                jedis.del(ARENA_KEY_PREFIX + arenaId);
                jedis.hdel("murdermystery:arenas:list", arenaId);
            } catch (Exception e) {
                Logger.error("Failed to remove arena: " + e.getMessage());
            }
        });
    }
    
    private void startSubscribers() {
        executorService.submit(() -> {
            try (Jedis jedis = jedisPool.getResource()) {
                jedis.subscribe(new JedisPubSub() {
                    @Override
                    public void onMessage(String channel, String message) {
                        handleMessage(channel, message);
                    }
                }, ARENA_CHANNEL, PLAYER_CHANNEL);
            } catch (Exception e) {
                Logger.error("Redis subscriber error: " + e.getMessage());
            }
        });
    }
    
    private void handleMessage(String channel, String message) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> data = gson.fromJson(message, Map.class);
            
            if (channel.equals(ARENA_CHANNEL)) {
                handleArenaUpdate(data);
            } else if (channel.equals(PLAYER_CHANNEL)) {
                handlePlayerAction(data);
            }
        } catch (Exception e) {
            Logger.error("Failed to handle Redis message: " + e.getMessage());
        }
    }
    
    private void handleArenaUpdate(Map<String, Object> data) {
        String serverName = (String) data.get("serverName");
        if (serverName != null && serverName.equals(plugin.getServerName())) {
            return;
        }
        
        plugin.getArenaManager().updateRemoteArenaInfo(data);
    }
    
    private void handlePlayerAction(Map<String, Object> data) {
        String serverName = (String) data.get("server");
        if (serverName != null && serverName.equals(plugin.getServerName())) {
            return;
        }
        
        String action = (String) data.get("action");
        if (action != null) {
            plugin.getArenaManager().handleRemotePlayerAction(action, data);
        }
    }
    
    public boolean isConnected() {
        return jedisPool != null && !jedisPool.isClosed();
    }
}
