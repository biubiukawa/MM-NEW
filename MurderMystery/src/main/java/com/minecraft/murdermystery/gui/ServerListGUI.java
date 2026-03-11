package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class ServerListGUI extends BaseGUI {
    private final MurderMysteryPlugin plugin;
    private int page = 0;
    private static final int ITEMS_PER_PAGE = 21;

    public ServerListGUI(Player player, MurderMysteryPlugin plugin) {
        super(player, ChatColor.translateAlternateColorCodes('&', "&6服务器列表"), 6);
        this.plugin = plugin;
    }

    @Override
    public void setContents() {
        inventory.clear();
        
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        Map<String, List<Map<String, Object>>> serverArenas = new HashMap<>();
        
        // Add local arenas
        for (Arena arena : plugin.getArenaManager().getArenas()) {
            String serverName = arena.getServerName() != null ? arena.getServerName() : "本地服务器";
            serverArenas.computeIfAbsent(serverName, k -> new ArrayList<>()).add(arena.toRedisData());
        }
        
        // Add remote arenas
        for (Map<String, Object> data : plugin.getArenaManager().getRemoteArenas().values()) {
            String serverName = (String) data.get("serverName");
            if (serverName != null) {
                // Check if this arena is already in the list (e.g. if we are on the same server, though remoteArenas shouldn't contain local ones)
                List<Map<String, Object>> arenas = serverArenas.computeIfAbsent(serverName, k -> new ArrayList<>());
                String arenaId = (String) data.get("id");
                boolean exists = arenas.stream().anyMatch(a -> arenaId.equals(a.get("id")));
                if (!exists) {
                    arenas.add(data);
                }
            }
        }

        List<String> serverNames = new ArrayList<>(serverArenas.keySet());
        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, serverNames.size());

        int[] slots = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
        };

        for (int i = start; i < end; i++) {
            String serverName = serverNames.get(i);
            List<Map<String, Object>> arenas = serverArenas.get(serverName);
            int slot = slots[i - start];
            
            int totalPlayers = arenas.stream().mapToInt(a -> {
                Number count = (Number) a.get("playerCount");
                return count != null ? count.intValue() : 0;
            }).sum();
            
            int runningGames = (int) arenas.stream().filter(a -> {
                String state = (String) a.get("state");
                return state != null && (state.equals("IN_GAME") || state.equals("ENDING"));
            }).count();
            
            int availableGames = (int) arenas.stream().filter(a -> {
                String state = (String) a.get("state");
                return state != null && (state.equals("WAITING") || state.equals("STARTING"));
            }).count();
            
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.translateAlternateColorCodes('&', "&7服务器: &f" + serverName));
            lore.add("");
            lore.add(ChatColor.translateAlternateColorCodes('&', "&e竞技场总数: &f" + arenas.size()));
            lore.add(ChatColor.translateAlternateColorCodes('&', "&a可加入: &f" + availableGames));
            lore.add(ChatColor.translateAlternateColorCodes('&', "&c游戏中: &f" + runningGames));
            lore.add(ChatColor.translateAlternateColorCodes('&', "&b在线玩家: &f" + totalPlayers));
            lore.add("");
            lore.add(ChatColor.translateAlternateColorCodes('&', "&e点击查看详情"));
            
            Material material = serverName.equals(plugin.getCloudNetIntegration().getServerName()) 
                ? Material.LIME_WOOL : Material.LIGHT_BLUE_WOOL;
            
            ItemStack serverItem = createItem(
                material,
                ChatColor.translateAlternateColorCodes('&', "&a&l" + serverName),
                lore
            );
            
            inventory.setItem(slot, serverItem);
        }

        if (page > 0) {
            ItemStack prevPage = createItem(
                Material.ARROW,
                ChatColor.translateAlternateColorCodes('&', "&a上一页"),
                ChatColor.translateAlternateColorCodes('&', "&7第 " + page + " 页")
            );
            inventory.setItem(45, prevPage);
        }

        if (end < serverNames.size()) {
            ItemStack nextPage = createItem(
                Material.ARROW,
                ChatColor.translateAlternateColorCodes('&', "&a下一页"),
                ChatColor.translateAlternateColorCodes('&', "&7第 " + (page + 2) + " 页")
            );
            inventory.setItem(53, nextPage);
        }

        ItemStack refreshButton = createItem(
            Material.EMERALD,
            ChatColor.translateAlternateColorCodes('&', "&a刷新"),
            ChatColor.translateAlternateColorCodes('&', "&7刷新服务器列表")
        );
        inventory.setItem(49, refreshButton);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        
        int slot = event.getSlot();
        Player player = (Player) event.getWhoClicked();

        if (slot == 49) {
            setContents();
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

        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem != null && clickedItem.hasItemMeta() && clickedItem.getItemMeta().hasDisplayName()) {
            String displayName = ChatColor.stripColor(clickedItem.getItemMeta().getDisplayName());
            plugin.getGuiManager().openGUI(player, new ServerDetailGUI(player, plugin, displayName));
        }
    }
}
