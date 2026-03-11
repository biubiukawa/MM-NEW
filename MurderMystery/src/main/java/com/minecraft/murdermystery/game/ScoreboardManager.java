package com.minecraft.murdermystery.game;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.ArenaState;
import com.minecraft.murdermystery.arena.GamePlayer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * 计分板管理器
 * 
 * 支持内部变量占位符（{} 格式）和PlaceholderAPI占位符（%xxx% 格式）
 * 详细占位符列表请查看 messages.yml 文件顶部的注释说明
 */

public class ScoreboardManager {

    private final MurderMysteryPlugin plugin;
    private final SimpleDateFormat dateFormat;

    public ScoreboardManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
        this.dateFormat = new SimpleDateFormat("yy/MM/dd");
    }

    public void updateScoreboard(Player player, Arena arena) {
        if (arena == null) {
            player.setScoreboard(Bukkit.getScoreboardManager().getNewScoreboard());
            return;
        }

        Scoreboard board = player.getScoreboard();
        boolean isNew = false;
        if (board.equals(Bukkit.getScoreboardManager().getMainScoreboard()) || board.getObjective("mm_board") == null) {
            board = Bukkit.getScoreboardManager().getNewScoreboard();
            isNew = true;
        }

        Objective obj = board.getObjective("mm_board");
        if (obj == null) {
            String title = plugin.getConfigManager().getMessagesConfig().getString("scoreboard.title", "&c&lMURDER MYSTERY");
            obj = board.registerNewObjective("mm_board", "dummy", ChatColor.translateAlternateColorCodes('&', title));
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        }

        // Manage nametag visibility
        Team hideTeam = board.getTeam("mm_hidden");
        if (hideTeam == null) {
            hideTeam = board.registerNewTeam("mm_hidden");
            hideTeam.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
        }
        
        if (arena.getState().isInGame()) {
            for (GamePlayer gpInArena : arena.getPlayers().values()) {
                Player pInArena = Bukkit.getPlayer(gpInArena.getUuid());
                if (pInArena != null && !hideTeam.hasEntry(pInArena.getName())) {
                    hideTeam.addEntry(pInArena.getName());
                }
            }
        } else {
            for (String entry : hideTeam.getEntries()) {
                hideTeam.removeEntry(entry);
            }
        }

        List<String> lines;
        
        switch (arena.getState()) {
            case WAITING:
                lines = plugin.getConfigManager().getMessagesConfig().getStringList("scoreboard.waiting");
                break;
            case STARTING:
                lines = plugin.getConfigManager().getMessagesConfig().getStringList("scoreboard.starting");
                break;
            case IN_GAME:
                lines = plugin.getConfigManager().getMessagesConfig().getStringList("scoreboard.ingame");
                break;
            case ENDING:
                lines = plugin.getConfigManager().getMessagesConfig().getStringList("scoreboard.ending");
                break;
            default:
                player.setScoreboard(Bukkit.getScoreboardManager().getNewScoreboard());
                return;
        }

        // To prevent flickering and duplicate lines, use Teams to update text
        int maxLines = 15;
        int scoreIndex = lines.size();
        
        for (int i = 0; i < maxLines; i++) {
            String entry = ChatColor.values()[i].toString() + ChatColor.RESET;
            Team team = board.getTeam("mm_line_" + i);
            
            if (i < lines.size()) {
                if (team == null) {
                    team = board.registerNewTeam("mm_line_" + i);
                    team.addEntry(entry);
                }
                
                String parsedLine = parseLine(lines.get(i), player, arena);
                
                // Handle pre-1.13 clients with 16-character prefix limit
                // Split line into prefix and suffix for compatibility
                String prefix = "";
                String suffix = "";
                
                if (parsedLine.length() <= 16) {
                    prefix = parsedLine;
                } else {
                    int splitIndex = 16;
                    // 防止颜色代码被从中间切断 (即 § 在第16个字符)
                    if (parsedLine.charAt(15) == '§') {
                        splitIndex = 15;
                    }
                    
                    prefix = parsedLine.substring(0, splitIndex);
                    String lastColors = ChatColor.getLastColors(prefix);
                    suffix = lastColors + parsedLine.substring(splitIndex);
                    
                    // 1.12.2 及以下版本 suffix 也不能超过 16 字符
                    if (suffix.length() > 16) {
                        suffix = suffix.substring(0, 16);
                        // 确保截断后的 suffix 不以 § 结尾
                        if (suffix.endsWith("§")) {
                            suffix = suffix.substring(0, 15);
                        }
                    }
                }
                
                if (!prefix.equals(team.getPrefix())) {
                    team.setPrefix(prefix);
                }
                
                if (!suffix.equals(team.getSuffix())) {
                    team.setSuffix(suffix);
                }
                
                if (obj.getScore(entry).getScore() != scoreIndex) {
                    obj.getScore(entry).setScore(scoreIndex);
                }
                scoreIndex--;
            } else {
                if (team != null) {
                    team.unregister();
                }
                board.resetScores(entry);
            }
        }

        if (isNew) {
            player.setScoreboard(board);
        }
    }

    /**
     * 解析计分板行
     * 1. 替换内部变量占位符（{} 格式）
     * 2. 替换PlaceholderAPI占位符（%xxx% 格式）
     * 3. 转换颜色代码
     */
    private String parseLine(String line, Player player, Arena arena) {
        // 1. 替换内部变量占位符（{} 格式）
        line = line.replace("{arena}", arena.getDisplayName());
        line = line.replace("{map}", arena.getMapName());
        line = line.replace("{players}", String.valueOf(arena.getPlayerCount()));
        line = line.replace("{maxplayers}", String.valueOf(arena.getMaxPlayers()));
        line = line.replace("{countdown}", String.valueOf(Math.max(0, arena.getCurrentCountdown())));
        line = line.replace("{alive}", String.valueOf(arena.getPlayers().values().stream().filter(GamePlayer::isAlive).count()));
        
        if (line.contains("{bow_state}")) {
            String bowState = arena.isDetectiveBowDropped() ? "&c已掉落" : "&a被持有";
            line = line.replace("{bow_state}", bowState);
        }
        
        long remainingSeconds = 0;
        if (arena.getGameStartTime() > 0) {
            long elapsed = (System.currentTimeMillis() - arena.getGameStartTime()) / 1000L;
            remainingSeconds = Math.max(0, arena.getGameTime() - elapsed);
        }
        String timeFormatted = String.format("%02d:%02d", remainingSeconds / 60, remainingSeconds % 60);
        line = line.replace("{time}", timeFormatted);
        
        GamePlayer gp = arena.getPlayers().get(player.getUniqueId());
        if (gp != null && gp.getRole() != null) {
            String roleName = "";
            switch (gp.getRole()) {
                case MURDERER: roleName = "&c杀手"; break;
                case DETECTIVE: roleName = "&b侦探"; break;
                case INNOCENT: roleName = "&a平民"; break;
                case SPECTATOR: roleName = "&7旁观者"; break;
            }
            line = line.replace("{role}", roleName);
            line = line.replace("{gold}", String.valueOf(gp.getGoldIngots()));
            line = line.replace("{kills}", String.valueOf(gp.getKills()));
        } else {
            line = line.replace("{role}", "&7未知");
            line = line.replace("{gold}", "0");
            line = line.replace("{kills}", "0");
        }
        
        // 2. 替换PlaceholderAPI占位符（%% 格式）
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            line = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, line);
        }
        
        // 3. 转换颜色代码
        return ChatColor.translateAlternateColorCodes('&', line);
    }
    
    public void updateTabList(Player player, Arena arena) {
        if (arena == null) {
            player.setPlayerListHeaderFooter("", "");
            return;
        }
        
        String stateStr = arena.getState().name().toLowerCase();
        
        List<String> headerLines = plugin.getConfigManager().getMessagesConfig().getStringList("tablist." + stateStr + ".header");
        List<String> footerLines = plugin.getConfigManager().getMessagesConfig().getStringList("tablist." + stateStr + ".footer");
        
        if (headerLines == null || headerLines.isEmpty() || footerLines == null || footerLines.isEmpty()) {
            return;
        }
        
        StringBuilder header = new StringBuilder();
        for (int i = 0; i < headerLines.size(); i++) {
            header.append(parseLine(headerLines.get(i), player, arena));
            if (i < headerLines.size() - 1) header.append("\n");
        }
        
        StringBuilder footer = new StringBuilder();
        for (int i = 0; i < footerLines.size(); i++) {
            footer.append(parseLine(footerLines.get(i), player, arena));
            if (i < footerLines.size() - 1) footer.append("\n");
        }
        
        player.setPlayerListHeaderFooter(header.toString(), footer.toString());
    }
}
