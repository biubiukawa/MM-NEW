package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class SpectatorSettingsGUI extends BaseGUI {
    private final MurderMysteryPlugin plugin;

    public SpectatorSettingsGUI(Player player, MurderMysteryPlugin plugin) {
        super(player, ChatColor.translateAlternateColorCodes('&', "&6旁观者设置"), 4);
        this.plugin = plugin;
    }

    @Override
    public void setContents() {
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        ItemStack speed1 = createItem(Material.LEATHER_BOOTS,
            ChatColor.translateAlternateColorCodes('&', "&f慢速飞行"),
            ChatColor.translateAlternateColorCodes('&', "&7飞行速度: 1x"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e点击设置"));

        ItemStack speed2 = createItem(Material.CHAINMAIL_BOOTS,
            ChatColor.translateAlternateColorCodes('&', "&a普通飞行"),
            ChatColor.translateAlternateColorCodes('&', "&7飞行速度: 2x"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e点击设置"));

        ItemStack speed3 = createItem(Material.IRON_BOOTS,
            ChatColor.translateAlternateColorCodes('&', "&e快速飞行"),
            ChatColor.translateAlternateColorCodes('&', "&7飞行速度: 3x"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e点击设置"));

        ItemStack speed4 = createItem(Material.DIAMOND_BOOTS,
            ChatColor.translateAlternateColorCodes('&', "&c极速飞行"),
            ChatColor.translateAlternateColorCodes('&', "&7飞行速度: 4x"),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e点击设置"));

        boolean hasNightVision = player.hasPotionEffect(PotionEffectType.NIGHT_VISION);
        ItemStack nightVision = createItem(
            hasNightVision ? Material.LIME_DYE : Material.GRAY_DYE,
            ChatColor.translateAlternateColorCodes('&', "&e夜视"),
            ChatColor.translateAlternateColorCodes('&', "&7状态: " + (hasNightVision ? "&a开启" : "&c关闭")),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e点击切换"));
            
        com.minecraft.murdermystery.arena.GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        boolean seeOthers = gp != null && gp.isCanSeeOtherSpectators();
        ItemStack visibility = createItem(
            seeOthers ? Material.ENDER_EYE : Material.ENDER_PEARL,
            ChatColor.translateAlternateColorCodes('&', "&e旁观者可见性"),
            ChatColor.translateAlternateColorCodes('&', "&7状态: " + (seeOthers ? "&a显示" : "&c隐藏")),
            "",
            ChatColor.translateAlternateColorCodes('&', "&e点击切换其他旁观者的显示"));

        inventory.setItem(10, speed1);
        inventory.setItem(12, speed2);
        inventory.setItem(14, speed3);
        inventory.setItem(16, speed4);
        inventory.setItem(30, nightVision);
        inventory.setItem(32, visibility);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        
        Player player = (Player) event.getWhoClicked();
        int slot = event.getSlot();

        if (slot == 10) {
            player.setFlySpeed(0.1f);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a飞行速度已设置为 &e1x"));
            player.closeInventory();
        } else if (slot == 12) {
            player.setFlySpeed(0.2f);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a飞行速度已设置为 &e2x"));
            player.closeInventory();
        } else if (slot == 14) {
            player.setFlySpeed(0.3f);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a飞行速度已设置为 &e3x"));
            player.closeInventory();
        } else if (slot == 16) {
            player.setFlySpeed(0.4f);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a飞行速度已设置为 &e4x"));
            player.closeInventory();
        } else if (slot == 30) {
            if (player.hasPotionEffect(PotionEffectType.NIGHT_VISION)) {
                player.removePotionEffect(PotionEffectType.NIGHT_VISION);
                player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                    "&c夜视已关闭"));
            } else {
                player.addPotionEffect(new PotionEffect(
                    PotionEffectType.NIGHT_VISION, Integer.MAX_VALUE, 0, false, false));
                player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                    "&a夜视已开启"));
            }
            setContents();
        } else if (slot == 32) {
            com.minecraft.murdermystery.arena.GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
            if (gp != null && gp.getArena() != null) {
                boolean newState = !gp.isCanSeeOtherSpectators();
                gp.setCanSeeOtherSpectators(newState);
                
                for (com.minecraft.murdermystery.arena.GamePlayer otherGp : gp.getArena().getPlayers().values()) {
                    if (otherGp.getRole() == com.minecraft.murdermystery.arena.Role.SPECTATOR && !otherGp.getUuid().equals(player.getUniqueId())) {
                        org.bukkit.entity.Player otherSpec = plugin.getServer().getPlayer(otherGp.getUuid());
                        if (otherSpec != null) {
                            if (newState) {
                                player.showPlayer(plugin, otherSpec);
                            } else {
                                player.hidePlayer(plugin, otherSpec);
                            }
                        }
                    }
                }
                
                player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                    newState ? "&a已显示其他旁观者" : "&c已隐藏其他旁观者"));
                setContents();
            }
        }
    }
}
