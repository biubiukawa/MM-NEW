package me.jumper251.replay.commands.replay;

import java.util.UUID;

import me.jumper251.replay.commands.AbstractCommand;
import me.jumper251.replay.commands.SubCommand;
import me.jumper251.replay.filesystem.Messages;
import me.jumper251.replay.replaysystem.replaying.ReplayHelper;
import me.jumper251.replay.replaysystem.replaying.identity.ReplayPlaybackMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ReplayPlayUUIDCommand extends SubCommand {

    public ReplayPlayUUIDCommand(AbstractCommand parent) {
        super(parent, "playuuid", Messages.CMD_DESC_PLAY_UUID.getMessage(), "playuuid <UUID> [mode]", true);
        addAlias("playbyuuid");
    }

    @Override
    public boolean execute(CommandSender cs, Command cmd, String label, String[] args) {
        if (args.length < 2) return false;

        String uuidString = args[1];
        final Player p = (Player) cs;
        
        // 默认使用实名模式
        ReplayPlaybackMode mode = ReplayPlaybackMode.REAL_NAME;
        
        // 检查是否指定了模式
        if (args.length >= 3) {
            String modeArg = args[2].toLowerCase();
            if (modeArg.equals("anonymous") || modeArg.equals("anon")) {
                mode = ReplayPlaybackMode.ANONYMOUS;
            } else if (modeArg.equals("real") || modeArg.equals("name")) {
                mode = ReplayPlaybackMode.REAL_NAME;
            } else {
                p.sendMessage(Messages.UUID_UNKNOWN_MODE.getMessage());
                return true;
            }
        }

        try {
            UUID uuid = UUID.fromString(uuidString);
            
            if (!ReplayHelper.replaySessions.containsKey(p.getName())) {
                Messages.REPLAY_PLAY_LOAD.arg("replay", uuidString).send(p);

                // 使用API通过UUID播放回放，并指定模式
                me.jumper251.replay.api.ReplayAPI.getInstance().playReplayByUUID(uuid, p, mode);
            } else {
                p.sendMessage(Messages.UUID_ALREADY_WATCHING.getMessage());
            }
        } catch (IllegalArgumentException e) {
            p.sendMessage(Messages.UUID_INVALID_FORMAT.getMessage());
        }

        return true;
    }
}
