package com.minecraft.murdermystery.commands;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.gui.ServerListGUI;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ServersCommand implements CommandExecutor {
    private final MurderMysteryPlugin plugin;

    public ServersCommand(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(plugin.getConfigManager().getMessage("player-only"));
            return true;
        }

        Player player = (Player) sender;
        
        if (!player.hasPermission("murdermystery.admin")) {
            player.sendMessage(plugin.getConfigManager().getMessage("no-permission"));
            return true;
        }

        plugin.getGuiManager().openGUI(player, new ServerListGUI(player, plugin));
        
        return true;
    }
}
