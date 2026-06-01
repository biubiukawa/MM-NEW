package me.jumper251.replay.commands.replay;

import me.jumper251.replay.commands.AbstractCommand;
import me.jumper251.replay.commands.SubCommand;
import me.jumper251.replay.filesystem.Messages;
import me.jumper251.replay.filesystem.saving.ReplaySaver;
import me.jumper251.replay.replaysystem.replaying.ReplayHelper;
import me.jumper251.replay.replaysystem.replaying.identity.ReplayPlaybackMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ReplayPlayAnonCommand extends SubCommand {

    public ReplayPlayAnonCommand(AbstractCommand parent) {
        super(parent, "playanon", Messages.CMD_DESC_PLAY_ANON.getMessage(), "playanon <Name>", true);
        addAlias("playanonymous");
        addAlias("anon");
    }

    @Override
    public boolean execute(CommandSender cs, Command cmd, String label, String[] args) {
        if (args.length != 2) return false;

        String name = args[1];
        final Player p = (Player) cs;

        if (ReplaySaver.exists(name) && !ReplayHelper.replaySessions.containsKey(p.getName())) {
            Messages.REPLAY_PLAY_LOAD.arg("replay", name).send(p);

            try {
                ReplaySaver.load(args[1], replay -> {
                    Messages.REPLAY_PLAY.arg("duration", replay.getData().getDuration() / 20).send(p);
                    replay.play(p, ReplayPlaybackMode.ANONYMOUS);
                });

            } catch (Exception e) {
                e.printStackTrace();

                Messages.REPLAY_PLAY_ERROR.arg("replay", name).send(p);
            }
        } else {
            Messages.REPLAY_NOT_FOUND.send(p);
        }

        return true;
    }
}
