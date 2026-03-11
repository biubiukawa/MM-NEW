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

public class ArenaPointListGUI extends BaseGUI {
    private final MurderMysteryPlugin plugin;
    private final Arena arena;
    private final ArenaSetupGUI parentGUI;
    private int page = 0;
    private static final int ITEMS_PER_PAGE = 21;

    public ArenaPointListGUI(Player player, MurderMysteryPlugin plugin, Arena arena, ArenaSetupGUI parentGUI) {
        super(player, ChatColor.translateAlternateColorCodes('&', "&6设置点列表 - " + arena.getMapName()), 6);
        this.plugin = plugin;
        this.arena = arena;
        this.parentGUI = parentGUI;
    }

    @Override
    public void setContents() {
        inventory.clear();
        
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        List<PointEntry> allPoints = new ArrayList<>();
        
        if (arena.getLobbySpawn() != null) {
            allPoints.add(new PointEntry("大厅出生点", arena.getLobbySpawn(), PointType.LOBBY_SPAWN, 0));
        }
        
        for (int i = 0; i < arena.getSpawnPoints().size(); i++) {
            allPoints.add(new PointEntry("游戏出生点 #" + (i + 1), 
                arena.getSpawnPoints().get(i), PointType.GAME_SPAWN, i));
        }
        
        for (int i = 0; i < arena.getGoldSpawnPoints().size(); i++) {
            allPoints.add(new PointEntry("金锭生成点 #" + (i + 1), 
                arena.getGoldSpawnPoints().get(i), PointType.GOLD_SPAWN, i));
        }

        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, allPoints.size());

        int[] slots = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
        };

        for (int i = start; i < end; i++) {
            PointEntry entry = allPoints.get(i);
            int slot = slots[i - start];
            
            ArenaLocation loc = entry.getLocation();
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.translateAlternateColorCodes('&', "&7世界: &f" + loc.getWorldName()));
            lore.add(ChatColor.translateAlternateColorCodes('&', "&7X: &f" + String.format("%.1f", loc.getX())));
            lore.add(ChatColor.translateAlternateColorCodes('&', "&7Y: &f" + String.format("%.1f", loc.getY())));
            lore.add(ChatColor.translateAlternateColorCodes('&', "&7Z: &f" + String.format("%.1f", loc.getZ())));
            lore.add("");
            lore.add(ChatColor.translateAlternateColorCodes('&', "&e左键 &7传送到此点"));
            lore.add(ChatColor.translateAlternateColorCodes('&', "&c右键 &7删除此点"));
            
            Material material = entry.getType() == PointType.LOBBY_SPAWN ? Material.GOLD_BLOCK :
                               entry.getType() == PointType.GAME_SPAWN ? Material.DIAMOND_BLOCK :
                               Material.EMERALD_BLOCK;
            
            ItemStack item = createItem(material, 
                ChatColor.translateAlternateColorCodes('&', "&e" + entry.getName()), lore);
            
            inventory.setItem(slot, item);
        }

        if (page > 0) {
            ItemStack prevPage = createItem(Material.ARROW, 
                ChatColor.translateAlternateColorCodes('&', "&a上一页"));
            inventory.setItem(45, prevPage);
        }

        if (end < allPoints.size()) {
            ItemStack nextPage = createItem(Material.ARROW, 
                ChatColor.translateAlternateColorCodes('&', "&a下一页"));
            inventory.setItem(53, nextPage);
        }

        ItemStack backButton = createItem(Material.BARRIER, 
            ChatColor.translateAlternateColorCodes('&', "&c返回设置菜单"));
        inventory.setItem(49, backButton);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        
        Player player = (Player) event.getWhoClicked();
        int slot = event.getSlot();

        if (slot == 49) {
            plugin.getGuiManager().openGUI(player, parentGUI);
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

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;

        List<PointEntry> allPoints = new ArrayList<>();
        if (arena.getLobbySpawn() != null) {
            allPoints.add(new PointEntry("大厅出生点", arena.getLobbySpawn(), PointType.LOBBY_SPAWN, 0));
        }
        for (int i = 0; i < arena.getSpawnPoints().size(); i++) {
            allPoints.add(new PointEntry("游戏出生点 #" + (i + 1), 
                arena.getSpawnPoints().get(i), PointType.GAME_SPAWN, i));
        }
        for (int i = 0; i < arena.getGoldSpawnPoints().size(); i++) {
            allPoints.add(new PointEntry("金锭生成点 #" + (i + 1), 
                arena.getGoldSpawnPoints().get(i), PointType.GOLD_SPAWN, i));
        }

        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot) {
                int index = page * ITEMS_PER_PAGE + i;
                if (index < allPoints.size()) {
                    PointEntry entry = allPoints.get(index);
                    
                    if (event.isLeftClick()) {
                        player.teleport(entry.getLocation().toLocation());
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                            "&a已传送到 " + entry.getName()));
                        player.closeInventory();
                    } else if (event.isRightClick()) {
                        switch (entry.getType()) {
                            case LOBBY_SPAWN:
                                arena.setLobbySpawn(null);
                                break;
                            case GAME_SPAWN:
                                arena.getSpawnPoints().remove(entry.getIndex());
                                break;
                            case GOLD_SPAWN:
                                arena.getGoldSpawnPoints().remove(entry.getIndex());
                                break;
                        }
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                            "&c已删除 " + entry.getName()));
                        setContents();
                    }
                }
                break;
            }
        }
    }

    private enum PointType {
        LOBBY_SPAWN, GAME_SPAWN, GOLD_SPAWN
    }

    private static class PointEntry {
        private final String name;
        private final ArenaLocation location;
        private final PointType type;
        private final int index;

        public PointEntry(String name, ArenaLocation location, PointType type, int index) {
            this.name = name;
            this.location = location;
            this.type = type;
            this.index = index;
        }

        public String getName() {
            return name;
        }

        public ArenaLocation getLocation() {
            return location;
        }

        public PointType getType() {
            return type;
        }

        public int getIndex() {
            return index;
        }
    }
}
