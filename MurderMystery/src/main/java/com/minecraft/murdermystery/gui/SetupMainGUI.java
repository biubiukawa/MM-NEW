package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.setup.SetupToolManager;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 竞技场设置主菜单 (5行 45格)
 *
 * 布局:
 * [■][■][■][■][■][■][■][■][■]  行0 边框
 * [■][ℹ][ ][✏][ ][🎮][ ][ ][■]  行1  10=信息 12=改名 14=模式
 * [■][🏛][ ][👻][ ][🎯][ ][💰][■]  行2  19=等待工具 21=旁观工具 23=游戏工具 25=金锭工具
 * [■][ ][📄][ ][⚙][ ][💾][ ][■]  行3  29=坐标列表 31=人数设置 33=保存
 * [■][■][■][■][←][■][■][🗑][■]  行4  40=返回 43=删除
 */
public class SetupMainGUI extends BaseGUI {

    private final MurderMysteryPlugin plugin;
    private final Arena arena;

    public SetupMainGUI(Player player, MurderMysteryPlugin plugin, Arena arena) {
        super(player, ChatColor.translateAlternateColorCodes('&',
                "&8竞技场设置 &7- &f" + arena.getDisplayName()), 5);
        this.plugin = plugin;
        this.arena = arena;
    }

    @Override
    public void setContents() {
        inventory.clear();
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        boolean hasLobby     = arena.getLobbySpawn() != null;
        boolean hasSpectator = arena.getSpectatorSpawn() != null;
        int gameSpawns       = arena.getSpawnPoints().size();
        int goldSpawns       = arena.getGoldSpawnPoints().size();

        String uuidShort = arena.getArenaUUID() != null
                ? arena.getArenaUUID().toString().substring(0, 8) + "..."
                : "未生成";

        inventory.setItem(10, createItem(Material.WRITABLE_BOOK,
                ChatColor.translateAlternateColorCodes('&', "&f" + arena.getDisplayName()),
                ChatColor.translateAlternateColorCodes('&', "&8ID: &7" + arena.getId()),
                ChatColor.translateAlternateColorCodes('&', "&8UUID: &7" + uuidShort),
                ChatColor.translateAlternateColorCodes('&', "&8模式: &7" + arena.getGameMode()),
                ChatColor.translateAlternateColorCodes('&', "&8人数: &7" + arena.getMinPlayers() + " - " + arena.getMaxPlayers()),
                ChatColor.translateAlternateColorCodes('&', "&8游戏时长: &7" + arena.getGameTime() + "秒"),
                "",
                ChatColor.translateAlternateColorCodes('&', (hasLobby ? "&a✔" : "&c✗") + " &7等待出生点"),
                ChatColor.translateAlternateColorCodes('&', (hasSpectator ? "&a✔" : "&c✗") + " &7旁观者出生点"),
                ChatColor.translateAlternateColorCodes('&', "&b" + gameSpawns + " &7个游戏出生点"),
                ChatColor.translateAlternateColorCodes('&', "&6" + goldSpawns + " &7个金锭生成点")
        ));

        inventory.setItem(12, createItem(Material.NAME_TAG,
                ChatColor.translateAlternateColorCodes('&', "&e修改显示名称"),
                ChatColor.translateAlternateColorCodes('&', "&7当前: &f" + arena.getDisplayName()),
                "",
                ChatColor.translateAlternateColorCodes('&', "&7点击后在聊天框输入新名称")));

        inventory.setItem(14, createItem(Material.COMPARATOR,
                ChatColor.translateAlternateColorCodes('&', "&e切换游戏模式"),
                ChatColor.translateAlternateColorCodes('&', "&7当前: &f" + arena.getGameMode()),
                "",
                ChatColor.translateAlternateColorCodes('&', "&7左键 → CLASSIC (经典模式)"),
                ChatColor.translateAlternateColorCodes('&', "&7右键 → MULTI (双倍模式)")));

        inventory.setItem(19, createItem(Material.GOLD_BLOCK,
                ChatColor.translateAlternateColorCodes('&', "&e等待出生点工具"),
                ChatColor.translateAlternateColorCodes('&', (hasLobby ? "&a✔ 已设置" : "&c✗ 未设置")),
                "",
                ChatColor.translateAlternateColorCodes('&', "&7点击获取工具，左键方块标记位置")));

        inventory.setItem(21, createItem(Material.PURPLE_STAINED_GLASS,
                ChatColor.translateAlternateColorCodes('&', "&d旁观者出生点工具"),
                ChatColor.translateAlternateColorCodes('&', (hasSpectator ? "&a✔ 已设置" : "&c✗ 未设置")),
                "",
                ChatColor.translateAlternateColorCodes('&', "&7点击获取工具，左键方块标记位置")));

        inventory.setItem(23, createItem(Material.DIAMOND_BLOCK,
                ChatColor.translateAlternateColorCodes('&', "&b游戏出生点工具"),
                ChatColor.translateAlternateColorCodes('&', "&b" + gameSpawns + " &7个已设置"),
                "",
                ChatColor.translateAlternateColorCodes('&', "&7点击获取工具，左键方块添加出生点"),
                ChatColor.translateAlternateColorCodes('&', "&8朝向 = 玩家当前面向方向")));

        inventory.setItem(25, createItem(Material.GOLD_INGOT,
                ChatColor.translateAlternateColorCodes('&', "&6金锭生成点工具"),
                ChatColor.translateAlternateColorCodes('&', "&6" + goldSpawns + " &7个已设置"),
                "",
                ChatColor.translateAlternateColorCodes('&', "&7点击获取工具，左键方块添加生成点")));

        inventory.setItem(29, createItem(Material.PAPER,
                ChatColor.translateAlternateColorCodes('&', "&f查看全部坐标"),
                ChatColor.translateAlternateColorCodes('&', "&7共 &f" + getTotalCoords() + " &7个已标记坐标"),
                "",
                ChatColor.translateAlternateColorCodes('&', "&7左键坐标 → 传送到该位置"),
                ChatColor.translateAlternateColorCodes('&', "&7右键坐标 → 删除该坐标")));

        inventory.setItem(31, createItem(Material.COMPARATOR,
                ChatColor.translateAlternateColorCodes('&', "&7人数设置"),
                ChatColor.translateAlternateColorCodes('&', "&8最少玩家: &7" + arena.getMinPlayers()),
                ChatColor.translateAlternateColorCodes('&', "&8最多玩家: &7" + arena.getMaxPlayers()),
                "",
                ChatColor.translateAlternateColorCodes('&', "&7左键增加最少人数 &8(+1)"),
                ChatColor.translateAlternateColorCodes('&', "&7右键减少最少人数 &8(-1)"),
                ChatColor.translateAlternateColorCodes('&', "&7Shift+左键 增加最多人数 &8(+1)"),
                ChatColor.translateAlternateColorCodes('&', "&7Shift+右键 减少最多人数 &8(-1)")));

        inventory.setItem(32, createItem(Material.CLOCK,
                ChatColor.translateAlternateColorCodes('&', "&e游戏时间设置"),
                ChatColor.translateAlternateColorCodes('&', "&7当前: &f" + arena.getGameTime() + "秒 &7(" + (arena.getGameTime() / 60) + "分钟)"),
                "",
                ChatColor.translateAlternateColorCodes('&', "&7点击在聊天框输入时间"),
                ChatColor.translateAlternateColorCodes('&', "&8范围: 180-3600秒 (3-60分钟)")));

        inventory.setItem(34, createItem(Material.EMERALD,
                ChatColor.translateAlternateColorCodes('&', "&a保存竞技场"),
                ChatColor.translateAlternateColorCodes('&', "&7将当前设置保存到文件"),
                "",
                ChatColor.translateAlternateColorCodes('&', "&e点击保存")));

        buildActivateButton();

        inventory.setItem(40, createItem(Material.ARROW,
                ChatColor.translateAlternateColorCodes('&', "&7返回竞技场列表")));

        inventory.setItem(44, createItem(Material.TNT,
                ChatColor.translateAlternateColorCodes('&', "&c删除竞技场"),
                ChatColor.translateAlternateColorCodes('&', "&7删除此竞技场及其所有配置"),
                "",
                ChatColor.translateAlternateColorCodes('&', "&c⚠ Shift+点击 确认删除")));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        int slot = event.getSlot();
        Player player = (Player) event.getWhoClicked();
        ClickType click = event.getClick();

        switch (slot) {
            case 12:
                player.closeInventory();
                plugin.getSetupToolManager().startDisplayNameEdit(player, arena);
                break;

            case 14:
                if (click == ClickType.RIGHT || click == ClickType.SHIFT_RIGHT) {
                    arena.setGameMode("MULTI");
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                            "&a✔ 游戏模式已切换为 &fMULTI &7(双倍模式 - 双侦探双杀手)"));
                } else {
                    arena.setGameMode("CLASSIC");
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                            "&a✔ 游戏模式已切换为 &fCLASSIC &7(经典模式)"));
                }
                setContents();
                break;

            case 19:
                player.closeInventory();
                plugin.getSetupToolManager().giveTool(player, SetupToolManager.ToolType.LOBBY_SPAWN, arena);
                break;

            case 21:
                player.closeInventory();
                plugin.getSetupToolManager().giveTool(player, SetupToolManager.ToolType.SPECTATOR_SPAWN, arena);
                break;

            case 23:
                player.closeInventory();
                plugin.getSetupToolManager().giveTool(player, SetupToolManager.ToolType.GAME_SPAWN, arena);
                break;

            case 25:
                player.closeInventory();
                plugin.getSetupToolManager().giveTool(player, SetupToolManager.ToolType.GOLD_SPAWN, arena);
                break;

            case 29:
                plugin.getGuiManager().openGUI(player, new CoordinateListGUI(player, plugin, arena));
                break;

            case 31:
                handlePlayerCountClick(click);
                setContents();
                break;

            case 32:
                player.closeInventory();
                plugin.getSetupToolManager().startGameTimeEdit(player, arena);
                break;

            case 36:
                if (arena.isActive()) {
                    arena.setActive(false);
                    plugin.getArenaManager().saveArena(arena);
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                            "&c✔ 竞技场已停用。玩家无法再加入。"));
                } else if (isArenaReady()) {
                    arena.setActive(true);
                    plugin.getArenaManager().saveArena(arena);
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                            "&a✔ 竞技场已激活！玩家现在可以加入。"));
                } else {
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                            "&c⚠ 请先完成所有必需坐标设置再激活竞技场！"));
                }
                setContents();
                break;

            case 34:
                plugin.getArenaManager().saveArena(arena);
                player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                        "&a✔ 竞技场 \"&f" + arena.getDisplayName() + "&a\" 已保存！"));
                setContents();
                break;

            case 40:
                plugin.getGuiManager().openGUI(player, new ArenaListGUI(player, plugin));
                break;

            case 44:
                if (click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT) {
                    String id = arena.getId();
                    String name = arena.getDisplayName();
                    plugin.getArenaManager().deleteArena(id);
                    player.closeInventory();
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                            "&c✔ 竞技场 \"&f" + name + "&c\" 已删除！"));
                } else {
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                            "&c⚠ Shift+点击 TNT 确认删除竞技场！"));
                }
                break;

            default:
                break;
        }
    }

    private void handlePlayerCountClick(ClickType click) {
        switch (click) {
            case LEFT:
                arena.setMinPlayers(Math.min(arena.getMinPlayers() + 1, arena.getMaxPlayers()));
                break;
            case RIGHT:
                arena.setMinPlayers(Math.max(2, arena.getMinPlayers() - 1));
                break;
            case SHIFT_LEFT:
                arena.setMaxPlayers(Math.min(arena.getMaxPlayers() + 1, 32));
                break;
            case SHIFT_RIGHT:
                arena.setMaxPlayers(Math.max(arena.getMinPlayers(), arena.getMaxPlayers() - 1));
                break;
            default:
                break;
        }
    }

    private void buildActivateButton() {
        boolean ready = isArenaReady();
        if (arena.isActive()) {
            inventory.setItem(36, createItem(Material.LIME_CONCRETE,
                    ChatColor.translateAlternateColorCodes('&', "&a竞技场已激活"),
                    ChatColor.translateAlternateColorCodes('&', "&7玩家现在可以加入此竞技场"),
                    "",
                    ChatColor.translateAlternateColorCodes('&', "&c点击 停用竞技场")));
        } else if (ready) {
            inventory.setItem(36, createItem(Material.YELLOW_CONCRETE,
                    ChatColor.translateAlternateColorCodes('&', "&e点击激活竞技场"),
                    ChatColor.translateAlternateColorCodes('&', "&7所有必需坐标已设置，可以激活"),
                    "",
                    ChatColor.translateAlternateColorCodes('&', "&a点击 激活竞技场")));
        } else {
            List<String> missing = getMissingItems();
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.translateAlternateColorCodes('&', "&c竞技场尚未完成设置"));
            lore.add("");
            lore.add(ChatColor.translateAlternateColorCodes('&', "&7缺少以下配置:"));
            for (String m : missing) {
                lore.add(ChatColor.translateAlternateColorCodes('&', "&c✗ &7" + m));
            }
            inventory.setItem(36, createItem(Material.RED_CONCRETE,
                    ChatColor.translateAlternateColorCodes('&', "&c无法激活"),
                    lore));
        }
    }

    private boolean isArenaReady() {
        return arena.getLobbySpawn() != null
            && arena.getSpectatorSpawn() != null
            && arena.getSpawnPoints().size() >= arena.getMinPlayers()
            && !arena.getGoldSpawnPoints().isEmpty();
    }

    private List<String> getMissingItems() {
        List<String> missing = new ArrayList<>();
        if (arena.getLobbySpawn() == null)       missing.add("等待出生点");
        if (arena.getSpectatorSpawn() == null)   missing.add("旁观者出生点");
        if (arena.getSpawnPoints().size() < arena.getMinPlayers())
            missing.add("游戏出生点 (需 " + arena.getMinPlayers() + " 个, 已有 " + arena.getSpawnPoints().size() + " 个)");
        if (arena.getGoldSpawnPoints().isEmpty()) missing.add("至少 1 个金锭生成点");
        return missing;
    }

    private int getTotalCoords() {
        int total = 0;
        if (arena.getLobbySpawn() != null) total++;
        if (arena.getSpectatorSpawn() != null) total++;
        total += arena.getSpawnPoints().size();
        total += arena.getGoldSpawnPoints().size();
        return total;
    }
}
