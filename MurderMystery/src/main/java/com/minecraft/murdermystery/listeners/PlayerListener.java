package com.minecraft.murdermystery.listeners;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.GamePlayer;
import com.minecraft.murdermystery.arena.Role;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.spigotmc.event.player.PlayerSpawnLocationEvent;

public class PlayerListener implements Listener {
    
    private final MurderMysteryPlugin plugin;
    
    public PlayerListener(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerSpawnLocation(PlayerSpawnLocationEvent event) {
        // If this player has a pending cross-server arena join, override their spawn location
        // directly so they never see their last logout position for even a single frame.
        org.bukkit.Location arenaSpawn = plugin.getArenaManager().getPendingSpawnLocation(event.getPlayer().getUniqueId());
        if (arenaSpawn != null) {
            event.setSpawnLocation(arenaSpawn);
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        // Suppress default join message globally
        event.setJoinMessage(null);
        
        Player player = event.getPlayer();
        
        // Handle pending cross-server joins
        plugin.getArenaManager().handlePlayerJoin(player);
        
        // Give lobby items if they join a lobby server and are not in an arena
        if (plugin.isLobbyServer() && !plugin.getArenaManager().isInArena(player.getUniqueId())) {
            plugin.getGuiManager().giveLobbyItems(player);
        }
        
        // Load player stats from database
        plugin.getArenaManager().loadPlayerStats(player.getUniqueId());
    }
    
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        // Suppress default quit message globally
        event.setQuitMessage(null);
        
        Player player = event.getPlayer();
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        if (gp != null && gp.getArena() != null) {
            Arena arena = gp.getArena();
            
            // Clean up scoreboard and team data
            if (player.getScoreboard() != null) {
                player.getScoreboard().getEntries().forEach(entry -> 
                    player.getScoreboard().resetScores(entry));
            }
            
            plugin.getArenaManager().leaveArena(player);
        } else {
            // 如果玩家不在竞技场内，但也需要保存可能在大厅里发生的数据变更（如购买遗言等）
            // 使用安全保存方法，防止覆盖或重复累加
            plugin.getArenaManager().saveAndSyncPlayerStats(player.getUniqueId());
            // 延迟一点时间清理缓存，确保保存完成
            org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
                plugin.getArenaManager().removePlayerStatsCache(player.getUniqueId());
            }, 5L);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        if (gp == null || gp.getArena() == null) return;
        
        Arena arena = gp.getArena();
        
        // Cancel default chat and handle arena-specific chat
        event.setCancelled(true);
        
        String message = event.getMessage();
        String prefix = "";
        
        // Determine sender prefix based on role
        if (gp.getRole() == Role.SPECTATOR) {
            prefix = ChatColor.GRAY + "[旁观] " + ChatColor.WHITE;
        } else if (gp.getRole() == Role.MURDERER) {
            prefix = ChatColor.RED + "[玩家] " + ChatColor.WHITE;
        } else if (gp.getRole() == Role.DETECTIVE) {
            prefix = ChatColor.BLUE + "[玩家] " + ChatColor.WHITE;
        } else if (gp.getRole() == Role.INNOCENT) {
            prefix = ChatColor.GREEN + "[玩家] " + ChatColor.WHITE;
        } else {
            prefix = ChatColor.WHITE + "[玩家] ";
        }
        
        String formattedMessage = prefix + player.getName() + ChatColor.GRAY + ": " + ChatColor.WHITE + message;
        
        // Send message to appropriate recipients
        for (GamePlayer recipient : arena.getPlayers().values()) {
            Player recipientPlayer = plugin.getServer().getPlayer(recipient.getUuid());
            if (recipientPlayer == null || !recipientPlayer.isOnline()) continue;
            
            // Spectators can only chat with other spectators
            // Active players can only chat with other active players
            if (gp.getRole() == Role.SPECTATOR) {
                // Spectator chat - only visible to other spectators
                if (recipient.getRole() == Role.SPECTATOR) {
                    recipientPlayer.sendMessage(formattedMessage);
                }
            } else {
                // Player chat - only visible to active players (not spectators)
                if (recipient.getRole() != Role.SPECTATOR) {
                    recipientPlayer.sendMessage(formattedMessage);
                }
            }
        }
    }
}
