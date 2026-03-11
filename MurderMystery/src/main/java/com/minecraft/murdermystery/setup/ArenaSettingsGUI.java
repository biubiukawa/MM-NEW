package com.minecraft.murdermystery.setup;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.gui.BaseGUI;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

public class ArenaSettingsGUI extends BaseGUI {
    private final MurderMysteryPlugin plugin;
    private final Arena arena;
    private final ArenaSetupGUI parentGUI;

    public ArenaSettingsGUI(Player player, MurderMysteryPlugin plugin, Arena arena, ArenaSetupGUI parentGUI) {
        super(player, ChatColor.translateAlternateColorCodes('&', "&6竞技场设置 - " + arena.getMapName()), 4);
        this.plugin = plugin;
        this.arena = arena;
        this.parentGUI = parentGUI;
    }

    @Override
    public void setContents() {
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        ItemStack minPlayers = createItem(Material.PLAYER_HEAD,
            ChatColor.translateAlternateColorCodes('&', "&e最小玩家数"),
            ChatColor.translateAlternateColorCodes('&', "&7当前: &f" + arena.getMinPlayers()),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e左键 &a+1"),
            ChatColor.translateAlternateColorCodes('&', "&e右键 &c-1"));

        ItemStack maxPlayers = createItem(Material.PLAYER_HEAD,
            ChatColor.translateAlternateColorCodes('&', "&e最大玩家数"),
            ChatColor.translateAlternateColorCodes('&', "&7当前: &f" + arena.getMaxPlayers()),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e左键 &a+1"),
            ChatColor.translateAlternateColorCodes('&', "&e右键 &c-1"));

        ItemStack gameTime = createItem(Material.CLOCK,
            ChatColor.translateAlternateColorCodes('&', "&e游戏时间（秒）"),
            ChatColor.translateAlternateColorCodes('&', "&7当前: &f" + arena.getGameTime() + "秒 (" + (arena.getGameTime() / 60) + "分钟)"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e左键 &a+30秒"),
            ChatColor.translateAlternateColorCodes('&', "&e右键 &c-30秒"),
            ChatColor.translateAlternateColorCodes('&', "&eShift+左键 &7→ 聊天框输入"));

        ItemStack gameMode = createItem(Material.DIAMOND_SWORD,
            ChatColor.translateAlternateColorCodes('&', "&e游戏模式"),
            ChatColor.translateAlternateColorCodes('&', "&7当前: &f" + arena.getGameMode()),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e点击切换"),
            ChatColor.translateAlternateColorCodes('&', "&7CLASSIC (经典) / MULTI (双倍)"));

        ItemStack backButton = createItem(Material.BARRIER,
            ChatColor.translateAlternateColorCodes('&', "&c返回"));

        inventory.setItem(10, minPlayers);
        inventory.setItem(12, maxPlayers);
        inventory.setItem(14, gameTime);
        inventory.setItem(16, gameMode);
        inventory.setItem(31, backButton);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        
        Player player = (Player) event.getWhoClicked();
        int slot = event.getSlot();

        if (slot == 10) {
            if (event.isLeftClick()) {
                arena.setMinPlayers(arena.getMinPlayers() + 1);
            } else if (event.isRightClick() && arena.getMinPlayers() > 2) {
                arena.setMinPlayers(arena.getMinPlayers() - 1);
            }
            setContents();
        } else if (slot == 12) {
            if (event.isLeftClick()) {
                arena.setMaxPlayers(arena.getMaxPlayers() + 1);
            } else if (event.isRightClick() && arena.getMaxPlayers() > arena.getMinPlayers()) {
                arena.setMaxPlayers(arena.getMaxPlayers() - 1);
            }
            setContents();
        } else if (slot == 14) {
            if (event.getClick() == org.bukkit.event.inventory.ClickType.SHIFT_LEFT) {
                player.closeInventory();
                plugin.getSetupToolManager().startGameTimeEdit(player, arena);
            } else if (event.isLeftClick()) {
                int newTime = Math.min(arena.getGameTime() + 30, 3600);
                arena.setGameTime(newTime);
                setContents();
            } else if (event.isRightClick() && arena.getGameTime() > 180) {
                int newTime = Math.max(arena.getGameTime() - 30, 180);
                arena.setGameTime(newTime);
                setContents();
            }
        } else if (slot == 16) {
            String currentMode = arena.getGameMode();
            String newMode = currentMode.equals("CLASSIC") ? "MULTI" : "CLASSIC";
            arena.setGameMode(newMode);
            String modeDesc = newMode.equals("CLASSIC") ? "经典模式" : "双倍模式 (双侦探双杀手)";
            player.sendMessage(ChatColor.translateAlternateColorCodes('&',
                    "&a✔ 游戏模式已切换为 &f" + newMode + " &7(" + modeDesc + ")"));
            setContents();
        } else if (slot == 31) {
            plugin.getGuiManager().openGUI(player, parentGUI);
        }
    }
}
