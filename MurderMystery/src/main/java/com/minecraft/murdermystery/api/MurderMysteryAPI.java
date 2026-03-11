package com.minecraft.murdermystery.api;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.GamePlayer;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.UUID;

public class MurderMysteryAPI {
    
    private final MurderMysteryPlugin plugin;
    
    public MurderMysteryAPI(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    public Arena getArena(String id) {
        return plugin.getArenaManager().getArena(id);
    }
    
    public Collection<Arena> getAllArenas() {
        return plugin.getArenaManager().getArenas();
    }
    
    public GamePlayer getGamePlayer(UUID uuid) {
        return plugin.getArenaManager().getGamePlayer(uuid);
    }
    
    public GamePlayer getGamePlayer(Player player) {
        return getGamePlayer(player.getUniqueId());
    }
    
    public boolean isInGame(Player player) {
        GamePlayer gp = getGamePlayer(player);
        return gp != null && gp.isInArena();
    }
    
    public boolean joinArena(Player player, String arenaId) {
        return plugin.getArenaManager().joinArena(player, arenaId);
    }
    
    public void leaveArena(Player player) {
        plugin.getArenaManager().leaveArena(player);
    }
}
