package com.minecraft.murdermystery.database;

import lombok.Data;

import java.util.UUID;

@Data
public class PlayerStats {
    
    private final UUID uuid;
    private String name;
    
    private int totalGames;
    private int totalWins;
    private int totalKills;
    private int totalDeaths;
    private int totalGold;
    
    private int murdererGames;
    private int murdererWins;
    private int detectiveGames;
    private int detectiveWins;
    private int innocentGames;
    private int innocentWins;
    
    // Hypixel-style chance weights
    private int murdererChanceWeight = 1;
    private int detectiveChanceWeight = 1;
    
    // Death Words Shop
    private int coins = 0;
    private java.util.Set<Integer> unlockedDeathWords = new java.util.HashSet<>();
    private int selectedDeathWord = 0; // 0 means default
    
    // Knife Shop
    private java.util.Set<String> unlockedKnives = new java.util.HashSet<>();
    private String selectedKnife = "IRON_SWORD"; // Default knife
    
    private long longestSurvival;
    private int level;
    private int experience;
    
    // Flag to track if this object was successfully loaded from DB or is a fallback
    private boolean loadedSuccess = true;
    
    public PlayerStats(UUID uuid) {
        this.uuid = uuid;
        this.level = 1;
    }
    
    public double getWinRate() {
        if (totalGames == 0) return 0.0;
        return (double) totalWins / totalGames * 100;
    }
    
    public double getKDRatio() {
        if (totalDeaths == 0) return totalKills;
        return (double) totalKills / totalDeaths;
    }
    
    public int getExperienceForNextLevel() {
        return level * 1000;
    }
    
    public void addExperience(int exp) {
        this.experience += exp;
        while (this.experience >= getExperienceForNextLevel()) {
            this.experience -= getExperienceForNextLevel();
            this.level++;
        }
    }
    
    public int getTotalAccumulatedExperience() {
        int total = 0;
        for (int i = 1; i < level; i++) {
            total += i * 1000;
        }
        total += experience;
        return total;
    }
}
