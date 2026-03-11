package com.minecraft.murdermystery.reward;

import lombok.Getter;
import java.util.ArrayList;
import java.util.List;

@Getter
public class RewardSummary {
    
    private int totalExperience = 0;
    private int totalCoins = 0;
    private final List<RewardEntry> entries = new ArrayList<>();
    
    public void addReward(String description, int experience, int coins) {
        totalExperience += experience;
        totalCoins += coins;
        entries.add(new RewardEntry(description, experience, coins));
    }
    
    public void addExperience(String description, int experience) {
        addReward(description, experience, 0);
    }
    
    public void addCoins(String description, int coins) {
        addReward(description, 0, coins);
    }
    
    public boolean hasRewards() {
        return !entries.isEmpty();
    }
    
    @Getter
    public static class RewardEntry {
        private final String description;
        private final int experience;
        private final int coins;
        
        public RewardEntry(String description, int experience, int coins) {
            this.description = description;
            this.experience = experience;
            this.coins = coins;
        }
        
        public boolean hasExperience() {
            return experience != 0;
        }
        
        public boolean hasCoins() {
            return coins != 0;
        }
    }
}
