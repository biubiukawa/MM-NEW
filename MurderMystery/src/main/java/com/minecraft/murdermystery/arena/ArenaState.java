package com.minecraft.murdermystery.arena;

public enum ArenaState {
    
    WAITING("等待中", "A"),
    
    STARTING("准备开始", "A"),
    
    IN_GAME("游戏中", "B"),
    
    ENDING("结算中", "C"),
    
    RESETTING("重置中", "D"),
    
    DISABLED("已禁用", "X");
    
    private final String displayName;
    private final String stateCode;
    
    ArenaState(String displayName, String stateCode) {
        this.displayName = displayName;
        this.stateCode = stateCode;
    }
    
    public String getDisplayName() {
        return displayName;
    }
    
    public String getStateCode() {
        return stateCode;
    }
    
    public boolean isJoinable() {
        return this == WAITING || this == STARTING;
    }
    
    public boolean isInGame() {
        return this == IN_GAME;
    }
    
    public boolean isGameActive() {
        return this == IN_GAME || this == ENDING;
    }
}
