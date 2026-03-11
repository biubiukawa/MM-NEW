package com.minecraft.murdermystery.gui;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.GamePlayer;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class SpectatorTeleportGUI extends BaseGUI {
    private final MurderMysteryPlugin plugin;
    private final Arena arena;

    public SpectatorTeleportGUI(Player player, MurderMysteryPlugin plugin, Arena arena) {
        super(player, ChatColor.translateAlternateColorCodes('&', "&6传送到玩家"), 4);
        this.plugin = plugin;
        this.arena = arena;
    }

    @Override
    public void setContents() {
        ItemStack border = createGlassPane(7, " ");
        fillBorder(border);

        List<GamePlayer> alivePlayers = arena.getPlayers().values().stream()
            .filter(GamePlayer::isAlive)
            .collect(Collectors.toList());

        int[] slots = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25
        };

        for (int i = 0; i < Math.min(alivePlayers.size(), slots.length); i++) {
            GamePlayer gp = alivePlayers.get(i);
            Player target = plugin.getServer().getPlayer(gp.getUuid());
            
            if (target == null) continue;

            ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) skull.getItemMeta();
            if (meta != null) {
                meta.setOwningPlayer(target);
                meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', 
                    "&e" + target.getName()));
                
                List<String> lore = new ArrayList<>();
                lore.add(ChatColor.translateAlternateColorCodes('&', 
                    "&7角色: " + gp.getRole().getColor() + gp.getRole().getDisplayName()));
                lore.add(ChatColor.translateAlternateColorCodes('&', 
                    "&7击杀: &f" + gp.getKills()));
                lore.add(ChatColor.translateAlternateColorCodes('&', 
                    "&7金锭: &6" + gp.getGoldIngots()));
                lore.add("");
                lore.add(ChatColor.translateAlternateColorCodes('&', 
                    "&e点击传送"));
                
                meta.setLore(lore);
                skull.setItemMeta(meta);
            }

            inventory.setItem(slots[i], skull);
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        
        Player player = (Player) event.getWhoClicked();
        ItemStack clicked = event.getCurrentItem();
        
        if (clicked == null || clicked.getType() != Material.PLAYER_HEAD) return;
        
        SkullMeta meta = (SkullMeta) clicked.getItemMeta();
        if (meta == null || meta.getOwningPlayer() == null) return;
        
        Player target = meta.getOwningPlayer().getPlayer();
        if (target != null && target.isOnline()) {
            player.teleport(target.getLocation());
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                "&a已传送到 " + target.getName()));
            player.closeInventory();
        }
    }
}
