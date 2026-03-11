package com.minecraft.murdermystery.game;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.ArenaLocation;
import com.minecraft.murdermystery.arena.ArenaState;
import org.bukkit.Location;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class GoldSpawnManager {
    private final MurderMysteryPlugin plugin;
    private final Map<Arena, BukkitRunnable> spawnTasks = new HashMap<>();
    private final Map<Arena, Set<Location>> activeGold = new HashMap<>();

    public GoldSpawnManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }

    public void startGoldSpawning(Arena arena) {
        stopGoldSpawning(arena);
        
        activeGold.put(arena, new HashSet<>());
        
        boolean spawnAllOnStart = plugin.getConfigManager().getMainConfig()
            .getBoolean("Gold.SpawnAllOnStart", true);
            
        if (spawnAllOnStart) {
            // 游戏开始时在所有点生成一次金锭
            List<ArenaLocation> spawnPoints = arena.getGoldSpawnPoints();
            for (ArenaLocation arenaLoc : spawnPoints) {
                spawnGoldAt(arenaLoc.toLocation(), arena);
            }
        }
        
        int spawnInterval = plugin.getConfigManager().getMainConfig()
            .getInt("Gold.SpawnInterval", 10);
            
        int initialDelay = plugin.getConfigManager().getMainConfig()
            .getInt("Gold.InitialDelay", spawnInterval);
        
        BukkitRunnable task = new BukkitRunnable() {
            @Override
            public void run() {
                if (arena.getState() != ArenaState.IN_GAME) {
                    cancel();
                    return;
                }
                
                spawnGold(arena);
            }
        };
        
        task.runTaskTimer(plugin, initialDelay * 20L, spawnInterval * 20L);
        spawnTasks.put(arena, task);
    }

    private void spawnGold(Arena arena) {
        List<ArenaLocation> spawnPoints = arena.getGoldSpawnPoints();
        if (spawnPoints.isEmpty()) return;

        String spawnMode = plugin.getConfigManager().getMainConfig()
            .getString("Gold.SpawnMode", "single");
        
        boolean limitEnabled = plugin.getConfigManager().getMainConfig()
            .getBoolean("Gold.LimitEnabled", true);
        
        Set<Location> currentGold = activeGold.getOrDefault(arena, new HashSet<>());
        
        if (spawnMode.equalsIgnoreCase("all")) {
            for (ArenaLocation arenaLoc : spawnPoints) {
                Location loc = arenaLoc.toLocation();
                
                if (limitEnabled && currentGold.contains(loc)) {
                    continue;
                }
                
                spawnGoldAt(loc, arena);
            }
        } else {
            boolean multipleAtSamePoint = plugin.getConfigManager().getMainConfig()
                .getBoolean("Gold.MultipleAtSamePoint", false);
                
            List<ArenaLocation> validPoints = new ArrayList<>(spawnPoints);
            
            // 如果不允许同点叠加，过滤掉已经有金锭的点
            if (!multipleAtSamePoint) {
                validPoints.removeIf(point -> currentGold.contains(point.toLocation()));
            }
            
            if (validPoints.isEmpty()) {
                return; // 没有可用的生成点了
            }
            
            ArenaLocation randomPoint = validPoints.get(
                new Random().nextInt(validPoints.size())
            );
            Location loc = randomPoint.toLocation();
            
            spawnGoldAt(loc, arena);
        }
    }

    private void spawnGoldAt(Location location, Arena arena) {
        if (location.getWorld() == null) return;
        
        location.getWorld().dropItem(
            location.clone().add(0.5, 0.5, 0.5),
            plugin.getGameItemManager().createGoldIngot()
        );
        
        activeGold.computeIfAbsent(arena, k -> new HashSet<>()).add(location);
        
        location.getWorld().spawnParticle(
            org.bukkit.Particle.VILLAGER_HAPPY,
            location.clone().add(0.5, 1, 0.5),
            10,
            0.3, 0.3, 0.3,
            0
        );
    }

    public void stopGoldSpawning(Arena arena) {
        BukkitRunnable task = spawnTasks.remove(arena);
        if (task != null) {
            task.cancel();
        }
        activeGold.remove(arena);
    }

    public void removeActiveGold(Arena arena, Location location) {
        Set<Location> goldSet = activeGold.get(arena);
        if (goldSet != null) {
            goldSet.removeIf(loc -> 
                loc.getWorld() == location.getWorld() && 
                loc.distanceSquared(location) < 4.0 // Removing the closest gold spawn to the picked up item
            );
        }
    }

    public void stopAll() {
        spawnTasks.values().forEach(BukkitRunnable::cancel);
        spawnTasks.clear();
        activeGold.clear();
    }
}
