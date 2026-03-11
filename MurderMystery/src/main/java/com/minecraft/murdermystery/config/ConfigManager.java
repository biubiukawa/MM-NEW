package com.minecraft.murdermystery.config;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import lombok.Getter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

@Getter
public class ConfigManager {
    
    private final MurderMysteryPlugin plugin;
    private FileConfiguration mainConfig;
    private FileConfiguration messagesConfig;
    private FileConfiguration arenasConfig;
    private FileConfiguration rewardsConfig;
    private FileConfiguration shopConfig;
    
    public ConfigManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    public void loadConfigs() {
        mainConfig = loadAndUpdateConfig("config.yml");
        messagesConfig = loadAndUpdateConfig("messages.yml");
        rewardsConfig = loadAndUpdateConfig("rewards.yml");
        shopConfig = loadAndUpdateConfig("shop.yml");
        arenasConfig = loadConfig("arenas.yml"); // Arenas config doesn't need to be updated with defaults
    }

    private FileConfiguration loadAndUpdateConfig(String fileName) {
        File file = new File(plugin.getDataFolder(), fileName);
        
        if (!file.exists()) {
            saveDefaultConfig(fileName);
            return loadConfig(fileName);
        }

        // Load existing config
        FileConfiguration existingConfig = YamlConfiguration.loadConfiguration(file);
        boolean needsUpdate = false;
        
        try (InputStream in = plugin.getResource(fileName)) {
            if (in != null) {
                YamlConfiguration defaultConfig = YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                for (String key : defaultConfig.getKeys(true)) {
                    if (!existingConfig.contains(key)) {
                        needsUpdate = true;
                        break;
                    }
                }
                
                if (needsUpdate) {
                    // Save old config values
                    java.util.Map<String, Object> oldValues = new java.util.HashMap<>();
                    for (String key : existingConfig.getKeys(true)) {
                        if (!existingConfig.isConfigurationSection(key)) {
                            oldValues.put(key, existingConfig.get(key));
                        }
                    }
                    
                    // Backup old file
                    File backup = new File(plugin.getDataFolder(), fileName + ".backup");
                    if (backup.exists()) backup.delete();
                    file.renameTo(backup);
                    
                    // Save default config (with comments)
                    saveDefaultConfig(fileName);
                    
                    // Load the newly saved default config
                    FileConfiguration newConfig = loadConfig(fileName);
                    
                    // Restore old values
                    for (java.util.Map.Entry<String, Object> entry : oldValues.entrySet()) {
                        if (newConfig.contains(entry.getKey())) {
                            newConfig.set(entry.getKey(), entry.getValue());
                        }
                    }
                    
                    // Save updated config
                    newConfig.save(file);
                    plugin.getLogger().info("Updated " + fileName + " with new keys while preserving your settings!");
                    return newConfig;
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to update config " + fileName + ": " + e.getMessage());
        }
        
        return existingConfig;
    }
    
    private void saveDefaultConfig(String fileName) {
        File file = new File(plugin.getDataFolder(), fileName);
        if (!file.exists()) {
            plugin.getDataFolder().mkdirs();
            try (InputStream in = plugin.getResource(fileName)) {
                if (in != null) {
                    Files.copy(in, file.toPath());
                } else {
                    file.createNewFile();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
    
    private FileConfiguration loadConfig(String fileName) {
        File file = new File(plugin.getDataFolder(), fileName);
        return YamlConfiguration.loadConfiguration(file);
    }
    
    public void saveConfig(String fileName, FileConfiguration config) {
        File file = new File(plugin.getDataFolder(), fileName);
        try {
            config.save(file);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    public void reloadConfigs() {
        loadConfigs();
    }
    
    public String getMessage(String path) {
        String message = messagesConfig.getString(path, path);
        return message.replace("&", "§");
    }
    
    public String getMessage(String path, String... replacements) {
        String message = getMessage(path);
        for (int i = 0; i < replacements.length; i += 2) {
            if (i + 1 < replacements.length) {
                message = message.replace(replacements[i], replacements[i + 1]);
            }
        }
        return message;
    }
    
    public void saveArenasConfig() {
        saveConfig("arenas.yml", arenasConfig);
    }
}
