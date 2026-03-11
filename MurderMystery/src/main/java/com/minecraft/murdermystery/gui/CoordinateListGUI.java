package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.ArenaLocation;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 坐标列表 GUI (6行 54格)
 * 内部槽位 28个/页，显示所有已标记坐标（PAPER）
 * 左键 → 传送到该坐标
 * 右键 → 删除该坐标（聊天框确认提示后再次右键删除）
 */
public class CoordinateListGUI extends BaseGUI {

    private final MurderMysteryPlugin plugin;
    private final Arena arena;
    private int page = 0;

    private static final int ITEMS_PER_PAGE = 28;
    private static final int[] INNER_SLOTS = {
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34,
        37, 38, 39, 40, 41, 42, 43
    };

    public enum CoordType {
        LOBBY_SPAWN,
        SPECTATOR_SPAWN,
        GAME_SPAWN,
        GOLD_SPAWN
    }

    public static class CoordEntry {
        final CoordType type;
        final ArenaLocation location;
        final int index;

        CoordEntry(CoordType type, ArenaLocation location, int index) {
            this.type = type;
            this.location = location;
            this.index = index;
        }
    }

    public CoordinateListGUI(Player player, MurderMysteryPlugin plugin, Arena arena) {
        super(player, ChatColor.translateAlternateColorCodes('&',
                "&8坐标列表 &7- &f" + arena.getDisplayName()), 6);
        this.plugin = plugin;
        this.arena = arena;
    }

    @Override
    public void setContents() {
        inventory.clear();
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        List<CoordEntry> entries = buildCoordList();
        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, entries.size());

        for (int i = start; i < end; i++) {
            CoordEntry entry = entries.get(i);
            int slot = INNER_SLOTS[i - start];
            inventory.setItem(slot, buildPaperItem(entry));
        }

        if (entries.isEmpty()) {
            inventory.setItem(22, createItem(Material.BARRIER,
                    ChatColor.translateAlternateColorCodes('&', "&c暂无已设置的坐标"),
                    ChatColor.translateAlternateColorCodes('&', "&7请先在设置菜单中使用工具标记坐标")));
        }

        if (page > 0) {
            inventory.setItem(45, createItem(Material.ARROW,
                    ChatColor.translateAlternateColorCodes('&', "&a上一页"),
                    ChatColor.translateAlternateColorCodes('&', "&7第 " + page + " 页")));
        }

        if (end < entries.size()) {
            inventory.setItem(53, createItem(Material.ARROW,
                    ChatColor.translateAlternateColorCodes('&', "&a下一页"),
                    ChatColor.translateAlternateColorCodes('&', "&7第 " + (page + 2) + " 页")));
        }

        inventory.setItem(49, createItem(Material.ARROW,
                ChatColor.translateAlternateColorCodes('&', "&7返回设置菜单")));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        int slot = event.getSlot();
        Player player = (Player) event.getWhoClicked();
        ClickType click = event.getClick();

        if (slot == 49) {
            plugin.getGuiManager().openGUI(player, new SetupMainGUI(player, plugin, arena));
            return;
        }

        if (slot == 45 && page > 0) {
            page--;
            setContents();
            return;
        }

        if (slot == 53) {
            page++;
            setContents();
            return;
        }

        for (int i = 0; i < INNER_SLOTS.length; i++) {
            if (slot == INNER_SLOTS[i]) {
                List<CoordEntry> entries = buildCoordList();
                int idx = page * ITEMS_PER_PAGE + i;
                if (idx >= entries.size()) return;

                CoordEntry entry = entries.get(idx);

                if (click == ClickType.RIGHT || click == ClickType.SHIFT_RIGHT) {
                    deleteCoord(entry);
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                            "&c✔ 已删除: " + getTypeName(entry.type)
                            + (entry.index >= 0 ? " #" + (entry.index + 1) : "")));
                    setContents();
                } else {
                    Location loc = entry.location.toLocation();
                    if (loc != null) {
                        player.closeInventory();
                        player.teleport(loc);
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                                "&a✔ 已传送到 " + getTypeName(entry.type)
                                + (entry.index >= 0 ? " #" + (entry.index + 1) : "")
                                + " &8(" + (int) loc.getX() + ", " + (int) loc.getY()
                                + ", " + (int) loc.getZ() + ")"));
                    } else {
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                                "&c无法传送：世界未加载"));
                    }
                }
                return;
            }
        }
    }

    private List<CoordEntry> buildCoordList() {
        List<CoordEntry> list = new ArrayList<>();
        if (arena.getLobbySpawn() != null) {
            list.add(new CoordEntry(CoordType.LOBBY_SPAWN, arena.getLobbySpawn(), -1));
        }
        if (arena.getSpectatorSpawn() != null) {
            list.add(new CoordEntry(CoordType.SPECTATOR_SPAWN, arena.getSpectatorSpawn(), -1));
        }
        List<ArenaLocation> spawns = arena.getSpawnPoints();
        for (int i = 0; i < spawns.size(); i++) {
            list.add(new CoordEntry(CoordType.GAME_SPAWN, spawns.get(i), i));
        }
        List<ArenaLocation> gold = arena.getGoldSpawnPoints();
        for (int i = 0; i < gold.size(); i++) {
            list.add(new CoordEntry(CoordType.GOLD_SPAWN, gold.get(i), i));
        }
        return list;
    }

    private ItemStack buildPaperItem(CoordEntry entry) {
        ArenaLocation loc = entry.location;
        String title = getTypeColor(entry.type) + getTypeName(entry.type)
                + (entry.index >= 0 ? " &7#" + (entry.index + 1) : "");

        return createItem(Material.PAPER,
                ChatColor.translateAlternateColorCodes('&', title),
                ChatColor.translateAlternateColorCodes('&', "&8世界: &7" + loc.getWorldName()),
                ChatColor.translateAlternateColorCodes('&', "&8X: &7" + String.format("%.1f", loc.getX())),
                ChatColor.translateAlternateColorCodes('&', "&8Y: &7" + String.format("%.1f", loc.getY())),
                ChatColor.translateAlternateColorCodes('&', "&8Z: &7" + String.format("%.1f", loc.getZ())),
                ChatColor.translateAlternateColorCodes('&', "&8Yaw: &7" + String.format("%.1f", loc.getYaw())),
                "",
                ChatColor.translateAlternateColorCodes('&', "&e左键 → 传送到此坐标"),
                ChatColor.translateAlternateColorCodes('&', "&c右键 → 删除此坐标"));
    }

    private void deleteCoord(CoordEntry entry) {
        switch (entry.type) {
            case LOBBY_SPAWN:
                arena.setLobbySpawn(null);
                break;
            case SPECTATOR_SPAWN:
                arena.setSpectatorSpawn(null);
                break;
            case GAME_SPAWN:
                if (entry.index >= 0 && entry.index < arena.getSpawnPoints().size()) {
                    arena.getSpawnPoints().remove(entry.index);
                }
                break;
            case GOLD_SPAWN:
                if (entry.index >= 0 && entry.index < arena.getGoldSpawnPoints().size()) {
                    arena.getGoldSpawnPoints().remove(entry.index);
                }
                break;
        }
    }

    private String getTypeName(CoordType type) {
        switch (type) {
            case LOBBY_SPAWN:    return "等待出生点";
            case SPECTATOR_SPAWN: return "旁观者出生点";
            case GAME_SPAWN:     return "游戏出生点";
            case GOLD_SPAWN:     return "金锭生成点";
            default:             return "未知";
        }
    }

    private String getTypeColor(CoordType type) {
        switch (type) {
            case LOBBY_SPAWN:    return "&e";
            case SPECTATOR_SPAWN: return "&d";
            case GAME_SPAWN:     return "&b";
            case GOLD_SPAWN:     return "&6";
            default:             return "&7";
        }
    }
}
