package com.minecraft.murdermystery.setup;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.ArenaLocation;
import com.minecraft.murdermystery.gui.BaseGUI;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class ArenaSetupGUI extends BaseGUI {
    private final MurderMysteryPlugin plugin;
    private final Arena arena;
    private final SetupToolManager toolManager;

    public ArenaSetupGUI(Player player, MurderMysteryPlugin plugin, Arena arena) {
        super(player, ChatColor.translateAlternateColorCodes('&', "&6竞技场设置 - " + arena.getMapName()), 5);
        this.plugin = plugin;
        this.arena = arena;
        this.toolManager = plugin.getSetupToolManager();
    }

    @Override
    public void setContents() {
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        ItemStack lobbySpawnTool = createItem(
            Material.GOLD_BLOCK,
            ChatColor.translateAlternateColorCodes('&', "&e&l大厅出生点工具"),
            ChatColor.translateAlternateColorCodes('&', "&7左键点击地面 &a添加大厅出生点"),
            ChatColor.translateAlternateColorCodes('&', "&7右键空气 &c清空所有大厅出生点"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e当前数量: &f" + (arena.getLobbySpawn() != null ? "1" : "0"))
        );

        ItemStack gameSpawnTool = createItem(
            Material.DIAMOND_BLOCK,
            ChatColor.translateAlternateColorCodes('&', "&b&l游戏出生点工具"),
            ChatColor.translateAlternateColorCodes('&', "&7左键点击地面 &a添加游戏出生点"),
            ChatColor.translateAlternateColorCodes('&', "&7右键空气 &c清空所有游戏出生点"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e当前数量: &f" + arena.getSpawnPoints().size())
        );

        ItemStack goldSpawnTool = createItem(
            Material.EMERALD_BLOCK,
            ChatColor.translateAlternateColorCodes('&', "&a&l金锭生成点工具"),
            ChatColor.translateAlternateColorCodes('&', "&7左键点击地面 &a添加金锭生成点"),
            ChatColor.translateAlternateColorCodes('&', "&7右键空气 &c清空所有金锭生成点"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e当前数量: &f" + arena.getGoldSpawnPoints().size())
        );

        ItemStack viewPoints = createItem(
            Material.COMPASS,
            ChatColor.translateAlternateColorCodes('&', "&6&l查看所有设置点"),
            ChatColor.translateAlternateColorCodes('&', "&7点击查看和管理已设置的点")
        );

        ItemStack arenaSettings = createItem(
            Material.WRITABLE_BOOK,
            ChatColor.translateAlternateColorCodes('&', "&e&l竞技场设置"),
            ChatColor.translateAlternateColorCodes('&', "&7配置游戏参数"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e最小玩家: &f" + arena.getMinPlayers()),
            ChatColor.translateAlternateColorCodes('&', "&e最大玩家: &f" + arena.getMaxPlayers()),
            ChatColor.translateAlternateColorCodes('&', "&e游戏时间: &f" + arena.getGameTime() + "秒"),
            ChatColor.translateAlternateColorCodes('&', "&e游戏模式: &f" + arena.getGameMode())
        );

        ItemStack saveArena = createItem(
            Material.LIME_WOOL,
            ChatColor.translateAlternateColorCodes('&', "&a&l保存竞技场"),
            ChatColor.translateAlternateColorCodes('&', "&7保存所有更改到配置文件")
        );

        ItemStack deleteArena = createItem(
            Material.RED_WOOL,
            ChatColor.translateAlternateColorCodes('&', "&c&l删除竞技场"),
            ChatColor.translateAlternateColorCodes('&', "&7删除此竞技场（需要确认）")
        );

        inventory.setItem(10, lobbySpawnTool);
        inventory.setItem(12, gameSpawnTool);
        inventory.setItem(14, goldSpawnTool);
        inventory.setItem(16, viewPoints);
        inventory.setItem(30, arenaSettings);
        inventory.setItem(32, saveArena);
        inventory.setItem(34, deleteArena);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        
        int slot = event.getSlot();
        Player player = (Player) event.getWhoClicked();

        if (slot == 10) {
            toolManager.giveTool(player, SetupToolManager.ToolType.LOBBY_SPAWN, arena);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a你获得了大厅出生点工具！左键点击地面设置，右键空气清空。"));
            player.closeInventory();
        } else if (slot == 12) {
            toolManager.giveTool(player, SetupToolManager.ToolType.GAME_SPAWN, arena);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a你获得了游戏出生点工具！左键点击地面添加，右键空气清空。"));
            player.closeInventory();
        } else if (slot == 14) {
            toolManager.giveTool(player, SetupToolManager.ToolType.GOLD_SPAWN, arena);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a你获得了金锭生成点工具！左键点击地面添加，右键空气清空。"));
            player.closeInventory();
        } else if (slot == 16) {
            plugin.getGuiManager().openGUI(player, new ArenaPointListGUI(player, plugin, arena, this));
        } else if (slot == 30) {
            plugin.getGuiManager().openGUI(player, new ArenaSettingsGUI(player, plugin, arena, this));
        } else if (slot == 32) {
            arena.saveToConfig(plugin.getConfigManager().getArenasConfig());
            plugin.getConfigManager().saveArenasConfig();
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a竞技场 " + arena.getMapName() + " 已保存！"));
            player.closeInventory();
        } else if (slot == 34) {
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&c使用命令 /mm delete " + arena.getArenaId() + " 来删除竞技场"));
            player.closeInventory();
        }
    }
}
