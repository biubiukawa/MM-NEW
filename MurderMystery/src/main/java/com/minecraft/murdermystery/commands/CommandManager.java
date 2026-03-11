package com.minecraft.murdermystery.commands;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.utils.Logger;

public class CommandManager {
    
    private final MurderMysteryPlugin plugin;
    
    public CommandManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }
    
    public void registerCommands() {
        plugin.getCommand("mm").setExecutor(new MainCommand(plugin));
        plugin.getCommand("mmleave").setExecutor(new LeaveCommand(plugin));
        plugin.getCommand("mmstats").setExecutor(new StatsCommand(plugin));
        plugin.getCommand("mmarena").setExecutor(new ArenaCommand(plugin));
        plugin.getCommand("mmservers").setExecutor(new ServersCommand(plugin));
        
        Logger.success("Commands registered successfully!");
    }
}
