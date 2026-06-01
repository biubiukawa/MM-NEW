package com.minecraft.murdermystery.integration;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.GamePlayer;
import com.minecraft.murdermystery.database.PlayerStats;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * PlaceholderAPI 集成
 * 
 * 提供 %mm_*% 格式的占位符支持
 * 详细占位符列表请查看 messages.yml 文件顶部的注释说明
 */

public class PlaceholderAPIIntegration extends PlaceholderExpansion {
    
    private final MurderMysteryPlugin plugin;
    
    public PlaceholderAPIIntegration(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public @NotNull String getIdentifier() {
        return "mm";
    }
    
    @Override
    public @NotNull String getAuthor() {
        return plugin.getDescription().getAuthors().toString();
    }
    
    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }
    
    @Override
    public boolean persist() {
        return true;
    }
    
    @Override
    public String onPlaceholderRequest(Player player, @NotNull String params) {
        if (player == null) {
            return "";
        }
        
        GamePlayer gamePlayer = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        
        switch (params.toLowerCase()) {
            case "state":
                return gamePlayer != null && gamePlayer.isInArena() ? 
                        gamePlayer.getArena().getState().getDisplayName() : "不在游戏中";
                
            case "arena":
                return gamePlayer != null && gamePlayer.isInArena() ? 
                        gamePlayer.getArena().getMapName() : "无";
                
            case "role":
                return gamePlayer != null ? gamePlayer.getRole().getColoredName() : "无";
                
            case "kills":
                return gamePlayer != null ? String.valueOf(gamePlayer.getKills()) : "0";
                
            case "deaths":
                return gamePlayer != null ? String.valueOf(gamePlayer.getDeaths()) : "0";
                
            case "gold":
                return gamePlayer != null ? String.valueOf(gamePlayer.getGoldIngots()) : "0";
                
            case "alive":
                return gamePlayer != null ? (gamePlayer.isAlive() ? "存活" : "死亡") : "无";
                
            case "arrows":
                return gamePlayer != null ? String.valueOf(gamePlayer.getArrows()) : "0";
                
            case "score":
                return gamePlayer != null ? String.valueOf(gamePlayer.calculateScore()) : "0";
                
            case "gold_collected":
                return gamePlayer != null ? String.valueOf(gamePlayer.getGoldCollected()) : "0";
                
            case "survival": {
                if (gamePlayer == null) return "0";
                long elapsed = gamePlayer.isAlive()
                        ? (System.currentTimeMillis() - gamePlayer.getJoinTime()) / 1000
                        : gamePlayer.getSurvivalTime() / 1000;
                return String.valueOf(elapsed);
            }
                
            case "players":
                return gamePlayer != null && gamePlayer.isInArena() ?
                        String.valueOf(gamePlayer.getArena().getPlayerCount()) : "0";
                
            case "players_alive":
                return gamePlayer != null && gamePlayer.isInArena() ?
                        String.valueOf(gamePlayer.getArena().getAlivePlayerCount()) : "0";
                
            case "bow_dropped":
                return gamePlayer != null && gamePlayer.isInArena() ?
                        (gamePlayer.getArena().isDetectiveBowDropped() ? "是" : "否") : "否";
                
            case "countdown":
                if (gamePlayer != null && gamePlayer.isInArena()) {
                    int cd = gamePlayer.getArena().getCurrentCountdown();
                    return cd > 0 ? String.valueOf(cd) : "游戏中";
                }
                return "无";
                
            case "total_online":
                // Total players in all arenas
                int totalOnline = plugin.getArenaManager().getArenas().stream()
                    .mapToInt(arena -> arena.getPlayerCount())
                    .sum();
                return String.valueOf(totalOnline);
        }
        
        if (params.startsWith("stats_")) {
            String statType = params.substring(6);
            PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(player.getUniqueId());
            
            if (stats == null) {
                return "加载中...";
            }
            
            switch (statType.toLowerCase()) {
                case "games":
                    return String.valueOf(stats.getTotalGames());
                case "wins":
                    return String.valueOf(stats.getTotalWins());
                case "kills":
                    return String.valueOf(stats.getTotalKills());
                case "deaths":
                    return String.valueOf(stats.getTotalDeaths());
                case "winrate":
                    return String.format("%.1f%%", stats.getWinRate());
                case "kd":
                    return String.format("%.2f", stats.getKDRatio());
                case "level":
                    return String.valueOf(stats.getLevel());
                case "exp":
                    return String.valueOf(stats.getExperience());
                case "exp_next":
                    return String.valueOf(stats.getExperienceForNextLevel());
                case "gold":
                    return String.valueOf(stats.getTotalGold());
                case "longest_survival":
                    return String.valueOf(stats.getLongestSurvival() / 1000);
                case "murderer_games":
                    return String.valueOf(stats.getMurdererGames());
                case "murderer_wins":
                    return String.valueOf(stats.getMurdererWins());
                case "detective_games":
                    return String.valueOf(stats.getDetectiveGames());
                case "detective_wins":
                    return String.valueOf(stats.getDetectiveWins());
                case "innocent_games":
                    return String.valueOf(stats.getInnocentGames());
                case "innocent_wins":
                    return String.valueOf(stats.getInnocentWins());
                case "coins":
                    return String.valueOf(stats.getCoins());
                case "knives_owned":
                    return String.valueOf(stats.getUnlockedKnives().size());
                case "death_words_owned":
                    return String.valueOf(stats.getUnlockedDeathWords().size());
                case "selected_knife":
                    return stats.getSelectedKnife();
                case "selected_death_word":
                    return String.valueOf(stats.getSelectedDeathWord());
            }
        }
        
        return null;
    }
}
