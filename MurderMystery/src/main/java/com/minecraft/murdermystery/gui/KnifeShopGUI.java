package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.database.PlayerStats;
import com.minecraft.murdermystery.game.KnifeManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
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
 * 刀具商店GUI
 */
public class KnifeShopGUI implements Listener {
    
    private final MurderMysteryPlugin plugin;
    
    public KnifeShopGUI(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * 打开刀具商店
     */
    public void openKnifeShop(Player player) {
        String title = ChatColor.translateAlternateColorCodes('&',
            plugin.getConfigManager().getShopConfig().getString("GUI.KnifeShop.Title", "&c&l刀具商店"));
        int size = plugin.getConfigManager().getShopConfig().getInt("GUI.KnifeShop.Size", 54);
        
        Inventory inv = Bukkit.createInventory(null, size, title);
        
        PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(player.getUniqueId());
        if (stats == null) {
            player.sendMessage(ChatColor.RED + "加载数据中，请稍后再试...");
            return;
        }
        
        int slot = 10;
        for (KnifeManager.KnifeType knife : plugin.getKnifeManager().getAllKnifeTypes()) {
            if (slot >= size - 9) break; // 留出底部空间
            
            ItemStack item = createKnifeItem(knife, stats);
            inv.setItem(slot, item);
            
            slot++;
            if ((slot + 1) % 9 == 8) { // 跳过右边框
                slot += 2;
            }
        }
        
        // 返回按钮
        ItemStack backButton = new ItemStack(Material.ARROW);
        ItemMeta backMeta = backButton.getItemMeta();
        if (backMeta != null) {
            backMeta.setDisplayName(ChatColor.translateAlternateColorCodes('&', "&e返回主菜单"));
            backButton.setItemMeta(backMeta);
        }
        inv.setItem(size - 5, backButton);
        
        player.openInventory(inv);
    }
    
    /**
     * 创建刀具物品
     */
    private ItemStack createKnifeItem(KnifeManager.KnifeType knife, PlayerStats stats) {
        ItemStack item = new ItemStack(knife.getMaterial());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        
        boolean owned = stats.getUnlockedKnives().contains(knife.getId());
        boolean selected = knife.getId().equals(stats.getSelectedKnife());
        boolean isDefault = knife.getPrice() == 0;
        
        // 设置显示名称
        String displayName = ChatColor.translateAlternateColorCodes('&', knife.getDisplayName());
        if (selected) {
            displayName = ChatColor.GREEN + "✔ " + displayName + ChatColor.GRAY + " (已装备)";
        } else if (owned || isDefault) {
            displayName = displayName + ChatColor.GRAY + " (已拥有)";
        } else {
            displayName = displayName + ChatColor.RED + " (未拥有)";
        }
        meta.setDisplayName(displayName);
        
        // 设置Lore
        List<String> lore = new ArrayList<>();
        for (String line : knife.getLore()) {
            lore.add(ChatColor.translateAlternateColorCodes('&', line));
        }
        lore.add("");
        
        if (isDefault) {
            lore.add(ChatColor.GREEN + "默认刀具 - 免费");
        } else if (owned) {
            lore.add(ChatColor.GREEN + "已拥有");
        } else {
            lore.add(ChatColor.YELLOW + "价格: " + ChatColor.GOLD + knife.getPrice() + " 硬币");
            lore.add(ChatColor.GRAY + "你的硬币: " + ChatColor.GOLD + stats.getCoins());
            if (stats.getCoins() >= knife.getPrice()) {
                lore.add("");
                lore.add(ChatColor.GREEN + "点击购买");
            } else {
                lore.add("");
                lore.add(ChatColor.RED + "硬币不足！");
            }
        }
        
        if (owned || isDefault) {
            if (!selected) {
                lore.add("");
                lore.add(ChatColor.YELLOW + "点击装备");
            }
        }
        
        meta.setLore(lore);
        item.setItemMeta(meta);
        
        return item;
    }
    
    /**
     * 处理刀具商店点击
     */
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        
        String title = ChatColor.translateAlternateColorCodes('&',
            plugin.getConfigManager().getShopConfig().getString("GUI.KnifeShop.Title", "&c&l刀具商店"));
        
        if (!event.getView().getTitle().equals(title)) return;
        
        event.setCancelled(true);
        
        // 防止物品粘滞：禁止所有点击操作
        if (event.getClick().isShiftClick() || event.getClick().name().contains("DROP")) {
            return;
        }
        
        if (event.getCurrentItem() == null || event.getCurrentItem().getType() == Material.AIR) {
            return;
        }
        
        // 返回按钮
        if (event.getCurrentItem().getType() == Material.ARROW) {
            player.closeInventory();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                plugin.getShopGUI().openMainShop(player);
            }, 1L);
            return;
        }
        
        // 查找点击的刀具
        Material clickedMaterial = event.getCurrentItem().getType();
        KnifeManager.KnifeType clickedKnife = null;
        
        for (KnifeManager.KnifeType knife : plugin.getKnifeManager().getAllKnifeTypes()) {
            if (knife.getMaterial() == clickedMaterial) {
                clickedKnife = knife;
                break;
            }
        }
        
        if (clickedKnife == null) return;
        
        handleKnifePurchaseOrEquip(player, clickedKnife);
    }
    
    /**
     * 处理刀具购买或装备
     */
    private void handleKnifePurchaseOrEquip(Player player, KnifeManager.KnifeType knife) {
        PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(player.getUniqueId());
        if (stats == null) {
            player.sendMessage(ChatColor.RED + "数据加载失败，请重试！");
            return;
        }
        
        boolean owned = stats.getUnlockedKnives().contains(knife.getId());
        boolean isDefault = knife.getPrice() == 0;
        
        if (!owned && !isDefault) {
            // 购买刀具
            if (stats.getCoins() < knife.getPrice()) {
                player.sendMessage(ChatColor.RED + "硬币不足！需要 " + knife.getPrice() + " 硬币。");
                try {
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                } catch (Exception ignored) {}
                return;
            }
            
            // 扣除硬币
            stats.setCoins(stats.getCoins() - knife.getPrice());
            stats.getUnlockedKnives().add(knife.getId());
            
            // 合并最新数据并保存到数据库（安全同步，防止覆盖和重复计算）
            plugin.getArenaManager().saveAndSyncPlayerStats(player.getUniqueId());
            
            player.sendMessage(ChatColor.GREEN + "成功购买 " + 
                ChatColor.translateAlternateColorCodes('&', knife.getDisplayName()) + ChatColor.GREEN + "！");
            try {
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
            } catch (Exception ignored) {}
            
            // 刷新GUI
            openKnifeShop(player);
            
        } else if (owned || isDefault) {
            // 装备刀具
            if (knife.getId().equals(stats.getSelectedKnife())) {
                player.sendMessage(ChatColor.YELLOW + "已经装备了这把刀具！");
                return;
            }
            
            stats.setSelectedKnife(knife.getId());
            
            // 合并最新数据并保存到数据库（安全同步，防止覆盖和重复计算）
            plugin.getArenaManager().saveAndSyncPlayerStats(player.getUniqueId());
            
            player.sendMessage(ChatColor.GREEN + "已装备 " + 
                ChatColor.translateAlternateColorCodes('&', knife.getDisplayName()) + ChatColor.GREEN + "！");
            try {
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
            } catch (Exception ignored) {}
            
            // 刷新GUI
            openKnifeShop(player);
        }
    }
}
