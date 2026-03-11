package com.minecraft.murdermystery.commands;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.GamePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class LeaveCommand implements CommandExecutor {
    
    private final MurderMysteryPlugin plugin;
    
    public LeaveCommand(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, 
                            @NotNull String label, @NotNull String[] args) {
        
        if (!(sender instanceof Player)) {
            sender.sendMessage("§c此命令只能由玩家执行！");
            return true;
        }
        
        Player player = (Player) sender;
        
        GamePlayer gamePlayer = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        if (gamePlayer == null || !gamePlayer.isInArena()) {
            player.sendMessage("§c你当前不在游戏中！");
            return true;
        }
        
        plugin.getArenaManager().leaveArena(player);
        player.sendMessage("§a你已离开游戏！");
        
        return true;
    }
}
