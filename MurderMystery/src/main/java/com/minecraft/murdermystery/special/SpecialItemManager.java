package com.minecraft.murdermystery.special;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.ArenaLocation;
import com.minecraft.murdermystery.arena.GamePlayer;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class SpecialItemManager {
    private final MurderMysteryPlugin plugin;
    private final Map<Location, SpecialItemType> activeItems = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public SpecialItemManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }

    public enum SpecialItemType {
        WISHING_WELL("许愿台", Material.ENCHANTING_TABLE),
        MYSTERY_CAULDRON("神秘炼药锅", Material.CAULDRON);

        private final String displayName;
        private final Material material;

        SpecialItemType(String displayName, Material material) {
            this.displayName = displayName;
            this.material = material;
        }

        public String getDisplayName() {
            return displayName;
        }

        public Material getMaterial() {
            return material;
        }
    }

    public void spawnSpecialItem(Arena arena, SpecialItemType type) {
        List<ArenaLocation> spawnPoints = arena.getGoldSpawnPoints();
        if (spawnPoints.isEmpty()) return;

        ArenaLocation arenaLoc = spawnPoints.get(random.nextInt(spawnPoints.size()));
        Location location = arenaLoc.toLocation();
        if (location == null) return;
        
        location.getBlock().setType(type.getMaterial());
        activeItems.put(location, type);

        arena.broadcast(ChatColor.translateAlternateColorCodes('&', 
            "&6&l" + type.getDisplayName() + " &e已生成！"));
        
        location.getWorld().playSound(location, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 1.5f);
        
        for (int i = 0; i < 20; i++) {
            location.getWorld().spawnParticle(
                Particle.ENCHANTMENT_TABLE,
                location.clone().add(0.5, 1, 0.5),
                50,
                0.5, 0.5, 0.5,
                1
            );
        }

        new BukkitRunnable() {
            int ticks = 0;
            
            @Override
            public void run() {
                if (ticks >= 600 || !activeItems.containsKey(location)) {
                    removeSpecialItem(location);
                    cancel();
                    return;
                }

                location.getWorld().spawnParticle(
                    Particle.VILLAGER_HAPPY,
                    location.clone().add(0.5, 1, 0.5),
                    2,
                    0.3, 0.3, 0.3,
                    0
                );
                
                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    public void handleInteraction(Player player, Location location) {
        SpecialItemType type = activeItems.get(location);
        if (type == null) return;

        GamePlayer gamePlayer = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        if (gamePlayer == null || !gamePlayer.isAlive()) return;

        switch (type) {
            case WISHING_WELL:
                handleWishingWell(player, gamePlayer, location);
                break;
            case MYSTERY_CAULDRON:
                handleMysteryCauldron(player, gamePlayer, location);
                break;
        }
    }

    private void handleWishingWell(Player player, GamePlayer gamePlayer, Location location) {
        int cost = 5;
        if (gamePlayer.getGoldIngots() < cost) {
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&c你需要 " + cost + " 个金锭才能使用许愿台！"));
            return;
        }

        gamePlayer.setGoldIngots(gamePlayer.getGoldIngots() - cost);
        removeSpecialItem(location);

        int effect = random.nextInt(100);
        
        if (effect < 30) {
            player.addPotionEffect(new org.bukkit.potion.PotionEffect(
                org.bukkit.potion.PotionEffectType.SPEED, 600, 1));
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a你获得了 &e速度 II &a效果！"));
        } else if (effect < 60) {
            player.addPotionEffect(new org.bukkit.potion.PotionEffect(
                org.bukkit.potion.PotionEffectType.JUMP, 600, 2));
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a你获得了 &e跳跃提升 III &a效果！"));
        } else if (effect < 85) {
            int goldReward = random.nextInt(3) + 3;
            gamePlayer.setGoldIngots(gamePlayer.getGoldIngots() + goldReward);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a你获得了 &6" + goldReward + " 个金锭&a！"));
        } else {
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&c你什么都没得到..."));
        }

        location.getWorld().playSound(location, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
        location.getWorld().spawnParticle(Particle.FIREWORKS_SPARK, 
            location.clone().add(0.5, 1, 0.5), 30, 0.5, 0.5, 0.5, 0.1);
    }

    private void handleMysteryCauldron(Player player, GamePlayer gamePlayer, Location location) {
        int cost = 8;
        if (gamePlayer.getGoldIngots() < cost) {
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&c你需要 " + cost + " 个金锭才能使用神秘炼药锅！"));
            return;
        }

        gamePlayer.setGoldIngots(gamePlayer.getGoldIngots() - cost);
        removeSpecialItem(location);

        int effect = random.nextInt(100);
        
        if (effect < 40) {
            player.addPotionEffect(new org.bukkit.potion.PotionEffect(
                org.bukkit.potion.PotionEffectType.INVISIBILITY, 200, 0));
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a你获得了 &e隐身 &a效果！"));
        } else if (effect < 70) {
            player.addPotionEffect(new org.bukkit.potion.PotionEffect(
                org.bukkit.potion.PotionEffectType.REGENERATION, 300, 1));
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a你获得了 &e生命恢复 II &a效果！"));
        } else if (effect < 90) {
            player.addPotionEffect(new org.bukkit.potion.PotionEffect(
                org.bukkit.potion.PotionEffectType.DAMAGE_RESISTANCE, 400, 0));
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a你获得了 &e抗性提升 &a效果！"));
        } else {
            player.addPotionEffect(new org.bukkit.potion.PotionEffect(
                org.bukkit.potion.PotionEffectType.CONFUSION, 200, 0));
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&c你获得了负面效果..."));
        }

        location.getWorld().playSound(location, Sound.BLOCK_BREWING_STAND_BREW, 1.0f, 1.0f);
        location.getWorld().spawnParticle(Particle.SPELL_WITCH, 
            location.clone().add(0.5, 1, 0.5), 50, 0.3, 0.5, 0.3, 0.1);
    }

    public void removeSpecialItem(Location location) {
        if (location == null || location.getWorld() == null) {
            activeItems.remove(location);
            return;
        }
        
        SpecialItemType type = activeItems.remove(location);
        if (type != null && location.getBlock().getType() == type.getMaterial()) {
            location.getBlock().setType(Material.AIR);
        }
    }

    public void removeAllSpecialItems() {
        new ArrayList<>(activeItems.keySet()).forEach(this::removeSpecialItem);
    }
}
