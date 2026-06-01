package com.minecraft.murdermystery.arena;

import lombok.Getter;
import lombok.Setter;
import org.bukkit.entity.Player;

import java.util.*;

@Getter
@Setter
public class GamePlayer {
    
    private final UUID uuid;
    private final String name;
    private Arena arena;
    private Role role;
    private Role assignedRole;
    
    private int kills;
    private int deaths;
    private int goldCollected;  // 本场游戏总收集金锭数（统计用）
    private int currentGold;    // 当前持有金锭数（可使用）
    private int arrows;
    
    private boolean alive;
    private long deathTime;
    private long joinTime;
    private long survivalTime;
    
    private Map<String, Object> metadata;
    
    private boolean hasNightVision;
    private int spectatorSpeed;
    private boolean canSeeOtherSpectators;
    
    private boolean goldBanned;
    private boolean hasGoldRush;
    private Set<String> activeCurses;
    
    public GamePlayer(Player player) {
        this.uuid = player.getUniqueId();
        this.name = player.getName();
        this.alive = true;
        this.role = Role.INNOCENT;
        this.assignedRole = Role.INNOCENT;
        this.metadata = new HashMap<>();
        this.spectatorSpeed = 1;
        this.hasNightVision = false;
        this.canSeeOtherSpectators = true;
        this.activeCurses = new HashSet<>();
        this.joinTime = 0; // Will be set when game starts
    }
    
    public void addKill() {
        this.kills++;
    }
    
    public void addDeath() {
        this.deaths++;
        this.alive = false;
        this.deathTime = System.currentTimeMillis();
        this.survivalTime = deathTime - joinTime;
    }
    
    public long getSurvivalTime() {
        // If player is still alive or survivalTime hasn't been set, calculate it now
        if (survivalTime == 0 && joinTime > 0) {
            return System.currentTimeMillis() - joinTime;
        }
        return survivalTime;
    }
    
    public void addGold(int amount) {
        this.goldCollected += amount;
        this.currentGold += amount;
    }
    
    public void removeGold(int amount) {
        this.currentGold = Math.max(0, this.currentGold - amount);
    }
    
    public void resetLocalStats() {
        this.currentGold = 0;
        this.arrows = 0;
        this.goldBanned = false;
        this.hasGoldRush = false;
        this.activeCurses.clear();
    }
    
    public void addMetadata(String key, Object value) {
        this.metadata.put(key, value);
    }
    
    public Object getMetadata(String key) {
        return this.metadata.get(key);
    }
    
    public boolean hasMetadata(String key) {
        return this.metadata.containsKey(key);
    }
    
    public void removeMetadata(String key) {
        this.metadata.remove(key);
    }
    
    public boolean isInArena() {
        return arena != null;
    }
    
    public int getGoldIngots() {
        return this.currentGold;
    }
    
    public void setGoldIngots(int amount) {
        this.currentGold = amount;
    }
    
    public int calculateScore() {
        int score = 0;
        
        score += kills * 100;
        
        score += goldCollected * 10;
        
        if (alive && role != Role.SPECTATOR) {
            score += 200;
        }
        
        score += (int) (survivalTime / 1000) * 2;
        
        if (role == Role.DETECTIVE) {
            score = (int) (score * 1.2);
        } else if (role == Role.MURDERER) {
            score = (int) (score * 1.5);
        }
        
        return score;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GamePlayer that = (GamePlayer) o;
        return uuid.equals(that.uuid);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uuid);
    }
}
