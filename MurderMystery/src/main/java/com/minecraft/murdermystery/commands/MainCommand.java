package com.minecraft.murdermystery.commands;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.database.PlayerStats;
import com.minecraft.murdermystery.gui.ArenaListGUI;
import com.minecraft.murdermystery.gui.SetupMainGUI;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class MainCommand implements CommandExecutor {
    
    private final MurderMysteryPlugin plugin;
    
    public MainCommand(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, 
                            @NotNull String label, @NotNull String[] args) {
        
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "reload":
                if (!sender.hasPermission("murdermystery.command.reload")) {
                    sender.sendMessage("§c你没有权限执行此命令！");
                    return true;
                }
                
                plugin.getConfigManager().reloadConfigs();
                plugin.getRewardManager().loadConfig();
                plugin.getKnifeManager().loadKnives();
                plugin.getDeathWordManager().loadDeathWords();
                sender.sendMessage("§a配置文件已重新加载！");
                sender.sendMessage("§7已重载: config.yml, messages.yml, rewards.yml, shop.yml");
                sender.sendMessage("§7已重载刀具: " + plugin.getKnifeManager().getAllKnifeTypes().size() + " 种");
                sender.sendMessage("§7已重载遗言: " + plugin.getDeathWordManager().getWordCount() + " 条");
                return true;
                
            case "info":
                sender.sendMessage("§6=== MurderMystery 插件信息 ===");
                sender.sendMessage("§e版本: §f" + plugin.getDescription().getVersion());
                sender.sendMessage("§e作者: §f" + plugin.getDescription().getAuthors());
                sender.sendMessage("§e服务器: §f" + plugin.getServerName());
                sender.sendMessage("§e竞技场数: §f" + plugin.getArenaManager().getArenas().size());
                sender.sendMessage("§e在线玩家: §f" + plugin.getServer().getOnlinePlayers().size());
                return true;
                
            case "setup":
                if (!(sender instanceof Player)) {
                    sender.sendMessage("§c此命令只能由玩家执行！");
                    return true;
                }

                if (!sender.hasPermission("murdermystery.command.setup")) {
                    sender.sendMessage("§c你没有权限执行此命令！");
                    return true;
                }

                Player setupPlayer = (Player) sender;
                if (plugin.getSetupToolManager().isInToolSession(setupPlayer)) {
                    Arena sessionArena = plugin.getSetupToolManager().getToolSessionArena(setupPlayer);
                    if (sessionArena != null) {
                        plugin.getGuiManager().openGUI(setupPlayer,
                                new SetupMainGUI(setupPlayer, plugin, sessionArena));
                        return true;
                    }
                }
                plugin.getGuiManager().openGUI(setupPlayer, new ArenaListGUI(setupPlayer, plugin));
                return true;
                
            case "setcoins":
                return handleSetCoins(sender, args);
                
            case "addcoins":
                return handleAddCoins(sender, args);
                
            case "setlevel":
                return handleSetLevel(sender, args);
                
            case "addlevel":
                return handleAddLevel(sender, args);
                
            case "setexp":
                return handleSetExp(sender, args);
                
            case "addexp":
                return handleAddExp(sender, args);
                
            default:
                sendHelp(sender);
                return true;
        }
    }
    
    private boolean handleSetCoins(CommandSender sender, String[] args) {
        if (!sender.hasPermission("murdermystery.admin.setcoins")) {
            sender.sendMessage("§c你没有权限执行此命令！");
            return true;
        }
        
        if (args.length < 3) {
            sender.sendMessage("§c用法: /mm setcoins <玩家> <数量>");
            return true;
        }
        
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("§c玩家不在线！");
            return true;
        }
        
        try {
            int amount = Integer.parseInt(args[2]);
            if (amount < 0) amount = 0; // 最低为0
            
            PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(target.getUniqueId());
            if (stats == null) {
                sender.sendMessage("§c无法加载玩家数据！");
                return true;
            }
            
            stats.setCoins(amount);
            plugin.getArenaManager().saveAndSyncPlayerStats(target.getUniqueId());
            
            sender.sendMessage("§a已将 " + target.getName() + " 的硬币设置为 " + amount);
            target.sendMessage("§a你的硬币已被设置为 " + amount);
        } catch (NumberFormatException e) {
            sender.sendMessage("§c无效的数量！");
        }
        
        return true;
    }
    
    private boolean handleAddCoins(CommandSender sender, String[] args) {
        if (!sender.hasPermission("murdermystery.admin.addcoins")) {
            sender.sendMessage("§c你没有权限执行此命令！");
            return true;
        }
        
        if (args.length < 3) {
            sender.sendMessage("§c用法: /mm addcoins <玩家> <数量>");
            return true;
        }
        
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("§c玩家不在线！");
            return true;
        }
        
        try {
            int amount = Integer.parseInt(args[2]);
            
            PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(target.getUniqueId());
            if (stats == null) {
                sender.sendMessage("§c无法加载玩家数据！");
                return true;
            }
            
            int newAmount = Math.max(0, stats.getCoins() + amount); // 最低为0
            stats.setCoins(newAmount);
            plugin.getArenaManager().saveAndSyncPlayerStats(target.getUniqueId());
            
            sender.sendMessage("§a已为 " + target.getName() + " 增加 " + amount + " 硬币（当前: " + newAmount + "）");
            target.sendMessage("§a你获得了 " + amount + " 硬币（当前: " + newAmount + "）");
        } catch (NumberFormatException e) {
            sender.sendMessage("§c无效的数量！");
        }
        
        return true;
    }
    
    private boolean handleSetLevel(CommandSender sender, String[] args) {
        if (!sender.hasPermission("murdermystery.admin.setlevel")) {
            sender.sendMessage("§c你没有权限执行此命令！");
            return true;
        }
        
        if (args.length < 3) {
            sender.sendMessage("§c用法: /mm setlevel <玩家> <等级>");
            return true;
        }
        
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("§c玩家不在线！");
            return true;
        }
        
        try {
            int level = Integer.parseInt(args[2]);
            if (level < 1) level = 1; // 最低为1
            
            PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(target.getUniqueId());
            if (stats == null) {
                sender.sendMessage("§c无法加载玩家数据！");
                return true;
            }
            
            stats.setLevel(level);
            plugin.getArenaManager().saveAndSyncPlayerStats(target.getUniqueId());
            
            sender.sendMessage("§a已将 " + target.getName() + " 的等级设置为 " + level);
            target.sendMessage("§a你的等级已被设置为 " + level);
        } catch (NumberFormatException e) {
            sender.sendMessage("§c无效的等级！");
        }
        
        return true;
    }
    
    private boolean handleAddLevel(CommandSender sender, String[] args) {
        if (!sender.hasPermission("murdermystery.admin.addlevel")) {
            sender.sendMessage("§c你没有权限执行此命令！");
            return true;
        }
        
        if (args.length < 3) {
            sender.sendMessage("§c用法: /mm addlevel <玩家> <等级>");
            return true;
        }
        
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("§c玩家不在线！");
            return true;
        }
        
        try {
            int amount = Integer.parseInt(args[2]);
            
            PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(target.getUniqueId());
            if (stats == null) {
                sender.sendMessage("§c无法加载玩家数据！");
                return true;
            }
            
            int newLevel = Math.max(1, stats.getLevel() + amount); // 最低为1
            stats.setLevel(newLevel);
            plugin.getArenaManager().saveAndSyncPlayerStats(target.getUniqueId());
            
            sender.sendMessage("§a已为 " + target.getName() + " 增加 " + amount + " 等级（当前: " + newLevel + "）");
            target.sendMessage("§a你的等级增加了 " + amount + "（当前: " + newLevel + "）");
        } catch (NumberFormatException e) {
            sender.sendMessage("§c无效的等级！");
        }
        
        return true;
    }
    
    private boolean handleSetExp(CommandSender sender, String[] args) {
        if (!sender.hasPermission("murdermystery.admin.setexp")) {
            sender.sendMessage("§c你没有权限执行此命令！");
            return true;
        }
        
        if (args.length < 3) {
            sender.sendMessage("§c用法: /mm setexp <玩家> <经验值>");
            return true;
        }
        
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("§c玩家不在线！");
            return true;
        }
        
        try {
            int exp = Integer.parseInt(args[2]);
            if (exp < 0) exp = 0; // 最低为0
            
            PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(target.getUniqueId());
            if (stats == null) {
                sender.sendMessage("§c无法加载玩家数据！");
                return true;
            }
            
            stats.setExperience(exp);
            plugin.getArenaManager().saveAndSyncPlayerStats(target.getUniqueId());
            
            sender.sendMessage("§a已将 " + target.getName() + " 的经验值设置为 " + exp);
            target.sendMessage("§a你的经验值已被设置为 " + exp);
        } catch (NumberFormatException e) {
            sender.sendMessage("§c无效的经验值！");
        }
        
        return true;
    }
    
    private boolean handleAddExp(CommandSender sender, String[] args) {
        if (!sender.hasPermission("murdermystery.admin.addexp")) {
            sender.sendMessage("§c你没有权限执行此命令！");
            return true;
        }
        
        if (args.length < 3) {
            sender.sendMessage("§c用法: /mm addexp <玩家> <经验值>");
            return true;
        }
        
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("§c玩家不在线！");
            return true;
        }
        
        try {
            int amount = Integer.parseInt(args[2]);
            
            PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(target.getUniqueId());
            if (stats == null) {
                sender.sendMessage("§c无法加载玩家数据！");
                return true;
            }
            
            int newExp = Math.max(0, stats.getExperience() + amount); // 最低为0
            stats.setExperience(newExp);
            plugin.getArenaManager().saveAndSyncPlayerStats(target.getUniqueId());
            
            sender.sendMessage("§a已为 " + target.getName() + " 增加 " + amount + " 经验值（当前: " + newExp + "）");
            target.sendMessage("§a你获得了 " + amount + " 经验值（当前: " + newExp + "）");
        } catch (NumberFormatException e) {
            sender.sendMessage("§c无效的经验值！");
        }
        
        return true;
    }
    
    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§6=== MurderMystery 命令帮助 ===");
        sender.sendMessage("§e/mm reload §7- 重新加载配置");
        sender.sendMessage("§e/mm info §7- 查看插件信息");
        sender.sendMessage("§e/mm setup §7- 设置竞技场");
        sender.sendMessage("§e/mmjoin [竞技场] §7- 加入游戏");
        sender.sendMessage("§e/mmleave §7- 离开游戏");
        sender.sendMessage("§e/mmstats [玩家] §7- 查看统计");
        
        if (sender.hasPermission("murdermystery.admin")) {
            sender.sendMessage("§c=== 管理员命令 ===");
            sender.sendMessage("§e/mm setcoins <玩家> <数量> §7- 设置玩家硬币");
            sender.sendMessage("§e/mm addcoins <玩家> <数量> §7- 增加玩家硬币");
            sender.sendMessage("§e/mm setlevel <玩家> <等级> §7- 设置玩家等级");
            sender.sendMessage("§e/mm addlevel <玩家> <等级> §7- 增加玩家等级");
            sender.sendMessage("§e/mm setexp <玩家> <经验> §7- 设置玩家经验");
            sender.sendMessage("§e/mm addexp <玩家> <经验> §7- 增加玩家经验");
        }
    }
}
