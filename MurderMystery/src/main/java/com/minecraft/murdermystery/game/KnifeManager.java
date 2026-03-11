package com.minecraft.murdermystery.game;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * 刀具管理器
 */
public class KnifeManager {
    
    private final MurderMysteryPlugin plugin;
    private final Map<String, KnifeType> knifeTypes;
    private String defaultKnife;
    
    public KnifeManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
        this.knifeTypes = new HashMap<>();
        loadKnives();
    }
    
    /**
     * 从配置文件加载刀具
     */
    public void loadKnives() {
        knifeTypes.clear();
        
        ConfigurationSection knivesSection = plugin.getConfigManager().getShopConfig()
            .getConfigurationSection("Knives.Types");
        
        if (knivesSection == null) {
            plugin.getLogger().warning("No knives configured in shop.yml!");
            return;
        }
        
        for (String key : knivesSection.getKeys(false)) {
            ConfigurationSection knifeSection = knivesSection.getConfigurationSection(key);
            if (knifeSection == null) continue;
            
            try {
                String displayName = knifeSection.getString("DisplayName", "&7" + key);
                Material material = Material.valueOf(knifeSection.getString("Material", "IRON_SWORD"));
                int price = knifeSection.getInt("Price", 0);
                List<String> lore = knifeSection.getStringList("Lore");
                String particleName = knifeSection.getString("Particle", "SMOKE_NORMAL");
                String soundName = knifeSection.getString("Sound", "BLOCK_ANVIL_LAND");
                boolean isDefault = knifeSection.getBoolean("Default", false);
                
                // Parse particle (compatible with 1.8-1.18.2)
                Particle particle = parseParticle(particleName);
                
                // Parse sound (compatible with 1.8-1.18.2)
                Sound sound = parseSound(soundName);
                
                KnifeType knife = new KnifeType(key, displayName, material, price, lore, particle, sound);
                knifeTypes.put(key, knife);
                
                if (isDefault) {
                    defaultKnife = key;
                }
                
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to load knife: " + key + " - " + e.getMessage());
            }
        }
        
        // Ensure we have a default knife
        if (defaultKnife == null && !knifeTypes.isEmpty()) {
            defaultKnife = knifeTypes.keySet().iterator().next();
        }
        
        plugin.getLogger().info("Loaded " + knifeTypes.size() + " knife types");
    }
    
    /**
     * 解析粒子效果（兼容1.8-1.18.2）
     */
    private Particle parseParticle(String name) {
        try {
            return Particle.valueOf(name);
        } catch (IllegalArgumentException e) {
            // Fallback for version compatibility
            switch (name.toUpperCase()) {
                case "BONE_MEAL":
                    // 1.8 doesn't have BONE_MEAL, use VILLAGER_HAPPY
                    try {
                        return Particle.valueOf("BONE_MEAL");
                    } catch (IllegalArgumentException ex) {
                        return Particle.VILLAGER_HAPPY;
                    }
                case "FIREWORKS_SPARK":
                    return Particle.FIREWORKS_SPARK;
                case "SMOKE_NORMAL":
                    return Particle.SMOKE_NORMAL;
                case "FLAME":
                    return Particle.FLAME;
                default:
                    return Particle.VILLAGER_HAPPY;
            }
        }
    }
    
    /**
     * 解析音效（兼容1.8-1.18.2）
     */
    private Sound parseSound(String name) {
        try {
            return Sound.valueOf(name);
        } catch (IllegalArgumentException e) {
            // Fallback for version compatibility
            switch (name.toUpperCase()) {
                case "BLOCK_WOOD_HIT":
                    try {
                        return Sound.valueOf("BLOCK_WOOD_HIT");
                    } catch (IllegalArgumentException ex) {
                        return Sound.valueOf("DIG_WOOD");
                    }
                case "BLOCK_ANVIL_LAND":
                    try {
                        return Sound.valueOf("BLOCK_ANVIL_LAND");
                    } catch (IllegalArgumentException ex) {
                        return Sound.valueOf("ANVIL_LAND");
                    }
                case "BLOCK_BELL_USE":
                    try {
                        return Sound.valueOf("BLOCK_BELL_USE");
                    } catch (IllegalArgumentException ex) {
                        return Sound.valueOf("BLOCK_ANVIL_LAND");
                    }
                case "BLOCK_AMETHYST_BLOCK_HIT":
                    try {
                        return Sound.valueOf("BLOCK_AMETHYST_BLOCK_HIT");
                    } catch (IllegalArgumentException ex) {
                        return Sound.valueOf("BLOCK_GLASS_HIT");
                    }
                case "ENTITY_SKELETON_HURT":
                    try {
                        return Sound.valueOf("ENTITY_SKELETON_HURT");
                    } catch (IllegalArgumentException ex) {
                        return Sound.valueOf("SKELETON_HURT");
                    }
                case "ENTITY_BLAZE_SHOOT":
                    try {
                        return Sound.valueOf("ENTITY_BLAZE_SHOOT");
                    } catch (IllegalArgumentException ex) {
                        return Sound.valueOf("BLAZE_BREATH");
                    }
                default:
                    try {
                        return Sound.valueOf("BLOCK_ANVIL_LAND");
                    } catch (IllegalArgumentException ex) {
                        return Sound.valueOf("ANVIL_LAND");
                    }
            }
        }
    }
    
    /**
     * 获取刀具类型
     */
    public KnifeType getKnifeType(String id) {
        return knifeTypes.get(id);
    }
    
    /**
     * 获取所有刀具类型
     */
    public Collection<KnifeType> getAllKnifeTypes() {
        return knifeTypes.values();
    }
    
    /**
     * 获取默认刀具ID
     */
    public String getDefaultKnifeId() {
        return defaultKnife != null ? defaultKnife : "IRON_SWORD";
    }
    
    /**
     * 播放击杀效果
     */
    public void playKillEffect(Player killer, Player victim, String knifeId) {
        KnifeType knife = getKnifeType(knifeId);
        if (knife == null) {
            knife = getKnifeType(getDefaultKnifeId());
        }
        if (knife == null) return;
        
        // Spawn particles at victim location
        if (knife.getParticle() != null) {
            try {
                victim.getWorld().spawnParticle(
                    knife.getParticle(),
                    victim.getLocation().add(0, 1, 0),
                    30,
                    0.5, 0.5, 0.5,
                    0.1
                );
            } catch (Exception e) {
                // Particle spawning failed, ignore
            }
        }
        
        // Play sound to nearby players
        if (knife.getSound() != null) {
            try {
                victim.getWorld().playSound(victim.getLocation(), knife.getSound(), 1.0f, 1.0f);
            } catch (Exception e) {
                // Sound playing failed, ignore
            }
        }
    }
    
    /**
     * 刀具类型数据类
     */
    public static class KnifeType {
        private final String id;
        private final String displayName;
        private final Material material;
        private final int price;
        private final List<String> lore;
        private final Particle particle;
        private final Sound sound;
        
        public KnifeType(String id, String displayName, Material material, int price, 
                        List<String> lore, Particle particle, Sound sound) {
            this.id = id;
            this.displayName = displayName;
            this.material = material;
            this.price = price;
            this.lore = lore;
            this.particle = particle;
            this.sound = sound;
        }
        
        public String getId() { return id; }
        public String getDisplayName() { return displayName; }
        public Material getMaterial() { return material; }
        public int getPrice() { return price; }
        public List<String> getLore() { return lore; }
        public Particle getParticle() { return particle; }
        public Sound getSound() { return sound; }
    }
}
