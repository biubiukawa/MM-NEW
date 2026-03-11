package com.minecraft.murdermystery.database;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.GamePlayer;
import com.minecraft.murdermystery.utils.Logger;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public class DatabaseManager {
    
    private final MurderMysteryPlugin plugin;
    private HikariDataSource dataSource;
    private boolean connected;
    
    public DatabaseManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    public boolean connect() {
        try {
            String type = plugin.getConfigManager().getMainConfig().getString("Database.Type", "mysql");
            
            if (type.equalsIgnoreCase("none") || type.equalsIgnoreCase("disabled")) {
                Logger.warning("Database is disabled in config!");
                return false;
            }
            
            HikariConfig config = new HikariConfig();
            
            String host = plugin.getConfigManager().getMainConfig().getString("Database.Host", "localhost");
            int port = plugin.getConfigManager().getMainConfig().getInt("Database.Port", 3306);
            String database = plugin.getConfigManager().getMainConfig().getString("Database.Database", "murdermystery");
            String username = plugin.getConfigManager().getMainConfig().getString("Database.Username", "root");
            String password = plugin.getConfigManager().getMainConfig().getString("Database.Password", "");
            
            String jdbcUrl = String.format("jdbc:mysql://%s:%d/%s?useSSL=true&requireSSL=false&serverTimezone=UTC", 
                    host, port, database);
            
            config.setJdbcUrl(jdbcUrl);
            config.setUsername(username);
            config.setPassword(password);
            config.setMaximumPoolSize(10);
            config.setMinimumIdle(2);
            config.setConnectionTimeout(30000);
            config.setIdleTimeout(600000);
            config.setMaxLifetime(1800000);
            
            dataSource = new HikariDataSource(config);
            
            createTables();
            
            connected = true;
            Logger.success("Database connected successfully!");
            return true;
        } catch (Exception e) {
            Logger.error("Failed to connect to database: " + e.getMessage());
            e.printStackTrace();
            connected = false;
            return false;
        }
    }
    
    private void createTables() throws SQLException {
        try (Connection conn = dataSource.getConnection()) {
            Statement stmt = conn.createStatement();
            
            stmt.execute("CREATE TABLE IF NOT EXISTS mm_players (" +
                    "uuid VARCHAR(36) PRIMARY KEY," +
                    "name VARCHAR(16) NOT NULL," +
                    "total_games INT DEFAULT 0," +
                    "total_wins INT DEFAULT 0," +
                    "total_kills INT DEFAULT 0," +
                    "total_deaths INT DEFAULT 0," +
                    "total_gold INT DEFAULT 0," +
                    "murderer_games INT DEFAULT 0," +
                    "murderer_wins INT DEFAULT 0," +
                    "detective_games INT DEFAULT 0," +
                    "detective_wins INT DEFAULT 0," +
                    "innocent_games INT DEFAULT 0," +
                    "innocent_wins INT DEFAULT 0," +
                    "murderer_chance_weight INT DEFAULT 1," +
                    "detective_chance_weight INT DEFAULT 1," +
                    "coins INT DEFAULT 0," +
                    "unlocked_death_words TEXT," +
                    "selected_death_word INT DEFAULT 0," +
                    "longest_survival BIGINT DEFAULT 0," +
                    "level INT DEFAULT 1," +
                    "experience INT DEFAULT 0," +
                    "last_played BIGINT DEFAULT 0," +
                    "created_at BIGINT DEFAULT 0" +
                    ")");
            
            // Add chance weight columns if they don't exist
            try {
                stmt.execute("ALTER TABLE mm_players ADD COLUMN murderer_chance_weight INT DEFAULT 1");
            } catch (SQLException ignore) {
                // Column likely already exists
            }
            try {
                stmt.execute("ALTER TABLE mm_players ADD COLUMN detective_chance_weight INT DEFAULT 1");
            } catch (SQLException ignore) {
                // Column likely already exists
            }
            
            // Add coins column if it doesn't exist
            try {
                stmt.execute("ALTER TABLE mm_players ADD COLUMN coins INT DEFAULT 0");
            } catch (SQLException ignore) {
                // Column likely already exists
            }
            try {
                stmt.execute("ALTER TABLE mm_players ADD COLUMN unlocked_death_words TEXT");
            } catch (SQLException ignore) {
            }
            try {
                stmt.execute("ALTER TABLE mm_players ADD COLUMN selected_death_word INT DEFAULT 0");
            } catch (SQLException ignore) {
            }
            
            // Add knife columns if they don't exist
            try {
                stmt.execute("ALTER TABLE mm_players ADD COLUMN unlocked_knives TEXT");
            } catch (SQLException ignore) {
            }
            try {
                stmt.execute("ALTER TABLE mm_players ADD COLUMN selected_knife VARCHAR(32) DEFAULT 'IRON_SWORD'");
            } catch (SQLException ignore) {
            }

            stmt.execute("CREATE TABLE IF NOT EXISTS mm_achievements (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY," +
                    "uuid VARCHAR(36) NOT NULL," +
                    "achievement VARCHAR(64) NOT NULL," +
                    "unlocked_at BIGINT NOT NULL," +
                    "UNIQUE KEY unique_achievement (uuid, achievement)," +
                    "FOREIGN KEY (uuid) REFERENCES mm_players(uuid) ON DELETE CASCADE" +
                    ")");
            
            stmt.execute("CREATE TABLE IF NOT EXISTS mm_game_history (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY," +
                    "uuid VARCHAR(36) NOT NULL," +
                    "arena_id VARCHAR(64) NOT NULL," +
                    "role VARCHAR(16) NOT NULL," +
                    "won BOOLEAN NOT NULL," +
                    "kills INT DEFAULT 0," +
                    "deaths INT DEFAULT 0," +
                    "gold_collected INT DEFAULT 0," +
                    "survival_time BIGINT DEFAULT 0," +
                    "score INT DEFAULT 0," +
                    "played_at BIGINT NOT NULL," +
                    "FOREIGN KEY (uuid) REFERENCES mm_players(uuid) ON DELETE CASCADE" +
                    ")");
            
            Logger.info("Database tables created/verified!");
        }
    }
    
    public void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            connected = false;
        }
    }
    
    public CompletableFuture<PlayerStats> loadPlayerStats(UUID uuid) {
        return CompletableFuture.supplyAsync(() -> {
            if (!connected) return new PlayerStats(uuid);
            
            try (Connection conn = dataSource.getConnection()) {
                PreparedStatement stmt = conn.prepareStatement(
                        "SELECT * FROM mm_players WHERE uuid = ?");
                stmt.setString(1, uuid.toString());
                
                ResultSet rs = stmt.executeQuery();
                if (rs.next()) {
                    PlayerStats stats = new PlayerStats(uuid);
                    stats.setName(rs.getString("name"));
                    stats.setTotalGames(rs.getInt("total_games"));
                    stats.setTotalWins(rs.getInt("total_wins"));
                    stats.setTotalKills(rs.getInt("total_kills"));
                    stats.setTotalDeaths(rs.getInt("total_deaths"));
                    stats.setTotalGold(rs.getInt("total_gold"));
                    stats.setMurdererGames(rs.getInt("murderer_games"));
                    stats.setMurdererWins(rs.getInt("murderer_wins"));
                    stats.setDetectiveGames(rs.getInt("detective_games"));
                    stats.setDetectiveWins(rs.getInt("detective_wins"));
                    stats.setInnocentGames(rs.getInt("innocent_games"));
                    stats.setInnocentWins(rs.getInt("innocent_wins"));
                    
                    try {
                        stats.setMurdererChanceWeight(rs.getInt("murderer_chance_weight"));
                        stats.setDetectiveChanceWeight(rs.getInt("detective_chance_weight"));
                    } catch (SQLException ignore) {
                        // Ignore if columns don't exist yet
                    }
                    
                    try {
                        int coins = rs.getInt("coins");
                        // 修正负数金币为0
                        if (coins < 0) {
                            coins = 0;
                            Logger.warning("Player " + uuid + " had negative coins (" + rs.getInt("coins") + "), corrected to 0");
                        }
                        stats.setCoins(coins);
                    } catch (SQLException ignore) {}
                    
                    try {
                        String unlockedWordsStr = rs.getString("unlocked_death_words");
                        if (unlockedWordsStr != null && !unlockedWordsStr.isEmpty()) {
                            java.util.Set<Integer> unlocked = new java.util.HashSet<>();
                            for (String id : unlockedWordsStr.split(",")) {
                                try { unlocked.add(Integer.parseInt(id)); } catch (NumberFormatException ignored) {}
                            }
                            stats.setUnlockedDeathWords(unlocked);
                        }
                    } catch (SQLException ignore) {}
                    
                    try {
                        stats.setSelectedDeathWord(rs.getInt("selected_death_word"));
                    } catch (SQLException ignore) {}
                    
                    try {
                        String unlockedKnivesStr = rs.getString("unlocked_knives");
                        if (unlockedKnivesStr != null && !unlockedKnivesStr.isEmpty()) {
                            java.util.Set<String> unlocked = new java.util.HashSet<>();
                            for (String id : unlockedKnivesStr.split(",")) {
                                if (!id.trim().isEmpty()) unlocked.add(id.trim());
                            }
                            stats.setUnlockedKnives(unlocked);
                        }
                    } catch (SQLException ignore) {}
                    
                    try {
                        String selectedKnife = rs.getString("selected_knife");
                        if (selectedKnife != null && !selectedKnife.isEmpty()) {
                            stats.setSelectedKnife(selectedKnife);
                        }
                    } catch (SQLException ignore) {}
                    
                    stats.setLongestSurvival(rs.getLong("longest_survival"));
                    stats.setLevel(rs.getInt("level"));
                    stats.setExperience(rs.getInt("experience"));
                    return stats;
                } else {
                    // 玩家不在数据库中，创建新记录并设置名字
                    PlayerStats stats = new PlayerStats(uuid);
                    org.bukkit.entity.Player player = org.bukkit.Bukkit.getPlayer(uuid);
                    if (player != null && player.isOnline()) {
                        stats.setName(player.getName());
                    } else {
                        // 如果玩家不在线，尝试从离线玩家获取名字
                        try {
                            org.bukkit.OfflinePlayer offlinePlayer = org.bukkit.Bukkit.getOfflinePlayer(uuid);
                            if (offlinePlayer.getName() != null) {
                                stats.setName(offlinePlayer.getName());
                            }
                        } catch (Exception ignored) {
                        }
                    }
                    return stats;
                }
            } catch (SQLException e) {
                Logger.error("Failed to load player stats: " + e.getMessage());
                PlayerStats stats = new PlayerStats(uuid);
                stats.setLoadedSuccess(false);
                // 尝试设置名字
                org.bukkit.entity.Player player = org.bukkit.Bukkit.getPlayer(uuid);
                if (player != null && player.isOnline()) {
                    stats.setName(player.getName());
                }
                return stats;
            }
        });
    }
    
    public CompletableFuture<Void> savePlayerStats(PlayerStats stats) {
        return savePlayerStatsWithRetry(stats, 3);
    }
    
    private CompletableFuture<Void> savePlayerStatsWithRetry(PlayerStats stats, int maxRetries) {
        return CompletableFuture.runAsync(() -> {
            if (!connected) return;
            
            if (!stats.isLoadedSuccess()) {
                Logger.warning("Skipping save for " + stats.getName() + " because stats failed to load previously.");
                return;
            }
            
            int attempts = 0;
            SQLException lastException = null;
            
            while (attempts < maxRetries) {
                try (Connection conn = dataSource.getConnection()) {
                    PreparedStatement stmt = conn.prepareStatement(
                            "INSERT INTO mm_players (uuid, name, total_games, total_wins, total_kills, " +
                            "total_deaths, total_gold, murderer_games, murderer_wins, detective_games, " +
                            "detective_wins, innocent_games, innocent_wins, murderer_chance_weight, detective_chance_weight, coins, unlocked_death_words, selected_death_word, unlocked_knives, selected_knife, longest_survival, level, " +
                            "experience, last_played, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                            "ON DUPLICATE KEY UPDATE name=?, total_games=?, total_wins=?, total_kills=?, " +
                            "total_deaths=?, total_gold=?, murderer_games=?, murderer_wins=?, detective_games=?, " +
                            "detective_wins=?, innocent_games=?, innocent_wins=?, murderer_chance_weight=?, detective_chance_weight=?, coins=?, unlocked_death_words=?, selected_death_word=?, unlocked_knives=?, selected_knife=?, longest_survival=?, level=?, " +
                            "experience=?, last_played=?");
                    
                    stmt.setString(1, stats.getUuid().toString());
                    stmt.setString(2, stats.getName());
                    stmt.setInt(3, stats.getTotalGames());
                    stmt.setInt(4, stats.getTotalWins());
                    stmt.setInt(5, stats.getTotalKills());
                    stmt.setInt(6, stats.getTotalDeaths());
                    stmt.setInt(7, stats.getTotalGold());
                    stmt.setInt(8, stats.getMurdererGames());
                    stmt.setInt(9, stats.getMurdererWins());
                    stmt.setInt(10, stats.getDetectiveGames());
                    stmt.setInt(11, stats.getDetectiveWins());
                    stmt.setInt(12, stats.getInnocentGames());
                    stmt.setInt(13, stats.getInnocentWins());
                    stmt.setInt(14, stats.getMurdererChanceWeight());
                    stmt.setInt(15, stats.getDetectiveChanceWeight());
                    stmt.setInt(16, stats.getCoins());
                    
                    String unlockedWordsStr = stats.getUnlockedDeathWords().isEmpty() ? "" : 
                        stats.getUnlockedDeathWords().stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
                    stmt.setString(17, unlockedWordsStr);
                    stmt.setInt(18, stats.getSelectedDeathWord());
                    
                    String unlockedKnivesStr = stats.getUnlockedKnives().isEmpty() ? "" :
                        String.join(",", stats.getUnlockedKnives());
                    stmt.setString(19, unlockedKnivesStr);
                    stmt.setString(20, stats.getSelectedKnife());
                    
                    stmt.setLong(21, stats.getLongestSurvival());
                    stmt.setInt(22, stats.getLevel());
                    stmt.setInt(23, stats.getExperience());
                    long now = System.currentTimeMillis();
                    stmt.setLong(24, now);
                    stmt.setLong(25, now); // created_at
                    
                    stmt.setString(26, stats.getName());
                    stmt.setInt(27, stats.getTotalGames());
                    stmt.setInt(28, stats.getTotalWins());
                    stmt.setInt(29, stats.getTotalKills());
                    stmt.setInt(30, stats.getTotalDeaths());
                    stmt.setInt(31, stats.getTotalGold());
                    stmt.setInt(32, stats.getMurdererGames());
                    stmt.setInt(33, stats.getMurdererWins());
                    stmt.setInt(34, stats.getDetectiveGames());
                    stmt.setInt(35, stats.getDetectiveWins());
                    stmt.setInt(36, stats.getInnocentGames());
                    stmt.setInt(37, stats.getInnocentWins());
                    stmt.setInt(38, stats.getMurdererChanceWeight());
                    stmt.setInt(39, stats.getDetectiveChanceWeight());
                    stmt.setInt(40, stats.getCoins());
                    stmt.setString(41, unlockedWordsStr);
                    stmt.setInt(42, stats.getSelectedDeathWord());
                    stmt.setString(43, unlockedKnivesStr);
                    stmt.setString(44, stats.getSelectedKnife());
                    stmt.setLong(45, stats.getLongestSurvival());
                    stmt.setInt(46, stats.getLevel());
                    stmt.setInt(47, stats.getExperience());
                    stmt.setLong(48, now);
                    
                    stmt.executeUpdate();
                    Logger.info("Player stats saved successfully for " + stats.getName() + " (UUID: " + stats.getUuid() + ")");
                    Logger.debug("Saved weights - Murderer: " + stats.getMurdererChanceWeight() + ", Detective: " + stats.getDetectiveChanceWeight());
                    return; // 保存成功，直接返回
                } catch (SQLException e) {
                    lastException = e;
                    attempts++;
                    if (attempts < maxRetries) {
                        Logger.warning("Failed to save player stats (attempt " + attempts + "/" + maxRetries + "), retrying...");
                        try {
                            Thread.sleep(100 * attempts); // 递增延迟
                        } catch (InterruptedException ignored) {}
                    }
                }
            }
            
            // 所有重试都失败了
            Logger.error("Failed to save player stats after " + maxRetries + " attempts: " + lastException.getMessage());
            lastException.printStackTrace();
        });
    }
    
    public CompletableFuture<Void> recordGameResult(GamePlayer player, boolean won, String arenaId) {
        return CompletableFuture.runAsync(() -> {
            if (!connected) return;
            
            try (Connection conn = dataSource.getConnection()) {
                PreparedStatement stmt = conn.prepareStatement(
                        "INSERT INTO mm_game_history (uuid, arena_id, role, won, kills, deaths, " +
                        "gold_collected, survival_time, score, played_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
                
                stmt.setString(1, player.getUuid().toString());
                stmt.setString(2, arenaId);
                stmt.setString(3, player.getRole().name());
                stmt.setBoolean(4, won);
                stmt.setInt(5, player.getKills());
                stmt.setInt(6, player.getDeaths());
                stmt.setInt(7, player.getGoldCollected());
                stmt.setLong(8, player.getSurvivalTime());
                stmt.setInt(9, player.calculateScore());
                stmt.setLong(10, System.currentTimeMillis());
                
                stmt.executeUpdate();
            } catch (SQLException e) {
                Logger.error("Failed to record game result: " + e.getMessage());
            }
        });
    }
    
    public boolean isConnected() {
        return connected && dataSource != null && !dataSource.isClosed();
    }
}
