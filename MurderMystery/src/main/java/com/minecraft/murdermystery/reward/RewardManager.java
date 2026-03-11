package com.minecraft.murdermystery.reward;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.GamePlayer;
import com.minecraft.murdermystery.arena.Role;
import org.bukkit.ChatColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class RewardManager {
    
    private final MurderMysteryPlugin plugin;
    private FileConfiguration rewardsConfig;
    private final Map<UUID, RewardSummary> playerRewards = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> killStreaks = new ConcurrentHashMap<>();
    private final Map<String, UUID> firstBloodTracker = new ConcurrentHashMap<>();
    
    public RewardManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
        loadConfig();
    }
    
    public void loadConfig() {
        rewardsConfig = plugin.getConfigManager().getRewardsConfig();
    }
    
    /**
     * 开始新游戏时初始化玩家奖励记录
     */
    public void initializePlayer(UUID uuid) {
        playerRewards.put(uuid, new RewardSummary());
        killStreaks.put(uuid, 0);
    }
    
    /**
     * 清理玩家奖励记录
     */
    public void clearPlayer(UUID uuid) {
        playerRewards.remove(uuid);
        killStreaks.remove(uuid);
    }
    
    /**
     * 清理竞技场的首杀记录
     */
    public void clearArenaTracking(String arenaId) {
        firstBloodTracker.remove(arenaId);
    }
    
    /**
     * 获取玩家的奖励汇总
     */
    public RewardSummary getRewardSummary(UUID uuid) {
        return playerRewards.getOrDefault(uuid, new RewardSummary());
    }
    
    /**
     * 奖励击杀
     */
    public void rewardKill(Player player, GamePlayer gp, String arenaId, boolean isTeamKill) {
        if (isTeamKill && rewardsConfig.getBoolean("Penalties.Enabled", true)) {
            // 惩罚误杀队友
            int expPenalty = rewardsConfig.getInt("Penalties.TeamKill.Experience", -30);
            int coinsPenalty = rewardsConfig.getInt("Penalties.TeamKill.Coins", -10);
            String desc = rewardsConfig.getString("Penalties.TeamKill.Description", "误杀队友");
            
            addReward(player.getUniqueId(), desc, expPenalty, coinsPenalty, true);
            return;
        }
        
        RewardSummary summary = playerRewards.get(player.getUniqueId());
        if (summary == null) return;
        
        // 基础击杀奖励
        int killExp = rewardsConfig.getInt("Combat.Kill.Experience", 50);
        int killCoins = rewardsConfig.getInt("Combat.Kill.Coins", 10);
        String killDesc = rewardsConfig.getString("Combat.Kill.Description", "击杀");
        
        addReward(player.getUniqueId(), killDesc, killExp, killCoins, true);
        
        // 首杀奖励
        if (!firstBloodTracker.containsKey(arenaId)) {
            firstBloodTracker.put(arenaId, player.getUniqueId());
            int fbExp = rewardsConfig.getInt("Combat.FirstBlood.Experience", 30);
            int fbCoins = rewardsConfig.getInt("Combat.FirstBlood.Coins", 15);
            String fbDesc = rewardsConfig.getString("Combat.FirstBlood.Description", "首杀");
            
            addReward(player.getUniqueId(), fbDesc, fbExp, fbCoins, true);
        }
        
        // 连杀奖励
        if (rewardsConfig.getBoolean("Combat.KillingSpree.Enabled", true)) {
            int currentStreak = killStreaks.getOrDefault(player.getUniqueId(), 0) + 1;
            killStreaks.put(player.getUniqueId(), currentStreak);
            
            ConfigurationSection streaks = rewardsConfig.getConfigurationSection("Combat.KillingSpree.Streaks");
            if (streaks != null && streaks.contains(String.valueOf(currentStreak))) {
                String path = "Combat.KillingSpree.Streaks." + currentStreak;
                int spreeExp = rewardsConfig.getInt(path + ".Experience", 0);
                int spreeCoins = rewardsConfig.getInt(path + ".Coins", 0);
                String spreeDesc = rewardsConfig.getString(path + ".Description", "连杀");
                
                addReward(player.getUniqueId(), spreeDesc, spreeExp, spreeCoins, true);
            }
        }
    }
    
    /**
     * 重置连杀记录（玩家死亡时）
     */
    public void resetKillStreak(UUID uuid) {
        killStreaks.put(uuid, 0);
    }
    
    /**
     * 奖励金锭收集
     */
    public void rewardGoldPickup(Player player, int totalGold) {
        // 单个金锭奖励
        int goldExp = rewardsConfig.getInt("Gold.PerGold.Experience", 5);
        int goldCoins = rewardsConfig.getInt("Gold.PerGold.Coins", 2);
        String goldDesc = rewardsConfig.getString("Gold.PerGold.Description", "收集金锭");
        
        addReward(player.getUniqueId(), goldDesc, goldExp, goldCoins, true);
        
        // 里程碑奖励
        if (rewardsConfig.getBoolean("Gold.Milestones.Enabled", true)) {
            ConfigurationSection milestones = rewardsConfig.getConfigurationSection("Gold.Milestones.Thresholds");
            if (milestones != null && milestones.contains(String.valueOf(totalGold))) {
                String path = "Gold.Milestones.Thresholds." + totalGold;
                int msExp = rewardsConfig.getInt(path + ".Experience", 0);
                int msCoins = rewardsConfig.getInt(path + ".Coins", 0);
                String msDesc = rewardsConfig.getString(path + ".Description", "金锭里程碑");
                
                addReward(player.getUniqueId(), msDesc, msExp, msCoins, true);
            }
        }
    }
    
    /**
     * 奖励存活时间
     */
    public void rewardSurvival(Player player, long survivalSeconds) {
        int minutes = (int) (survivalSeconds / 60);
        if (minutes > 0) {
            int expPerMin = rewardsConfig.getInt("Survival.PerMinute.Experience", 10);
            int coinsPerMin = rewardsConfig.getInt("Survival.PerMinute.Coins", 3);
            String desc = rewardsConfig.getString("Survival.PerMinute.Description", "存活");
            
            addReward(player.getUniqueId(), desc + " " + minutes + "分钟", 
                     expPerMin * minutes, coinsPerMin * minutes, false);
        }
    }
    
    /**
     * 奖励存活到最后
     */
    public void rewardSurviveToEnd(Player player) {
        int exp = rewardsConfig.getInt("Survival.SurviveToEnd.Experience", 50);
        int coins = rewardsConfig.getInt("Survival.SurviveToEnd.Coins", 20);
        String desc = rewardsConfig.getString("Survival.SurviveToEnd.Description", "存活到最后");
        
        addReward(player.getUniqueId(), desc, exp, coins, false);
    }
    
    /**
     * 奖励游戏结果
     */
    public void rewardGameResult(Player player, boolean won, boolean isDraw, Role role) {
        String resultType = isDraw ? "Draw" : (won ? "Win" : "Loss");
        String basePath = "GameResult." + resultType;
        
        int baseExp = rewardsConfig.getInt(basePath + ".Experience", 0);
        int baseCoins = rewardsConfig.getInt(basePath + ".Coins", 0);
        
        // 应用角色倍率
        if (won && rewardsConfig.contains(basePath + ".RoleMultipliers." + role.name())) {
            double multiplier = rewardsConfig.getDouble(basePath + ".RoleMultipliers." + role.name(), 1.0);
            baseExp = (int) (baseExp * multiplier);
            baseCoins = (int) (baseCoins * multiplier);
        }
        
        String desc = won ? "胜利" : (isDraw ? "平局" : "失败");
        addReward(player.getUniqueId(), desc, baseExp, baseCoins, false);
    }
    
    /**
     * 特殊事件奖励
     */
    public void rewardSpecialEvent(Player player, String eventKey) {
        String path = "Special." + eventKey;
        if (rewardsConfig.contains(path)) {
            int exp = rewardsConfig.getInt(path + ".Experience", 0);
            int coins = rewardsConfig.getInt(path + ".Coins", 0);
            String desc = rewardsConfig.getString(path + ".Description", eventKey);
            
            addReward(player.getUniqueId(), desc, exp, coins, true);
        }
    }
    
    /**
     * 角色特定奖励
     */
    public void rewardRoleSpecific(Player player, Role role, String eventKey, Map<String, Object> conditions) {
        String path = "RoleSpecific." + role.name() + "." + eventKey;
        if (!rewardsConfig.contains(path)) return;
        
        // 检查条件
        ConfigurationSection section = rewardsConfig.getConfigurationSection(path);
        if (section != null && conditions != null) {
            for (String key : section.getKeys(false)) {
                if (key.equals("Experience") || key.equals("Coins") || key.equals("Description")) continue;
                
                Object required = section.get(key);
                Object actual = conditions.get(key);
                
                if (required instanceof Number && actual instanceof Number) {
                    if (key.startsWith("Min") && ((Number) actual).doubleValue() < ((Number) required).doubleValue()) {
                        return;
                    }
                    if (key.startsWith("Max") && ((Number) actual).doubleValue() > ((Number) required).doubleValue()) {
                        return;
                    }
                }
            }
        }
        
        int exp = rewardsConfig.getInt(path + ".Experience", 0);
        int coins = rewardsConfig.getInt(path + ".Coins", 0);
        String desc = rewardsConfig.getString(path + ".Description", eventKey);
        
        addReward(player.getUniqueId(), desc, exp, coins, false);
    }
    
    /**
     * 添加奖励到玩家记录
     */
    private void addReward(UUID uuid, String description, int experience, int coins, boolean showInstant) {
        RewardSummary summary = playerRewards.get(uuid);
        if (summary == null) return;
        
        summary.addReward(description, experience, coins);
        
        // 实时显示奖励
        if (showInstant && rewardsConfig.getBoolean("Display.ShowInstantRewards", true)) {
            Player player = plugin.getServer().getPlayer(uuid);
            if (player != null && player.isOnline()) {
                sendInstantReward(player, description, experience, coins);
            }
        }
    }
    
    /**
     * 发送即时奖励消息
     */
    private void sendInstantReward(Player player, String description, int experience, int coins) {
        String prefix = ChatColor.translateAlternateColorCodes('&', 
            rewardsConfig.getString("Display.Format.Prefix", "&6[奖励] "));
        String expColor = ChatColor.translateAlternateColorCodes('&',
            rewardsConfig.getString("Display.Format.ExperienceColor", "&b"));
        String coinColor = ChatColor.translateAlternateColorCodes('&',
            rewardsConfig.getString("Display.Format.CoinsColor", "&e"));
        String posColor = ChatColor.translateAlternateColorCodes('&',
            rewardsConfig.getString("Display.Format.PositiveColor", "&a"));
        String negColor = ChatColor.translateAlternateColorCodes('&',
            rewardsConfig.getString("Display.Format.NegativeColor", "&c"));
        
        StringBuilder msg = new StringBuilder(prefix);
        msg.append("&7").append(description).append(" ");
        
        if (experience != 0) {
            String color = experience > 0 ? posColor : negColor;
            msg.append(color).append(experience > 0 ? "+" : "").append(experience)
               .append(expColor).append("经验 ");
        }
        
        if (coins != 0) {
            String color = coins > 0 ? posColor : negColor;
            msg.append(color).append(coins > 0 ? "+" : "").append(coins)
               .append(coinColor).append("硬币");
        }
        
        player.sendMessage(ChatColor.translateAlternateColorCodes('&', msg.toString()));
    }
}
