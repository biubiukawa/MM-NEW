package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class ArenaListGUI extends BaseGUI {

    private final MurderMysteryPlugin plugin;
    private int page = 0;
    private static final int ITEMS_PER_PAGE = 28;

    private static final int[] INNER_SLOTS = {
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34,
        37, 38, 39, 40, 41, 42, 43
    };

    public ArenaListGUI(Player player, MurderMysteryPlugin plugin) {
        super(player, ChatColor.translateAlternateColorCodes('&', "&8竞技场管理"), 6);
        this.plugin = plugin;
    }

    @Override
    public void setContents() {
        inventory.clear();
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        Collection<Arena> allArenas = plugin.getArenaManager().getArenas();
        List<Arena> arenaList = new ArrayList<>(allArenas);

        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, arenaList.size());

        for (int i = start; i < end; i++) {
            Arena arena = arenaList.get(i);
            int slot = INNER_SLOTS[i - start];

            boolean hasLobby    = arena.getLobbySpawn() != null;
            boolean hasSpectator = arena.getSpectatorSpawn() != null;
            int gameSpawns      = arena.getSpawnPoints().size();
            int goldSpawns      = arena.getGoldSpawnPoints().size();

            String statusColor = (hasLobby && gameSpawns >= arena.getMinPlayers()) ? "&a" : "&c";

            ItemStack item = createItem(
                Material.BOOK,
                ChatColor.translateAlternateColorCodes('&', "&f" + arena.getDisplayName()),
                ChatColor.translateAlternateColorCodes('&', "&8ID: &7" + arena.getId()),
                ChatColor.translateAlternateColorCodes('&', "&8UUID: &7" + (arena.getArenaUUID() != null
                        ? arena.getArenaUUID().toString().substring(0, 8) + "..." : "无")),
                ChatColor.translateAlternateColorCodes('&', "&8模式: &7" + arena.getGameMode()),
                "",
                ChatColor.translateAlternateColorCodes('&', (hasLobby ? "&a✔" : "&c✗") + " &7等待出生点"),
                ChatColor.translateAlternateColorCodes('&', (hasSpectator ? "&a✔" : "&c✗") + " &7旁观者出生点"),
                ChatColor.translateAlternateColorCodes('&', statusColor + gameSpawns + " &7个游戏出生点"),
                ChatColor.translateAlternateColorCodes('&', "&6" + goldSpawns + " &7个金锭生成点"),
                "",
                ChatColor.translateAlternateColorCodes('&', "&e▶ 点击进行设置")
            );
            inventory.setItem(slot, item);
        }

        if (page > 0) {
            inventory.setItem(45, createItem(Material.ARROW,
                    ChatColor.translateAlternateColorCodes('&', "&a上一页"),
                    ChatColor.translateAlternateColorCodes('&', "&7第 " + page + " 页")));
        }

        if (end < arenaList.size()) {
            inventory.setItem(53, createItem(Material.ARROW,
                    ChatColor.translateAlternateColorCodes('&', "&a下一页"),
                    ChatColor.translateAlternateColorCodes('&', "&7第 " + (page + 2) + " 页")));
        }

        inventory.setItem(49, createItem(Material.LIME_CONCRETE,
                ChatColor.translateAlternateColorCodes('&', "&a+ 创建新竞技场"),
                ChatColor.translateAlternateColorCodes('&', "&7点击创建一个新的竞技场")));

        inventory.setItem(47, createItem(Material.BARRIER,
                ChatColor.translateAlternateColorCodes('&', "&c关闭"),
                ChatColor.translateAlternateColorCodes('&', "&7关闭此菜单")));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        int slot = event.getSlot();
        Player player = (Player) event.getWhoClicked();

        if (slot == 47) {
            player.closeInventory();
            return;
        }

        if (slot == 49) {
            player.closeInventory();
            plugin.getSetupToolManager().startArenaCreation(player);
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
                List<Arena> arenaList = new ArrayList<>(plugin.getArenaManager().getArenas());
                int idx = page * ITEMS_PER_PAGE + i;
                if (idx < arenaList.size()) {
                    Arena arena = arenaList.get(idx);
                    plugin.getGuiManager().openGUI(player, new SetupMainGUI(player, plugin, arena));
                }
                return;
            }
        }
    }
}
