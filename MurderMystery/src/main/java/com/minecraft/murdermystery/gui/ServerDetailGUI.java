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
import java.util.Map;

public class ServerDetailGUI extends BaseGUI {
    private final MurderMysteryPlugin plugin;
    private final String serverName;
    private int page = 0;
    private static final int ITEMS_PER_PAGE = 21;

    public ServerDetailGUI(Player player, MurderMysteryPlugin plugin, String serverName) {
        super(player, ChatColor.translateAlternateColorCodes('&', "&6" + serverName + " - 竞技场列表"), 6);
        this.plugin = plugin;
        this.serverName = serverName;
    }

    @Override
    public void setContents() {
        inventory.clear();
        
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        List<Map<String, Object>> arenas = new ArrayList<>();
        for (Arena arena : plugin.getArenaManager().getArenas()) {
            String arenaServerName = arena.getServerName() != null ? arena.getServerName() : "本地服务器";
            if (arenaServerName.equals(serverName)) {
                arenas.add(arena.toRedisData());
            }
        }

        int start = page * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, arenas.size());

        int[] slots = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
        };

        for (int i = start; i < end; i++) {
            Map<String, Object> arena = arenas.get(i);
            int slot = slots[i - start];
            
            String id = (String) arena.get("id");
            String mapName = (String) arena.get("mapName");
            String gameMode = (String) arena.get("gameMode");
            String stateStr = (String) arena.get("state");
            ArenaState state = stateStr != null ? ArenaState.valueOf(stateStr) : ArenaState.WAITING;
            
            Number playerCountNum = (Number) arena.get("playerCount");
            Number maxPlayersNum = (Number) arena.get("maxPlayers");
            int playerCount = playerCountNum != null ? playerCountNum.intValue() : 0;
            int maxPlayers = maxPlayersNum != null ? maxPlayersNum.intValue() : 16;
            
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.translateAlternateColorCodes('&', "&7竞技场ID: &f" + id));
            lore.add(ChatColor.translateAlternateColorCodes('&', "&7状态: " + getStateColor(state) + state.getDisplayName()));
            lore.add("");
            lore.add(ChatColor.translateAlternateColorCodes('&', "&e玩家: &f" + playerCount + "/" + maxPlayers));
            lore.add(ChatColor.translateAlternateColorCodes('&', "&e地图: &f" + mapName));
            lore.add(ChatColor.translateAlternateColorCodes('&', "&e模式: &f" + gameMode));
            lore.add("");
            
            if (state.isJoinable()) {
                lore.add(ChatColor.translateAlternateColorCodes('&', "&a▶ 点击加入游戏"));
            } else if (state.isInGame()) {
                lore.add(ChatColor.translateAlternateColorCodes('&', "&e▶ 点击作为旁观者加入"));
            } else {
                lore.add(ChatColor.translateAlternateColorCodes('&', "&c无法加入"));
            }
            
            Material material = getMaterialForState(state);
            
            ItemStack arenaItem = createItem(
                material,
                ChatColor.translateAlternateColorCodes('&', "&e" + mapName),
                lore
            );
            
            inventory.setItem(slot, arenaItem);
        }

        if (page > 0) {
            ItemStack prevPage = createItem(
                Material.ARROW,
                ChatColor.translateAlternateColorCodes('&', "&a上一页")
            );
            inventory.setItem(45, prevPage);
        }

        if (end < arenas.size()) {
            ItemStack nextPage = createItem(
                Material.ARROW,
                ChatColor.translateAlternateColorCodes('&', "&a下一页")
            );
            inventory.setItem(53, nextPage);
        }

        ItemStack backButton = createItem(
            Material.ARROW,
            ChatColor.translateAlternateColorCodes('&', "&a返回服务器列表")
        );
        inventory.setItem(49, backButton);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        
        int slot = event.getSlot();
        Player player = (Player) event.getWhoClicked();

        if (slot == 49) {
            plugin.getGuiManager().openGUI(player, new ServerListGUI(player, plugin));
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

        List<Map<String, Object>> arenas = new ArrayList<>();
        
        // Local arenas
        for (Arena arena : plugin.getArenaManager().getArenas()) {
            String arenaServerName = arena.getServerName() != null ? arena.getServerName() : "本地服务器";
            if (arenaServerName.equals(serverName)) {
                arenas.add(arena.toRedisData());
            }
        }
        
        // Remote arenas
        for (Map<String, Object> data : plugin.getArenaManager().getRemoteArenas().values()) {
            String arenaServerName = (String) data.get("serverName");
            if (arenaServerName != null && arenaServerName.equals(serverName)) {
                String arenaId = (String) data.get("id");
                boolean exists = arenas.stream().anyMatch(a -> arenaId.equals(a.get("id")));
                if (!exists) {
                    arenas.add(data);
                }
            }
        }

        int[] slots = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
        };

        for (int i = 0; i < slots.length && i < arenas.size(); i++) {
            if (slots[i] == slot) {
                Map<String, Object> arena = arenas.get(i + page * ITEMS_PER_PAGE);
                String stateStr = (String) arena.get("state");
                ArenaState state = stateStr != null ? ArenaState.valueOf(stateStr) : ArenaState.WAITING;
                String id = (String) arena.get("id");
                
                if (state.isJoinable() || state.isInGame()) {
                    if (serverName.equals(plugin.getServerName()) || serverName.equals("本地服务器")) {
                        plugin.getArenaManager().joinArena(player, id);
                    } else {
                        // Forward join request to Redis
                        if (plugin.getRedisManager() != null && plugin.getRedisManager().isConnected()) {
                            Map<String, Object> actionData = new java.util.HashMap<>();
                            actionData.put("playerUUID", player.getUniqueId().toString());
                            actionData.put("playerName", player.getName());
                            actionData.put("targetArena", id);
                            plugin.getRedisManager().publishPlayerAction("JOIN_ARENA_REQUEST", actionData);
                        }
                        plugin.getArenaManager().sendToServer(player, serverName);
                    }
                    player.closeInventory();
                }
                break;
            }
        }
    }

    private Material getMaterialForState(ArenaState state) {
        switch (state) {
            case WAITING:
                return Material.LIME_WOOL;
            case STARTING:
                return Material.YELLOW_WOOL;
            case IN_GAME:
                return Material.RED_WOOL;
            case ENDING:
                return Material.ORANGE_WOOL;
            default:
                return Material.GRAY_WOOL;
        }
    }

    private String getStateColor(ArenaState state) {
        switch (state) {
            case WAITING:
                return "&a";
            case STARTING:
                return "&e";
            case IN_GAME:
                return "&c";
            case ENDING:
                return "&6";
            default:
                return "&7";
        }
    }
}
