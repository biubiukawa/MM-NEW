package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.ArenaState;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class MapSelectorGUI extends BaseGUI {
    private final MurderMysteryPlugin plugin;
    private final String gameMode;
    private int page = 0;
    private static final int ITEMS_PER_PAGE = 21;
    private List<String> mapNamesCache;
    private List<Arena> localArenasCache;

    public MapSelectorGUI(Player player, MurderMysteryPlugin plugin, String gameMode) {
        super(player, ChatColor.translateAlternateColorCodes('&', "&8地图选择 &7- " + getModeDisplayName(gameMode)), 6);
        this.plugin = plugin;
        this.gameMode = gameMode;
    }

    private static String getModeDisplayName(String gameMode) {
        switch (gameMode.toUpperCase()) {
            case "MULTI":      return "&d双倍麻烦";
            default:           return "&f经典模式";
        }
    }

    @Override
    public void setContents() {
        inventory.clear();
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        int[] slots = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
        };

        if (plugin.isLobbyServer()) {
            setLobbyContents(slots);
        } else {
            setLocalContents(slots);
        }

        if (page > 0) {
            inventory.setItem(45, createItem(Material.ARROW,
                    ChatColor.translateAlternateColorCodes('&', "&a上一页"),
                    ChatColor.translateAlternateColorCodes('&', "&7第 " + page + " 页")));
        }

        inventory.setItem(48, createItem(Material.SLIME_BALL,
                ChatColor.translateAlternateColorCodes('&', "&a随机匹配"),
                ChatColor.translateAlternateColorCodes('&', "&7快速加入一个游戏")));

        inventory.setItem(49, createItem(Material.ARROW,
                ChatColor.translateAlternateColorCodes('&', "&a返回"),
                ChatColor.translateAlternateColorCodes('&', "&7返回模式选择")));
    }

    private void setLobbyContents(int[] slots) {
        java.util.Map<String, int[]> grouped = new java.util.LinkedHashMap<>();

        for (java.util.Map<String, Object> data : plugin.getArenaManager().getRemoteArenas().values()) {
            String mode   = (String) data.get("gameMode");
            String state  = (String) data.get("state");
            Object activeO = data.get("active");

            if (mode == null || !mode.equalsIgnoreCase(gameMode)) continue;
            if (activeO instanceof Boolean && !(Boolean) activeO) continue;

            String dn = (String) data.get("displayName");
            if (dn == null) dn = (String) data.get("mapName");
            if (dn == null) continue;

            int[] counts = grouped.computeIfAbsent(dn, k -> new int[]{0, 0, 0});
            counts[2]++;
            if ("WAITING".equals(state) || "STARTING".equals(state)) {
                Number pc = (Number) data.get("playerCount");
                Number mp = (Number) data.get("maxPlayers");
                int cnt = pc != null ? pc.intValue() : 0;
                int max = mp != null ? mp.intValue() : 16;
                if (cnt < max) {
                    counts[0]++;
                    counts[1] += cnt;
                }
            }
        }

        List<String> mapNames = new ArrayList<>(grouped.keySet());
        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, mapNames.size());

        for (int i = start; i < end; i++) {
            String dn = mapNames.get(i);
            int[] c = grouped.get(dn);
            int available = c[0], totalPlayers = c[1];
            boolean hasSlots = available > 0;

            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.translateAlternateColorCodes('&',
                    (hasSlots ? "&a" : "&c") + (hasSlots ? "可加入" : "暂无空位")));
            lore.add("");
            
            // Display game mode
            String modeDisplay = getModeDisplayName(gameMode);
            lore.add(ChatColor.translateAlternateColorCodes('&', "&7模式: " + modeDisplay));
            
            lore.add(ChatColor.translateAlternateColorCodes('&',
                    "&7空闲竞技场: &a" + available + " &8/ &7" + c[2]));
            lore.add(ChatColor.translateAlternateColorCodes('&',
                    "&7当前在线: &e" + totalPlayers + " &7名玩家"));
            lore.add("");
            if (hasSlots) {
                lore.add(ChatColor.translateAlternateColorCodes('&', "&e▶ 点击快速加入"));
            } else {
                lore.add(ChatColor.translateAlternateColorCodes('&', "&8所有竞技场已满或游戏中"));
            }

            inventory.setItem(slots[i - start], createItem(
                    hasSlots ? Material.LIME_CONCRETE : Material.RED_CONCRETE,
                    ChatColor.translateAlternateColorCodes('&', "&f" + dn),
                    lore));
        }

        if (end < mapNames.size()) {
            inventory.setItem(53, createItem(Material.ARROW,
                    ChatColor.translateAlternateColorCodes('&', "&a下一页"),
                    ChatColor.translateAlternateColorCodes('&', "&7第 " + (page + 2) + " 页")));
        }

        mapNamesCache = mapNames;
    }

    private void setLocalContents(int[] slots) {
        List<Arena> available = new ArrayList<>();
        for (Arena arena : plugin.getArenaManager().getArenas()) {
            if (arena.getGameMode().equalsIgnoreCase(gameMode) && arena.canJoin()) {
                available.add(arena);
            }
        }

        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, available.size());

        for (int i = start; i < end; i++) {
            Arena arena = available.get(i);
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.translateAlternateColorCodes('&', getStateDisplay(arena.getState())));
            lore.add("");
            lore.add(ChatColor.translateAlternateColorCodes('&',
                    "&7玩家: &a" + arena.getPlayerCount() + "&7/&e" + arena.getMaxPlayers()));
            lore.add(ChatColor.translateAlternateColorCodes('&', "&7地图: &e" + arena.getDisplayName()));
            lore.add("");
            lore.add(ChatColor.translateAlternateColorCodes('&', "&e▶ 点击加入"));

            inventory.setItem(slots[i - start], createItem(
                    getMaterialForState(arena.getState()),
                    arena.getPlayerCount(),
                    ChatColor.translateAlternateColorCodes('&', "&f" + arena.getDisplayName()),
                    lore));
        }

        if (end < available.size()) {
            inventory.setItem(53, createItem(Material.ARROW,
                    ChatColor.translateAlternateColorCodes('&', "&a下一页"),
                    ChatColor.translateAlternateColorCodes('&', "&7第 " + (page + 2) + " 页")));
        }

        localArenasCache = available;
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        int slot = event.getSlot();
        Player player = (Player) event.getWhoClicked();

        if (slot == 49) {
            plugin.getGuiManager().openGUI(player, new ArenaMainGUI(player, plugin));
            return;
        }
        if (slot == 48) {
            plugin.getArenaManager().joinBestArena(player, gameMode);
            player.closeInventory();
            return;
        }
        if (slot == 45 && page > 0) { page--; setContents(); return; }
        if (slot == 53)              { page++; setContents(); return; }

        int[] slots = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
        };

        for (int i = 0; i < slots.length; i++) {
            if (slot != slots[i]) continue;
            int idx = page * ITEMS_PER_PAGE + i;

            if (plugin.isLobbyServer()) {
                if (mapNamesCache != null && idx < mapNamesCache.size()) {
                    plugin.getArenaManager().joinBestArenaForMap(player, gameMode, mapNamesCache.get(idx));
                    player.closeInventory();
                }
            } else {
                if (localArenasCache != null && idx < localArenasCache.size()) {
                    Arena arena = localArenasCache.get(idx);
                    if (arena.canJoin()) {
                        plugin.getArenaManager().joinArena(player, arena.getId());
                        player.closeInventory();
                    }
                }
            }
            return;
        }
    }

    private Material getMaterialForState(ArenaState state) {
        switch (state) {
            case WAITING:
                return Material.LIME_CONCRETE;
            case STARTING:
                return Material.YELLOW_CONCRETE;
            case IN_GAME:
                return Material.RED_CONCRETE;
            case ENDING:
                return Material.ORANGE_CONCRETE;
            default:
                return Material.GRAY_CONCRETE;
        }
    }

    private String getStateDisplay(ArenaState state) {
        switch (state) {
            case WAITING:
                return "&a等待中";
            case STARTING:
                return "&e准备开始";
            case IN_GAME:
                return "&c游戏进行中";
            case ENDING:
                return "&6结算中";
            default:
                return "&7维护中";
        }
    }
}
