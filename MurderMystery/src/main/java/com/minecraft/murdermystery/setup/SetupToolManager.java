package com.minecraft.murdermystery.setup;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.ArenaLocation;
import com.minecraft.murdermystery.gui.SetupMainGUI;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class SetupToolManager implements Listener {

    private final MurderMysteryPlugin plugin;
    private final Map<UUID, ToolSession> toolSessions = new HashMap<>();
    private final Map<UUID, SetupSession> inputSessions = new HashMap<>();

    public enum ToolType {
        LOBBY_SPAWN(Material.GOLD_BLOCK,   "&e&l等待出生点工具",   "&e等待区出生点"),
        SPECTATOR_SPAWN(Material.PURPLE_STAINED_GLASS, "&d&l旁观者出生点工具", "&d旁观者出生点"),
        GAME_SPAWN(Material.DIAMOND_BLOCK,  "&b&l游戏出生点工具",   "&b游戏出生点"),
        GOLD_SPAWN(Material.GOLD_INGOT,     "&6&l金锭生成点工具",   "&6金锭生成点");

        private final Material material;
        private final String displayName;
        private final String shortName;

        ToolType(Material material, String displayName, String shortName) {
            this.material = material;
            this.displayName = displayName;
            this.shortName = shortName;
        }

        public Material getMaterial() { return material; }
        public String getDisplayName() { return displayName; }
        public String getShortName() { return shortName; }
    }

    public SetupToolManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    public void giveTool(Player player, ToolType type, Arena arena) {
        removeToolFromInventory(player);

        ItemStack tool = new ItemStack(type.getMaterial());
        ItemMeta meta = tool.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', type.getDisplayName()));
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.translateAlternateColorCodes('&', "&8竞技场: &7" + arena.getDisplayName()));
            lore.add("");
            if (type == ToolType.SPECTATOR_SPAWN) {
                lore.add(ChatColor.translateAlternateColorCodes('&', "&f右键 &7→ 设置当前位置为出生点"));
            } else {
                lore.add(ChatColor.translateAlternateColorCodes('&', "&f左键破坏方块 &7→ 设置坐标"));
            }
            lore.add(ChatColor.translateAlternateColorCodes('&', "&f丢弃此物品  &7→ 退出工具模式"));
            meta.setLore(lore);
            tool.setItemMeta(meta);
        }

        player.getInventory().addItem(tool);
        toolSessions.put(player.getUniqueId(), new ToolSession(type, arena));

        if (type == ToolType.SPECTATOR_SPAWN) {
            player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                    "&8[设置] &7已给予 " + type.getShortName() + " &7工具，右键设置当前位置为出生点。"));
        } else {
            player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                    "&8[设置] &7已给予 " + type.getShortName() + " &7工具，左键破坏方块来标记坐标。"));
        }
    }

    public void startArenaCreation(Player player) {
        SetupSession session = new SetupSession();
        session.setInputState(SetupSession.InputState.AWAITING_ARENA_ID);
        inputSessions.put(player.getUniqueId(), session);
        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                "&8[设置] &e请在聊天框输入新竞技场ID &7(字母/数字/下划线，例如 arena_1)："));
    }

    public void startDisplayNameEdit(Player player, Arena arena) {
        SetupSession session = new SetupSession(arena);
        session.setInputState(SetupSession.InputState.AWAITING_DISPLAY_NAME);
        inputSessions.put(player.getUniqueId(), session);
        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                "&8[设置] &e请在聊天框输入竞技场显示名称 &7(支持中文)："));
    }

    public void startGameTimeEdit(Player player, Arena arena) {
        SetupSession session = new SetupSession(arena);
        session.setInputState(SetupSession.InputState.AWAITING_GAME_TIME);
        inputSessions.put(player.getUniqueId(), session);
        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                "&8[设置] &e请在聊天框输入游戏时间（秒）"));
        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                "&7最少: &f180秒 &7(3分钟) &8| &7最多: &f3600秒 &7(60分钟)"));
    }

    public boolean isInInputSession(Player player) {
        return inputSessions.containsKey(player.getUniqueId());
    }

    public boolean isInToolSession(Player player) {
        return toolSessions.containsKey(player.getUniqueId());
    }

    public Arena getToolSessionArena(Player player) {
        ToolSession session = toolSessions.get(player.getUniqueId());
        return session != null ? session.getArena() : null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        ToolSession session = toolSessions.get(player.getUniqueId());
        if (session == null) return;

        ItemStack held = player.getInventory().getItemInMainHand();
        if (!isSetupTool(held, session.getToolType())) return;

        event.setCancelled(true);

        Location blockLoc = event.getBlock().getLocation();
        double cx = blockLoc.getBlockX() + 0.5;
        double cy = blockLoc.getBlockY() + 1.0;
        double cz = blockLoc.getBlockZ() + 0.5;

        float yaw = (session.getToolType() == ToolType.GOLD_SPAWN) ? 0f : player.getLocation().getYaw();
        ArenaLocation arenaLoc = new ArenaLocation(blockLoc.getWorld().getName(), cx, cy, cz, yaw, 0f);
        Arena arena = session.getArena();

        switch (session.getToolType()) {
            case LOBBY_SPAWN:
                arena.setLobbySpawn(arenaLoc);
                player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                        "&e✔ 等待出生点 &7已设置 " + formatLoc(arenaLoc)));
                break;
            case GAME_SPAWN:
                arena.getSpawnPoints().add(arenaLoc);
                player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                        "&b✔ 游戏出生点 #" + arena.getSpawnPoints().size() + " &7已添加 " + formatLoc(arenaLoc)));
                break;
            case GOLD_SPAWN:
                arena.getGoldSpawnPoints().add(arenaLoc);
                player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                        "&6✔ 金锭生成点 #" + arena.getGoldSpawnPoints().size() + " &7已添加 " + formatLoc(arenaLoc)));
                break;
            default:
                break;
        }

        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 2f);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ToolSession session = toolSessions.get(player.getUniqueId());
        if (session == null) return;

        ItemStack held = player.getInventory().getItemInMainHand();
        if (!isSetupTool(held, session.getToolType())) return;

        if (session.getToolType() == ToolType.SPECTATOR_SPAWN && 
            (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK)) {
            event.setCancelled(true);

            Location playerLoc = player.getLocation();
            ArenaLocation arenaLoc = new ArenaLocation(
                playerLoc.getWorld().getName(),
                playerLoc.getX(),
                playerLoc.getY(),
                playerLoc.getZ(),
                playerLoc.getYaw(),
                playerLoc.getPitch()
            );

            Arena arena = session.getArena();
            arena.setSpectatorSpawn(arenaLoc);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                    "&d✔ 旁观者出生点 &7已设置 " + formatLoc(arenaLoc)));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 2f);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        SetupSession session = inputSessions.get(player.getUniqueId());
        if (session == null) return;

        event.setCancelled(true);
        String input = event.getMessage().trim();

        Bukkit.getScheduler().runTask(plugin, () -> {
            switch (session.getInputState()) {
                case AWAITING_ARENA_ID:
                    if (!input.matches("[a-zA-Z0-9_\\-]+")) {
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                                "&cID只能包含字母、数字、下划线和横线，请重新输入："));
                        return;
                    }
                    if (plugin.getArenaManager().getArena(input) != null) {
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                                "&cID \"" + input + "\" 已存在，请换一个ID："));
                        return;
                    }
                    session.setPendingArenaId(input);
                    session.setInputState(SetupSession.InputState.AWAITING_DISPLAY_NAME);
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                            "&8[设置] &7已记录ID: &f" + input));
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                            "&8[设置] &e请输入竞技场显示名称 &7(支持中文)："));
                    break;

                case AWAITING_DISPLAY_NAME:
                    if (input.isEmpty()) {
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                                "&c名称不能为空，请重新输入："));
                        return;
                    }
                    if (session.getPendingArenaId() != null) {
                        String id = session.getPendingArenaId();
                        Arena arena = plugin.getArenaManager().createArena(id, id, input);
                        inputSessions.remove(player.getUniqueId());
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                                "&a✔ 竞技场 \"&f" + input + "&a\" 已创建！(ID: " + id + ")"));
                        plugin.getGuiManager().openGUI(player, new SetupMainGUI(player, plugin, arena));
                    } else {
                        Arena arena = session.getArena();
                        if (arena != null) {
                            arena.setDisplayName(input);
                            inputSessions.remove(player.getUniqueId());
                            player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                                    "&a✔ 竞技场名称已更改为 \"&f" + input + "&a\""));
                            plugin.getGuiManager().openGUI(player, new SetupMainGUI(player, plugin, arena));
                        }
                    }
                    break;

                case AWAITING_GAME_TIME:
                    Arena arena = session.getArena();
                    if (arena == null) {
                        inputSessions.remove(player.getUniqueId());
                        return;
                    }
                    try {
                        int seconds = Integer.parseInt(input);
                        if (seconds < 180) {
                            player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                                    "&c游戏时间不能少于180秒（3分钟），请重新输入："));
                            return;
                        }
                        if (seconds > 3600) {
                            player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                                    "&c游戏时间不能超过3600秒（60分钟），请重新输入："));
                            return;
                        }
                        arena.setGameTime(seconds);
                        inputSessions.remove(player.getUniqueId());
                        int minutes = seconds / 60;
                        int remainingSeconds = seconds % 60;
                        String timeStr = minutes + "分" + (remainingSeconds > 0 ? remainingSeconds + "秒" : "");
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                                "&a✔ 游戏时间已设置为 &f" + seconds + "秒 &7(" + timeStr + ")"));
                        plugin.getGuiManager().openGUI(player, new SetupMainGUI(player, plugin, arena));
                    } catch (NumberFormatException e) {
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                                "&c请输入有效的数字（秒数），例如: 300"));
                    }
                    break;

                default:
                    break;
            }
        });
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        ToolSession session = toolSessions.get(player.getUniqueId());
        if (session == null) return;

        ItemStack dropped = event.getItemDrop().getItemStack();
        if (isSetupTool(dropped, session.getToolType())) {
            event.getItemDrop().remove();
            toolSessions.remove(player.getUniqueId());
            player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                    "&8[设置] &7已退出工具模式。使用 &f/mm setup &7重新打开设置菜单。"));
            Bukkit.getScheduler().runTaskLater(plugin, () ->
                    plugin.getGuiManager().openGUI(player, new SetupMainGUI(player, plugin, session.getArena())), 2L);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        toolSessions.remove(uuid);
        inputSessions.remove(uuid);
    }

    private boolean isSetupTool(ItemStack item, ToolType type) {
        if (item == null || !item.hasItemMeta()) return false;
        if (item.getType() != type.getMaterial()) return false;
        String name = item.getItemMeta().getDisplayName();
        return name != null && name.contains(ChatColor.stripColor(
                ChatColor.translateAlternateColorCodes('&', type.getDisplayName())).substring(0, 4));
    }

    private void removeToolFromInventory(Player player) {
        ToolSession old = toolSessions.remove(player.getUniqueId());
        if (old == null) return;
        player.getInventory().remove(old.getToolType().getMaterial());
    }

    private static String formatLoc(ArenaLocation loc) {
        return ChatColor.translateAlternateColorCodes('&',
                "&8(&7" + (int) loc.getX() + "&8, &7" + (int) loc.getY()
                + "&8, &7" + (int) loc.getZ() + "&8, yaw=&7" + (int) loc.getYaw() + "&8)");
    }

    private static class ToolSession {
        private final ToolType toolType;
        private final Arena arena;

        ToolSession(ToolType toolType, Arena arena) {
            this.toolType = toolType;
            this.arena = arena;
        }

        public ToolType getToolType() { return toolType; }
        public Arena getArena() { return arena; }
    }
}
