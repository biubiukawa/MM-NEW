package com.minecraft.murdermystery.listeners;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.GamePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerListener implements Listener {
    
    private final MurderMysteryPlugin plugin;
    
    public PlayerListener(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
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
}
