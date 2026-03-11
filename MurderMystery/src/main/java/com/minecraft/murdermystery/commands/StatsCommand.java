package com.minecraft.murdermystery.commands;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.database.PlayerStats;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public class StatsCommand implements CommandExecutor {
    
    private final MurderMysteryPlugin plugin;
    
    public StatsCommand(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, 
                            @NotNull String label, @NotNull String[] args) {
        
        Player target;
        
        if (args.length == 0) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("§c请指定玩家名称！");
                return true;
            }
            target = (Player) sender;
        } else {
            target = Bukkit.getPlayer(args[0]);
            if (target == null) {
                sender.sendMessage("§c玩家不在线！");
                return true;
            }
        }
        
        UUID uuid = target.getUniqueId();
        PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(uuid);
        
        if (stats == null) {
            sender.sendMessage("§c正在加载玩家数据...");
            plugin.getDatabaseManager().loadPlayerStats(uuid).thenAccept(loadedStats -> {
                displayStats(sender, target.getName(), loadedStats);
            });
            return true;
        }
        
        displayStats(sender, target.getName(), stats);
        return true;
    }
    
    private void displayStats(CommandSender sender, String playerName, PlayerStats stats) {
        sender.sendMessage("§6=== " + playerName + " 的统计数据 ===");
        sender.sendMessage("§e等级: §f" + stats.getLevel() + " §7(经验: " + stats.getExperience() + "/" + stats.getExperienceForNextLevel() + ")");
        sender.sendMessage("§e总场次: §f" + stats.getTotalGames());
        sender.sendMessage("§e总胜利: §f" + stats.getTotalWins() + " §7(" + String.format("%.1f%%", stats.getWinRate()) + ")");
        sender.sendMessage("§e击杀/死亡: §f" + stats.getTotalKills() + "/" + stats.getTotalDeaths() + " §7(K/D: " + String.format("%.2f", stats.getKDRatio()) + ")");
        sender.sendMessage("§e金锭收集: §f" + stats.getTotalGold());
        sender.sendMessage("");
        sender.sendMessage("§6角色统计:");
        sender.sendMessage("§c凶手: §f" + stats.getMurdererWins() + "胜/" + stats.getMurdererGames() + "场");
        sender.sendMessage("§b侦探: §f" + stats.getDetectiveWins() + "胜/" + stats.getDetectiveGames() + "场");
        sender.sendMessage("§a平民: §f" + stats.getInnocentWins() + "胜/" + stats.getInnocentGames() + "场");
    }
}
