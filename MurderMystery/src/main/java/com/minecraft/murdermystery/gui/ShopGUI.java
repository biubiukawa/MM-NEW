package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.database.PlayerStats;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * 主商店GUI - 二级菜单入口
 */
public class ShopGUI implements Listener {
    
    private final MurderMysteryPlugin plugin;
    
    public ShopGUI(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * 打开主商店GUI
     */
    public void openMainShop(Player player) {
        String title = ChatColor.translateAlternateColorCodes('&',
            plugin.getConfigManager().getShopConfig().getString("GUI.MainShop.Title", "&6&l商店"));
        int size = plugin.getConfigManager().getShopConfig().getInt("GUI.MainShop.Size", 27);
        
        Inventory inv = Bukkit.createInventory(null, size, title);
        
        // 刀具商店按钮
        int knifeSlot = plugin.getConfigManager().getShopConfig().getInt("GUI.MainShop.Items.Knives.Slot", 11);
        String knifeMaterial = plugin.getConfigManager().getShopConfig().getString("GUI.MainShop.Items.Knives.Material", "IRON_SWORD");
        String knifeName = plugin.getConfigManager().getShopConfig().getString("GUI.MainShop.Items.Knives.DisplayName", "&c&l刀具商店");
        List<String> knifeLore = plugin.getConfigManager().getShopConfig().getStringList("GUI.MainShop.Items.Knives.Lore");
        
        ItemStack knifeItem = createItem(knifeMaterial, knifeName, knifeLore);
        inv.setItem(knifeSlot, knifeItem);
        
        // 遗言商店按钮
        int deathWordSlot = plugin.getConfigManager().getShopConfig().getInt("GUI.MainShop.Items.DeathWords.Slot", 15);
        String deathWordMaterial = plugin.getConfigManager().getShopConfig().getString("GUI.MainShop.Items.DeathWords.Material", "PAPER");
        String deathWordName = plugin.getConfigManager().getShopConfig().getString("GUI.MainShop.Items.DeathWords.DisplayName", "&e&l遗言商店");
        List<String> deathWordLore = plugin.getConfigManager().getShopConfig().getStringList("GUI.MainShop.Items.DeathWords.Lore");
        
        ItemStack deathWordItem = createItem(deathWordMaterial, deathWordName, deathWordLore);
        inv.setItem(deathWordSlot, deathWordItem);
        
        player.openInventory(inv);
    }
    
    /**
     * 创建物品
     */
    private ItemStack createItem(String materialName, String displayName, List<String> lore) {
        Material material;
        try {
            material = Material.valueOf(materialName);
        } catch (IllegalArgumentException e) {
            material = Material.STONE;
        }
        
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', displayName));
            
            List<String> coloredLore = new ArrayList<>();
            for (String line : lore) {
                coloredLore.add(ChatColor.translateAlternateColorCodes('&', line));
            }
            meta.setLore(coloredLore);
            
            item.setItemMeta(meta);
        }
        
        return item;
    }
    
    /**
     * 处理主商店GUI点击
     */
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        
        String title = ChatColor.translateAlternateColorCodes('&',
            plugin.getConfigManager().getShopConfig().getString("GUI.MainShop.Title", "&6&l商店"));
        
        if (!event.getView().getTitle().equals(title)) return;
        
        event.setCancelled(true);
        
        // 防止物品粘滞：禁止所有点击操作
        if (event.getClick().isShiftClick() || event.getClick().name().contains("DROP")) {
            return;
        }
        
        if (event.getCurrentItem() == null || event.getCurrentItem().getType() == Material.AIR) {
            return;
        }
        
        int knifeSlot = plugin.getConfigManager().getShopConfig().getInt("GUI.MainShop.Items.Knives.Slot", 11);
        int deathWordSlot = plugin.getConfigManager().getShopConfig().getInt("GUI.MainShop.Items.DeathWords.Slot", 15);
        
        if (event.getSlot() == knifeSlot) {
            // 打开刀具商店
            player.closeInventory();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                plugin.getKnifeShopGUI().openKnifeShop(player);
            }, 1L);
        } else if (event.getSlot() == deathWordSlot) {
            // 打开遗言商店
            player.closeInventory();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                DeathWordsGUI gui = new DeathWordsGUI(player, plugin);
                plugin.getGuiManager().openGUI(player, gui);
            }, 1L);
        }
    }
}
