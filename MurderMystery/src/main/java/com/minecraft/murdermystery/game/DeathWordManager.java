package com.minecraft.murdermystery.game;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import org.bukkit.ChatColor;
import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.Map;

public class DeathWordManager {
    
    private final MurderMysteryPlugin plugin;
    private final Map<Integer, DeathWord> deathWords = new HashMap<>();
    
    public DeathWordManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
        loadDeathWords();
    }
    
    /**
     * 从配置文件加载遗言
     */
    public void loadDeathWords() {
        deathWords.clear();
        
        ConfigurationSection wordsSection = plugin.getConfigManager().getShopConfig()
            .getConfigurationSection("DeathWords.Words");
        
        if (wordsSection == null) {
            plugin.getLogger().warning("No death words configured in shop.yml!");
            // Add default death word
            deathWords.put(0, new DeathWord(0, "&7我死的太快，没来得及留遗言...", 0, true));
            return;
        }
        
        for (String key : wordsSection.getKeys(false)) {
            try {
                int id = Integer.parseInt(key);
                ConfigurationSection wordSection = wordsSection.getConfigurationSection(key);
                if (wordSection == null) continue;
                
                String text = wordSection.getString("Text", "...");
                int price = wordSection.getInt("Price", 0);
                boolean isDefault = wordSection.getBoolean("Default", false);
                
                deathWords.put(id, new DeathWord(id, text, price, isDefault));
                
            } catch (NumberFormatException e) {
                plugin.getLogger().warning("Invalid death word ID: " + key);
            }
        }
        
        plugin.getLogger().info("Loaded " + deathWords.size() + " death words");
    }
    
    /**
     * 获取遗言文本（带颜色代码）
     */
    public String getDeathWord(int id) {
        DeathWord word = deathWords.get(id);
        if (word == null) {
            word = deathWords.get(0);
        }
        if (word == null) {
            return ChatColor.GRAY + "...";
        }
        return ChatColor.translateAlternateColorCodes('&', word.getText());
    }
    
    /**
     * 获取遗言数量
     */
    public int getWordCount() {
        return deathWords.size();
    }
    
    /**
     * 获取原始遗言文本（不带颜色代码）
     */
    public String getRawWord(int id) {
        DeathWord word = deathWords.get(id);
        if (word == null) {
            word = deathWords.get(0);
        }
        if (word == null) {
            return "...";
        }
        return word.getText();
    }
    
    /**
     * 获取遗言对象
     */
    public DeathWord getDeathWordObject(int id) {
        return deathWords.get(id);
    }
    
    /**
     * 获取所有遗言
     */
    public Map<Integer, DeathWord> getAllDeathWords() {
        return new HashMap<>(deathWords);
    }
    
    /**
     * 遗言数据类
     */
    public static class DeathWord {
        private final int id;
        private final String text;
        private final int price;
        private final boolean isDefault;
        
        public DeathWord(int id, String text, int price, boolean isDefault) {
            this.id = id;
            this.text = text;
            this.price = price;
            this.isDefault = isDefault;
        }
        
        public int getId() { return id; }
        public String getText() { return text; }
        public int getPrice() { return price; }
        public boolean isDefault() { return isDefault; }
    }
}

