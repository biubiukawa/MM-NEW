package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.database.PlayerStats;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class DeathWordsGUI extends BaseGUI {

    private final MurderMysteryPlugin plugin;
    private int page = 0;
    private static final int ITEMS_PER_PAGE = 21;

    public DeathWordsGUI(Player player, MurderMysteryPlugin plugin) {
        super(player, ChatColor.translateAlternateColorCodes('&',
            plugin.getConfigManager().getShopConfig().getString("GUI.DeathWordShop.Title", "&e&l遗言商店")), 6);
        this.plugin = plugin;
    }

    @Override
    public void setContents() {
        updateInventory();
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        
        // 防止物品粘滞：禁止所有点击操作
        if (event.getClick().isShiftClick() || event.getClick().name().contains("DROP")) {
            return;
        }
        
        int slot = event.getRawSlot();
        if (slot >= inventory.getSize() || slot < 0) return;

        PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(player.getUniqueId());
        if (stats == null) return;

        int totalWords = plugin.getDeathWordManager().getWordCount();
        
        // 返回主菜单
        if (slot == 49) {
            player.closeInventory();
            org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
                plugin.getShopGUI().openMainShop(player);
            }, 1L);
            return;
        }
        
        // Navigation
        if (slot == 45 && page > 0) {
            page--;
            updateInventory();
            return;
        } else if (slot == 53 && (page + 1) * ITEMS_PER_PAGE < totalWords) {
            page++;
            updateInventory();
            return;
        }

        // Clicked a word
        int itemIndex = -1;
        // Slots mapping: 
        // 10,11,12,13,14,15,16
        // 19,20,21,22,23,24,25
        // 28,29,30,31,32,33,34
        if (slot >= 10 && slot <= 16) itemIndex = slot - 10;
        else if (slot >= 19 && slot <= 25) itemIndex = slot - 19 + 7;
        else if (slot >= 28 && slot <= 34) itemIndex = slot - 28 + 14;

        if (itemIndex != -1) {
            int wordId = page * ITEMS_PER_PAGE + itemIndex;
            if (wordId < totalWords) {
                com.minecraft.murdermystery.game.DeathWordManager.DeathWord deathWord = 
                    plugin.getDeathWordManager().getDeathWordObject(wordId);
                
                if (deathWord == null) return;
                
                boolean isDefault = deathWord.isDefault();
                boolean isUnlocked = stats.getUnlockedDeathWords().contains(wordId);
                
                if (isDefault || isUnlocked) {
                    // Select word
                    stats.setSelectedDeathWord(wordId);
                    saveStatsWithMerge(stats);
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&', "&a成功装备遗言！"));
                    player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
                    updateInventory();
                } else {
                    // Try to buy
                    int price = deathWord.getPrice();
                    if (stats.getCoins() >= price) {
                        stats.setCoins(stats.getCoins() - price);
                        stats.getUnlockedDeathWords().add(wordId);
                        stats.setSelectedDeathWord(wordId);
                        saveStatsWithMerge(stats);
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&', "&a成功解锁并装备遗言！"));
                        player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                        updateInventory();
                    } else {
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&', "&c硬币不足！需要 " + price + " 硬币。"));
                        player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                    }
                }
            }
        }
    }

    /**
     * 保存统计数据 - 先加载数据库最新数据再合并，防止覆盖其他服务器写入的数据
     */
    private void saveStatsWithMerge(PlayerStats localStats) {
        // 使用统一的安全保存与同步方法，防止数据重复计算
        plugin.getArenaManager().saveAndSyncPlayerStats(player.getUniqueId());
    }
    
    private void updateInventory() {
        inventory.clear();

        // Border
        ItemStack glass = plugin.getGameItemManager().createItem(Material.BLACK_STAINED_GLASS_PANE, " ", new ArrayList<>());
        for (int i = 0; i < 9; i++) inventory.setItem(i, glass);
        for (int i = 45; i < 54; i++) inventory.setItem(i, glass);
        inventory.setItem(9, glass); inventory.setItem(17, glass);
        inventory.setItem(18, glass); inventory.setItem(26, glass);
        inventory.setItem(27, glass); inventory.setItem(35, glass);
        inventory.setItem(36, glass); inventory.setItem(44, glass);

        PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(player.getUniqueId());
        if (stats == null) return;

        // Info
        ItemStack info = plugin.getGameItemManager().createItem(
            Material.GOLD_INGOT,
            ChatColor.translateAlternateColorCodes('&', "&e&l你的硬币: &6" + stats.getCoins()),
            List.of(ChatColor.translateAlternateColorCodes('&', "&7参与游戏获得更多硬币！"))
        );
        inventory.setItem(4, info);

        // 返回按钮
        ItemStack backButton = plugin.getGameItemManager().createItem(Material.ARROW, "§e返回主菜单", new ArrayList<>());
        inventory.setItem(49, backButton);
        
        // Navigation
        if (page > 0) {
            inventory.setItem(45, plugin.getGameItemManager().createItem(Material.ARROW, "§a上一页", new ArrayList<>()));
        }
        
        int totalWords = plugin.getDeathWordManager().getWordCount();
        if ((page + 1) * ITEMS_PER_PAGE < totalWords) {
            inventory.setItem(53, plugin.getGameItemManager().createItem(Material.ARROW, "§a下一页", new ArrayList<>()));
        }

        // Words
        int slotRowStart = 10;
        int slotIndex = 0;
        
        for (int i = page * ITEMS_PER_PAGE; i < Math.min((page + 1) * ITEMS_PER_PAGE, totalWords); i++) {
            int currentSlot = slotRowStart + (slotIndex / 7) * 9 + (slotIndex % 7);
            
            com.minecraft.murdermystery.game.DeathWordManager.DeathWord deathWord = 
                plugin.getDeathWordManager().getDeathWordObject(i);
            if (deathWord == null) continue;
            
            boolean isDefault = deathWord.isDefault();
            boolean isUnlocked = (isDefault || stats.getUnlockedDeathWords().contains(i));
            boolean isSelected = (stats.getSelectedDeathWord() == i);
            
            String wordText = deathWord.getText();
            int price = deathWord.getPrice();
            
            Material mat = isUnlocked ? Material.PAPER : Material.MAP;
            String name = ChatColor.translateAlternateColorCodes('&', "&f遗言 #" + i);
            
            List<String> lore = new ArrayList<>();
            lore.add("");
            lore.add(ChatColor.translateAlternateColorCodes('&', wordText));
            lore.add("");
            
            if (isSelected) {
                lore.add(ChatColor.translateAlternateColorCodes('&', "&a&l已装备"));
                mat = Material.ENCHANTED_BOOK;
            } else if (isUnlocked) {
                lore.add(ChatColor.translateAlternateColorCodes('&', "&e点击装备"));
            } else {
                lore.add(ChatColor.translateAlternateColorCodes('&', "&c未解锁"));
                lore.add(ChatColor.translateAlternateColorCodes('&', "&6价格: &e" + price + " 硬币"));
                lore.add(ChatColor.translateAlternateColorCodes('&', "&e点击购买"));
            }
            
            ItemStack item = plugin.getGameItemManager().createItem(mat, name, lore);
            
            // Add enchantment glow for selected item
            if (isSelected) {
                ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    meta.addEnchant(org.bukkit.enchantments.Enchantment.DURABILITY, 1, true);
                    meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
                    item.setItemMeta(meta);
                }
            }
            
            inventory.setItem(currentSlot, item);
            slotIndex++;
        }
    }
}
