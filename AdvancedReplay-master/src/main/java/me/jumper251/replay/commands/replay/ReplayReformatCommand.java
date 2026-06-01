package me.jumper251.replay.commands.replay;



import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

import me.jumper251.replay.ReplaySystem;
import me.jumper251.replay.commands.AbstractCommand;
import me.jumper251.replay.commands.SubCommand;
import me.jumper251.replay.filesystem.Messages;
import me.jumper251.replay.filesystem.saving.DefaultReplaySaver;
import me.jumper251.replay.filesystem.saving.ReplaySaver;

public class ReplayReformatCommand extends SubCommand {

	public ReplayReformatCommand(AbstractCommand parent) {
		super(parent, "reformat", Messages.CMD_DESC_REFORMAT.getMessage(), "reformat", false);
		
		this.setEnabled(false);
	}

	@Override
	public boolean execute(CommandSender cs, Command cmd, String label, String[] args) {
		cs.sendMessage(ReplaySystem.PREFIX + Messages.REFORMAT_PROGRESS.getMessage());
		((DefaultReplaySaver)ReplaySaver.replaySaver).reformatAll();
		cs.sendMessage(Messages.REFORMAT_FINISHED.getMessage());
		
		return true;
	}

	
}
