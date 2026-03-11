package com.minecraft.murdermystery.commands;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class JoinCommand implements CommandExecutor {
    
    private final MurderMysteryPlugin plugin;
    
    public JoinCommand(MurderMysteryPlugin plugin) {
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
        
        if (!player.hasPermission("murdermystery.join")) {
            player.sendMessage("§c你没有权限加入游戏！");
            return true;
        }
        
        if (args.length == 0) {
            Arena arena = plugin.getArenaManager().findBestArena(player);
            if (arena == null) {
                player.sendMessage("§c当前没有可用的竞技场！");
                return true;
            }
            
            if (plugin.getArenaManager().joinArena(player, arena.getId())) {
                player.sendMessage("§a成功加入竞技场: §e" + arena.getMapName());
            }
            return true;
        }
        
        String arenaId = args[0];
        if (plugin.getArenaManager().joinArena(player, arenaId)) {
            Arena arena = plugin.getArenaManager().getArena(arenaId);
            player.sendMessage("§a成功加入竞技场: §e" + arena.getMapName());
        } else {
            player.sendMessage("§c无法加入竞技场！");
        }
        
        return true;
    }
}
