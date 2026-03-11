package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

public class ArenaMainGUI extends BaseGUI {
    private final MurderMysteryPlugin plugin;

    public ArenaMainGUI(Player player, MurderMysteryPlugin plugin) {
        super(player, ChatColor.translateAlternateColorCodes('&', "&8密室杀手"), 5);
        this.plugin = plugin;
    }

    @Override
    public void setContents() {
        inventory.clear();
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        /*
         * 5行布局 (45格), 居中4格:
         * 行1(9-17):  [ ][ ][ ][C][ ][D][ ][ ][ ]   C=12 经典  D=14 双倍
         * 行2(18-26): [ ][ ][ ][ ][ ][ ][ ][ ][ ]   空行
         * 行3(27-35): [ ][ ][ ][MC][ ][MD][ ][ ][ ]  MC=30 地图(经典) MD=32 地图(双倍)
         * 行4(36-44): [border][B][B][B][X][B][B][B][border]  X=40 退出
         */

        ItemStack classicJoin = createItem(
            Material.CLOCK,
            ChatColor.translateAlternateColorCodes('&', "&f经典模式"),
            ChatColor.translateAlternateColorCodes('&', "&7经典密室杀手"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&71名&c凶手 &7· &71名&b侦探 &7· &714名&a平民"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e▶ 点击快速加入")
        );

        ItemStack doubleJoin = createItem(
            Material.CLOCK,
            ChatColor.translateAlternateColorCodes('&', "&d双倍麻烦"),
            ChatColor.translateAlternateColorCodes('&', "&7双倍刺激的密室杀手"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&72名&c凶手 &7· &71名&b侦探 &7· &713名&a平民"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e▶ 点击快速加入")
        );

        ItemStack mapSelectorClassic = createItem(
            Material.OAK_SIGN,
            ChatColor.translateAlternateColorCodes('&', "&f地图选择 &8- &7经典模式"),
            ChatColor.translateAlternateColorCodes('&', "&7浏览并挑选经典模式地图"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e▶ 点击浏览")
        );

        ItemStack mapSelectorDouble = createItem(
            Material.OAK_SIGN,
            ChatColor.translateAlternateColorCodes('&', "&d地图选择 &8- &7双倍麻烦"),
            ChatColor.translateAlternateColorCodes('&', "&7浏览并挑选双倍麻烦地图"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e▶ 点击浏览")
        );

        ItemStack exitButton = createItem(
            Material.BARRIER,
            ChatColor.translateAlternateColorCodes('&', "&c退出"),
            ChatColor.translateAlternateColorCodes('&', "&7关闭此菜单")
        );

        inventory.setItem(12, classicJoin);
        inventory.setItem(14, doubleJoin);
        inventory.setItem(30, mapSelectorClassic);
        inventory.setItem(32, mapSelectorDouble);
        inventory.setItem(40, exitButton);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        
        int slot = event.getSlot();
        Player player = (Player) event.getWhoClicked();

        if (slot == 12) {
            plugin.getArenaManager().joinBestArena(player, "CLASSIC");
            player.closeInventory();
        } else if (slot == 14) {
            plugin.getArenaManager().joinBestArena(player, "MULTI");
            player.closeInventory();
        } else if (slot == 30) {
            plugin.getGuiManager().openGUI(player, new MapSelectorGUI(player, plugin, "CLASSIC"));
        } else if (slot == 32) {
            plugin.getGuiManager().openGUI(player, new MapSelectorGUI(player, plugin, "MULTI"));
        } else if (slot == 40) {
            player.closeInventory();
        }
    }
}
