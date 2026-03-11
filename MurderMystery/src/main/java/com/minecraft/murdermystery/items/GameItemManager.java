package com.minecraft.murdermystery.items;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.GamePlayer;
import com.minecraft.murdermystery.arena.Role;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;
import java.util.List;

public class GameItemManager {
    private final MurderMysteryPlugin plugin;

    public GameItemManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }

    public void giveWaitingItems(Player player) {
        giveWaitingItems(player, false);
    }
    
    public void giveWaitingItems(Player player, boolean canQuickStart) {
        player.getInventory().clear();
        
        // 快速开始物品（槽位0）
        if (canQuickStart && player.hasPermission("murdermystery.quickstart")) {
            ItemStack quickStart = createItem(
                Material.LIME_DYE,
                ChatColor.translateAlternateColorCodes('&', "&a&l快速开始 &7(右键)"),
                Arrays.asList(
                    ChatColor.translateAlternateColorCodes('&', "&7点击后游戏将在5秒后开始！"),
                    ChatColor.translateAlternateColorCodes('&', "&e需要达到最少人数要求")
                )
            );
            player.getInventory().setItem(0, quickStart);
        }
        
        ItemStack shop = createItem(
            Material.EMERALD,
            ChatColor.translateAlternateColorCodes('&', "&6&l商店 &7(右键)"),
            Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7购买刀具和遗言！"),
                ChatColor.translateAlternateColorCodes('&', "&e刀具: &7自定义击杀特效"),
                ChatColor.translateAlternateColorCodes('&', "&e遗言: &7自定义死亡留言")
            )
        );
        
        ItemStack returnLobby = createItem(
            Material.RED_BED,
            ChatColor.translateAlternateColorCodes('&', "&c&l返回大厅 &7(右键)"),
            Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7离开当前竞技场")
            )
        );
        
        player.getInventory().setItem(4, shop);
        player.getInventory().setItem(8, returnLobby);
        player.updateInventory();
    }

    public void giveRoleItems(Player player, GamePlayer gamePlayer, boolean giveSword) {
        player.getInventory().clear();
        
        Role role = gamePlayer.getRole();
        
        switch (role) {
            case MURDERER:
                if (giveSword) {
                    giveMurdererItems(player);
                }
                break;
            case DETECTIVE:
                giveDetectiveItems(player);
                break;
            case INNOCENT:
                giveInnocentItems(player);
                break;
            case SPECTATOR:
                giveSpectatorItems(player);
                break;
        }
        
        player.updateInventory();
    }

    public void giveMurdererItems(Player player) {
        ItemStack sword = createMurdererSword(player);
        player.getInventory().setItem(0, sword);
    }
    
    public ItemStack createMurdererSword(Player player) {
        com.minecraft.murdermystery.database.PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(player.getUniqueId());
        String knifeId = stats != null ? stats.getSelectedKnife() : "IRON_SWORD";
        
        com.minecraft.murdermystery.game.KnifeManager.KnifeType knife = plugin.getKnifeManager().getKnifeType(knifeId);
        Material material = Material.IRON_SWORD;
        String displayName = "&c&l凶器";
        List<String> lore = Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7使用此武器击杀所有人！"),
                ChatColor.translateAlternateColorCodes('&', "&7右键投掷"),
                "",
                ChatColor.translateAlternateColorCodes('&', "&e冷却: 5秒")
        );
        
        if (knife != null) {
            material = knife.getMaterial();
            displayName = knife.getDisplayName();
            // 可以在这里添加刀具特定的Lore
            List<String> customLore = new java.util.ArrayList<>();
            customLore.add(ChatColor.translateAlternateColorCodes('&', "&7使用此武器击杀所有人！"));
            customLore.add(ChatColor.translateAlternateColorCodes('&', "&7右键投掷"));
            customLore.add("");
            customLore.add(ChatColor.translateAlternateColorCodes('&', "&e冷却: 5秒"));
            if (knife.getLore() != null && !knife.getLore().isEmpty()) {
                customLore.add("");
                for (String line : knife.getLore()) {
                    customLore.add(ChatColor.translateAlternateColorCodes('&', line));
                }
            }
            lore = customLore;
        }

        ItemStack sword = createItem(
            material,
            ChatColor.translateAlternateColorCodes('&', displayName),
            lore
        );
        
        ItemMeta meta = sword.getItemMeta();
        if (meta != null) {
            meta.addEnchant(Enchantment.DAMAGE_ALL, 10, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
            meta.setUnbreakable(true);
            sword.setItemMeta(meta);
        }
        
        return sword;
    }

    private void giveDetectiveItems(Player player) {
        ItemStack bow = createDetectiveBow();
        ItemStack arrow = new ItemStack(Material.ARROW, 1);
        
        player.getInventory().setItem(0, bow);
        player.getInventory().setItem(7, arrow); // move arrow to slot 7 (8th hotbar slot) to avoid gold conflict
    }
    
    public ItemStack createDetectiveBow() {
        ItemStack bow = createItem(
            Material.BOW,
            ChatColor.translateAlternateColorCodes('&', "&b&l侦探之弓"),
            Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7击杀凶手保护平民！"),
                ChatColor.translateAlternateColorCodes('&', "&7箭矢: 无限")
            )
        );
        
        ItemMeta meta = bow.getItemMeta();
        if (meta != null) {
            meta.addEnchant(Enchantment.ARROW_INFINITE, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
            meta.setUnbreakable(true);
            bow.setItemMeta(meta);
        }
        
        return bow;
    }

    private void giveInnocentItems(Player player) {
    }

    private void giveSpectatorItems(Player player) {
        // Save murderer's knife if present in slot 0
        ItemStack slot0Item = player.getInventory().getItem(0);
        boolean hasMurdererKnife = slot0Item != null && isMurdererSword(slot0Item);
        
        ItemStack compass = createItem(
            Material.COMPASS,
            ChatColor.translateAlternateColorCodes('&', "&a&l玩家传送 &7(右键)"),
            Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7传送到任意存活玩家")
            )
        );
        
        ItemStack settings = createItem(
            Material.COMPARATOR,
            ChatColor.translateAlternateColorCodes('&', "&a&l旁观者设置 &7(右键)"),
            Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7调整飞行速度、夜视等")
            )
        );
        
        ItemStack playAgain = createItem(
            Material.SLIME_BALL,
            ChatColor.translateAlternateColorCodes('&', "&a&l再来一局 &7(右键)"),
            Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7立即匹配新游戏")
            )
        );
        
        ItemStack returnLobby = createItem(
            Material.RED_BED,
            ChatColor.translateAlternateColorCodes('&', "&c&l返回大厅 &7(右键)"),
            Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7离开游戏")
            )
        );
        
        // Don't overwrite murderer's knife in slot 0
        if (!hasMurdererKnife) {
            player.getInventory().setItem(0, compass);
        }
        player.getInventory().setItem(4, settings);
        player.getInventory().setItem(7, playAgain);
        player.getInventory().setItem(8, returnLobby);
    }

    public void giveInnocentBow(Player player, int arrows) {
        ItemStack bow = createItem(
            Material.BOW,
            ChatColor.translateAlternateColorCodes('&', "&a&l正义之弓"),
            Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7你用金锭换取的弓箭！"),
                ChatColor.translateAlternateColorCodes('&', "&7箭矢: " + arrows)
            )
        );
        
        ItemMeta meta = bow.getItemMeta();
        if (meta != null) {
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
            meta.setUnbreakable(true);
            bow.setItemMeta(meta);
        }
        
        ItemStack arrowStack = new ItemStack(Material.ARROW, arrows);
        
        player.getInventory().addItem(bow);
        player.getInventory().addItem(arrowStack);
    }

    public ItemStack createGoldIngot() {
        return createItem(
            Material.GOLD_INGOT,
            ChatColor.translateAlternateColorCodes('&', "&6金锭"),
            Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7收集 &e10 &7个金锭"),
                ChatColor.translateAlternateColorCodes('&', "&7可以兑换弓箭！")
            )
        );
    }

    public ItemStack createItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isMurdererSword(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        
        // 我们不能再仅仅判断是否是铁剑，因为玩家可以装备不同的刀具
        // 我们可以通过检查物品的Lore中是否包含凶器的特殊说明来判断
        ItemMeta meta = item.getItemMeta();
        if (meta.hasLore()) {
            for (String line : meta.getLore()) {
                if (ChatColor.stripColor(line).contains("使用此武器击杀所有人！")) {
                    return true;
                }
            }
        }
        
        // 向后兼容：如果有"凶器"的名字也可以
        String name = ChatColor.stripColor(meta.getDisplayName());
        return name.contains("凶器") || name.contains("杀手");
    }

    public boolean isDetectiveBow(ItemStack item) {
        if (item == null || item.getType() != Material.BOW) return false;
        if (!item.hasItemMeta()) return false;
        String name = ChatColor.stripColor(item.getItemMeta().getDisplayName());
        return name.contains("侦探之弓");
    }

    public boolean isInnocentBow(ItemStack item) {
        if (item == null || item.getType() != Material.BOW) return false;
        if (!item.hasItemMeta()) return false;
        String name = ChatColor.stripColor(item.getItemMeta().getDisplayName());
        return name.contains("正义之弓");
    }
    
    public boolean isQuickStartItem(ItemStack item) {
        if (item == null || item.getType() != Material.LIME_DYE) return false;
        if (!item.hasItemMeta()) return false;
        String name = ChatColor.stripColor(item.getItemMeta().getDisplayName());
        return name.contains("快速开始");
    }
    
    public ItemStack createBowTrackerCompass() {
        ItemStack compass = createItem(
            Material.COMPASS,
            ChatColor.translateAlternateColorCodes('&', "&e&l侦探弓追踪器"),
            Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7指向侦探之弓的位置"),
                ChatColor.translateAlternateColorCodes('&', "&7距离: &a计算中...")
            )
        );
        return compass;
    }
    
    public ItemStack createPlayerTrackerCompass() {
        ItemStack compass = createItem(
            Material.COMPASS,
            ChatColor.translateAlternateColorCodes('&', "&c&l好人追踪器"),
            Arrays.asList(
                ChatColor.translateAlternateColorCodes('&', "&7指向最后一名好人"),
                ChatColor.translateAlternateColorCodes('&', "&7距离: &a计算中...")
            )
        );
        return compass;
    }
    
    public boolean isBowTrackerCompass(ItemStack item) {
        if (item == null || item.getType() != Material.COMPASS) return false;
        if (!item.hasItemMeta()) return false;
        String name = ChatColor.stripColor(item.getItemMeta().getDisplayName());
        return name.contains("侦探弓追踪器");
    }
    
    public boolean isPlayerTrackerCompass(ItemStack item) {
        if (item == null || item.getType() != Material.COMPASS) return false;
        if (!item.hasItemMeta()) return false;
        String name = ChatColor.stripColor(item.getItemMeta().getDisplayName());
        return name.contains("好人追踪器");
    }
}
