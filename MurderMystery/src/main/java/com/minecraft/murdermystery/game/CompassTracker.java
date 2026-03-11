package com.minecraft.murdermystery.game;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.GamePlayer;
import com.minecraft.murdermystery.arena.Role;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;

public class CompassTracker extends BukkitRunnable {
    private final MurderMysteryPlugin plugin;
    private final Arena arena;

    public CompassTracker(MurderMysteryPlugin plugin, Arena arena) {
        this.plugin = plugin;
        this.arena = arena;
    }

    @Override
    public void run() {
        if (arena == null || !arena.getState().isGameActive()) {
            this.cancel();
            return;
        }

        updateBowTrackerCompasses();
        updatePlayerTrackerCompasses();
    }

    private void updateBowTrackerCompasses() {
        if (!arena.isDetectiveBowDropped() || arena.getDetectiveBowLocation() == null) {
            return;
        }

        Location bowLocation = arena.getDetectiveBowLocation();

        for (GamePlayer gp : arena.getPlayers().values()) {
            if (gp.isAlive() && gp.getRole() == Role.INNOCENT) {
                Player player = plugin.getServer().getPlayer(gp.getUuid());
                if (player != null && player.isOnline()) {
                    updateCompass(player, bowLocation, true);
                }
            }
        }
    }

    private void updatePlayerTrackerCompasses() {
        long aliveGoodGuys = arena.getPlayers().values().stream()
            .filter(gp -> gp.isAlive() && (gp.getRole() == Role.INNOCENT || gp.getRole() == Role.DETECTIVE))
            .count();

        if (aliveGoodGuys != 1) {
            return;
        }

        GamePlayer lastGoodGuy = arena.getPlayers().values().stream()
            .filter(gp -> gp.isAlive() && (gp.getRole() == Role.INNOCENT || gp.getRole() == Role.DETECTIVE))
            .findFirst()
            .orElse(null);

        if (lastGoodGuy == null) return;

        Player goodGuyPlayer = plugin.getServer().getPlayer(lastGoodGuy.getUuid());
        if (goodGuyPlayer == null || !goodGuyPlayer.isOnline()) return;

        Location goodGuyLocation = goodGuyPlayer.getLocation();

        for (GamePlayer gp : arena.getPlayers().values()) {
            if (gp.isAlive() && gp.getRole() == Role.MURDERER) {
                Player murderer = plugin.getServer().getPlayer(gp.getUuid());
                if (murderer != null && murderer.isOnline()) {
                    updateCompass(murderer, goodGuyLocation, false);
                }
            }
        }
    }

    private void updateCompass(Player player, Location target, boolean isBowTracker) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null) continue;

            boolean isCorrectCompass = isBowTracker ? 
                plugin.getGameItemManager().isBowTrackerCompass(item) :
                plugin.getGameItemManager().isPlayerTrackerCompass(item);

            if (isCorrectCompass && item.getItemMeta() instanceof CompassMeta) {
                CompassMeta meta = (CompassMeta) item.getItemMeta();
                
                meta.setLodestone(target);
                meta.setLodestoneTracked(false);
                item.setItemMeta(meta);
                
                // 在 ActionBar 显示距离信息
                int distance = (int) player.getLocation().distance(target);
                String message;
                if (isBowTracker) {
                    message = ChatColor.translateAlternateColorCodes('&', 
                        "&e侦探之弓 &7| &a" + distance + " 格");
                } else {
                    message = ChatColor.translateAlternateColorCodes('&', 
                        "&c最后的好人 &7| &a" + distance + " 格");
                }
                player.spigot().sendMessage(
                    net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                    net.md_5.bungee.api.chat.TextComponent.fromLegacyText(message)
                );
            }
        }
    }
}
