package com.minecraft.murdermystery.utils;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;

public class Logger {
    
    private static final String PREFIX = "&8[&cMM&8] &r";
    
    public static void info(String message) {
        log(message, LogLevel.INFO);
    }
    
    public static void warning(String message) {
        log(message, LogLevel.WARNING);
    }
    
    public static void error(String message) {
        log(message, LogLevel.ERROR);
    }
    
    public static void success(String message) {
        log(message, LogLevel.SUCCESS);
    }
    
    public static void debug(String message) {
        log(message, LogLevel.DEBUG);
    }
    
    private static void log(String message, LogLevel level) {
        String coloredMessage = color(PREFIX + level.getPrefix() + message);
        Bukkit.getConsoleSender().sendMessage(coloredMessage);
    }
    
    public static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
    
    private enum LogLevel {
        INFO("&f"),
        WARNING("&e"),
        ERROR("&c"),
        SUCCESS("&a"),
        DEBUG("&7");
        
        private final String prefix;
        
        LogLevel(String prefix) {
            this.prefix = prefix;
        }
        
        public String getPrefix() {
            return prefix;
        }
    }
}
