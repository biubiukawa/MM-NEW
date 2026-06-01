package com.minecraft.murdermystery.listeners;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.GamePlayer;
import com.minecraft.murdermystery.arena.Role;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.ItemStack;

public class GoldListener implements Listener {
    private final MurderMysteryPlugin plugin;

    public GoldListener(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerPickupItem(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        
        Player player = (Player) event.getEntity();
        Item item = event.getItem();
        
        if (item.getItemStack().getType() != Material.GOLD_INGOT) return;
        
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        if (gp == null || gp.getArena() == null) return;
        
        Arena arena = gp.getArena();
        
        if (!arena.getState().isInGame()) {
            event.setCancelled(true);
            return;
        }
        
        if (!gp.isAlive() || gp.getRole() == Role.SPECTATOR) {
            event.setCancelled(true);
            return;
        }
        
        event.setCancelled(true);
        item.remove();
        
        plugin.getGoldSpawnManager().removeActiveGold(arena, item.getLocation());
        
        int goldToAdd = 1;
        
        gp.addGold(goldToAdd); // Updates both goldCollected and currentGold
        
        // Reward gold pickup
        plugin.getRewardManager().rewardGoldPickup(player, gp.getGoldCollected());
        
        // Update slot 8 with gold item
        int currentGold = gp.getGoldIngots();
        ItemStack goldItem = new ItemStack(Material.GOLD_INGOT, currentGold);
        org.bukkit.inventory.meta.ItemMeta meta = goldItem.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', "&6金锭"));
            if (gp.getRole() == Role.INNOCENT) {
                meta.setLore(java.util.Arrays.asList(
                    ChatColor.translateAlternateColorCodes('&', "&7收集 &e10 &7个金锭"),
                    ChatColor.translateAlternateColorCodes('&', "&7即可获得一把弓和箭！")
                ));
            } else if (gp.getRole() == Role.MURDERER) {
                meta.setLore(java.util.Arrays.asList(
                    ChatColor.translateAlternateColorCodes('&', "&7收集的金锭"),
                    ChatColor.translateAlternateColorCodes('&', "&c杀手无法兑换物品")
                ));
            } else {
                meta.setLore(java.util.Arrays.asList(
                    ChatColor.translateAlternateColorCodes('&', "&7收集的金锭")
                ));
            }
            goldItem.setItemMeta(meta);
        }
        player.getInventory().setItem(8, goldItem);

        int bowCost = plugin.getConfigManager().getMainConfig().getInt("Gold.BowCost", 10);
        
        // Only innocents can exchange gold for bow
        if (gp.getRole() == Role.INNOCENT && gp.getGoldIngots() >= bowCost) {
            // Check if player already has a bow (innocent or detective bow)
            boolean hasBow = false;
            for (ItemStack invItem : player.getInventory().getContents()) {
                if (invItem != null && invItem.getType() == Material.BOW) {
                    if (plugin.getGameItemManager().isInnocentBow(invItem) || 
                        plugin.getGameItemManager().isDetectiveBow(invItem)) {
                        hasBow = true;
                        break;
                    }
                }
            }
            
            // Only give bow if player doesn't already have one
            if (!hasBow) {
                int arrows = plugin.getConfigManager().getMainConfig().getInt("Gold.BowArrows", 3);
                
                gp.setGoldIngots(gp.getGoldIngots() - bowCost);
                
                // Update gold in slot 8 after buying bow
                if (gp.getGoldIngots() > 0) {
                    goldItem.setAmount(gp.getGoldIngots());
                    player.getInventory().setItem(8, goldItem);
                } else {
                    player.getInventory().setItem(8, null);
                }
                
                plugin.getGameItemManager().giveInnocentBow(player, arrows);
                
                // Reward obtaining bow
                plugin.getRewardManager().rewardRoleSpecific(player, 
                    com.minecraft.murdermystery.arena.Role.INNOCENT, "ObtainBow", null);
                
                player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                    plugin.getConfigManager().getMessage("game.bow-obtained")));
            }
        }
    }
}
