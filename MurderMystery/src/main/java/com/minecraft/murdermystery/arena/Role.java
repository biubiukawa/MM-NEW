package com.minecraft.murdermystery.arena;

import lombok.Getter;
import org.bukkit.ChatColor;
import org.bukkit.Material;

@Getter
public enum Role {
    
    MURDERER(
        "凶手",
        ChatColor.RED,
        Material.IRON_SWORD,
        "杀死所有人以获得胜利！",
        1.0
    ),
    
    DETECTIVE(
        "侦探",
        ChatColor.BLUE,
        Material.BOW,
        "使用弓箭击杀凶手保护平民！",
        1.0
    ),
    
    INNOCENT(
        "平民",
        ChatColor.GREEN,
        Material.STICK,
        "收集金锭获得弓箭，帮助侦探击杀凶手！",
        1.0
    ),
    
    SPECTATOR(
        "旁观者",
        ChatColor.GRAY,
        Material.BARRIER,
        "游戏已开始，你正在旁观。",
        1.0
    );
    
    private final String displayName;
    private final ChatColor color;
    private final Material icon;
    private final String description;
    private final double speedMultiplier;
    
    Role(String displayName, ChatColor color, Material icon, String description, double speedMultiplier) {
        this.displayName = displayName;
        this.color = color;
        this.icon = icon;
        this.description = description;
        this.speedMultiplier = speedMultiplier;
    }
    
    public String getColoredName() {
        return color + displayName;
    }
    
    public boolean isMurderer() {
        return this == MURDERER;
    }
    
    public boolean isDetective() {
        return this == DETECTIVE;
    }
    
    public boolean isInnocent() {
        return this == INNOCENT;
    }
    
    public boolean isSpectator() {
        return this == SPECTATOR;
    }
    
    public boolean isAlive() {
        return this != SPECTATOR;
    }
}
