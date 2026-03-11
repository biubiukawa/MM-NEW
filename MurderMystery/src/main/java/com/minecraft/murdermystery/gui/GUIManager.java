package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class GUIManager implements Listener {
    private final MurderMysteryPlugin plugin;
    private final Map<UUID, BaseGUI> openGuis = new HashMap<>();

    public GUIManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    public void openGUI(Player player, BaseGUI gui) {
        openGuis.put(player.getUniqueId(), gui);
        gui.open();
    }
    
    public void giveLobbyItems(Player player) {
        player.getInventory().clear();
        
        if (plugin.getConfigManager().getMainConfig().getBoolean("Lobby.RandomMatchItem.Enabled", true)) {
            int slot = plugin.getConfigManager().getMainConfig().getInt("Lobby.RandomMatchItem.Slot", 0);
            String materialStr = plugin.getConfigManager().getMainConfig().getString("Lobby.RandomMatchItem.Material", "CLOCK");
            String name = plugin.getConfigManager().getMainConfig().getString("Lobby.RandomMatchItem.Name", "&a&l随机匹配 &7(右键)");
            
            org.bukkit.Material material = org.bukkit.Material.matchMaterial(materialStr);
            if (material != null) {
                org.bukkit.inventory.ItemStack item = new org.bukkit.inventory.ItemStack(material);
                org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    meta.setDisplayName(org.bukkit.ChatColor.translateAlternateColorCodes('&', name));
                    item.setItemMeta(meta);
                }
                player.getInventory().setItem(slot, item);
            }
        }
        
        if (plugin.getConfigManager().getMainConfig().getBoolean("Lobby.MapSelectorItem.Enabled", true)) {
            int slot = plugin.getConfigManager().getMainConfig().getInt("Lobby.MapSelectorItem.Slot", 4);
            String materialStr = plugin.getConfigManager().getMainConfig().getString("Lobby.MapSelectorItem.Material", "OAK_SIGN");
            String name = plugin.getConfigManager().getMainConfig().getString("Lobby.MapSelectorItem.Name", "&e&l选择地图 &7(右键)");
            
            org.bukkit.Material material = org.bukkit.Material.matchMaterial(materialStr);
            if (material != null) {
                org.bukkit.inventory.ItemStack item = new org.bukkit.inventory.ItemStack(material);
                org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    meta.setDisplayName(org.bukkit.ChatColor.translateAlternateColorCodes('&', name));
                    item.setItemMeta(meta);
                }
                player.getInventory().setItem(slot, item);
            }
        }
        
        if (plugin.getConfigManager().getMainConfig().getBoolean("Lobby.StatsItem.Enabled", true)) {
            int slot = plugin.getConfigManager().getMainConfig().getInt("Lobby.StatsItem.Slot", 7);
            String materialStr = plugin.getConfigManager().getMainConfig().getString("Lobby.StatsItem.Material", "PLAYER_HEAD");
            String name = plugin.getConfigManager().getMainConfig().getString("Lobby.StatsItem.Name", "&b&l我的统计 &7(右键)");
            
            org.bukkit.Material material = org.bukkit.Material.matchMaterial(materialStr);
            if (material != null) {
                org.bukkit.inventory.ItemStack item = new org.bukkit.inventory.ItemStack(material);
                org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    meta.setDisplayName(org.bukkit.ChatColor.translateAlternateColorCodes('&', name));
                    item.setItemMeta(meta);
                }
                player.getInventory().setItem(slot, item);
            }
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        
        Player player = (Player) event.getWhoClicked();
        BaseGUI gui = openGuis.get(player.getUniqueId());
        
        if (gui != null && event.getInventory().equals(gui.getInventory())) {
            event.setCancelled(true);
            gui.handleClick(event);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player) {
            Player player = (Player) event.getPlayer();
            BaseGUI gui = openGuis.get(player.getUniqueId());
            
            if (gui != null && event.getInventory().equals(gui.getInventory())) {
                openGuis.remove(player.getUniqueId());
            }
        }
    }

    public void closeAll() {
        for (UUID uuid : openGuis.keySet()) {
            Player player = plugin.getServer().getPlayer(uuid);
            if (player != null) {
                player.closeInventory();
            }
        }
        openGuis.clear();
    }
}
