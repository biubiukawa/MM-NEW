package me.jumper251.replay.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import me.jumper251.replay.replaysystem.replaying.Replayer;
import me.jumper251.replay.replaysystem.replaying.identity.ReplayIdentity;
import me.jumper251.replay.replaysystem.replaying.identity.ReplayPlaybackMode;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import me.jumper251.replay.filesystem.ConfigManager;
import me.jumper251.replay.filesystem.Messages;
import me.jumper251.replay.filesystem.saving.IReplaySaver;
import me.jumper251.replay.filesystem.saving.ReplaySaver;
import me.jumper251.replay.replaysystem.Replay;
import me.jumper251.replay.replaysystem.replaying.ReplayHelper;
import me.jumper251.replay.utils.ReplayManager;
import me.jumper251.replay.utils.fetcher.Consumer;
import me.jumper251.replay.api.metadata.ReplayMetadata;
import me.jumper251.replay.api.metadata.ReplayParticipant;
import me.jumper251.replay.database.DatabaseRegistry;

public class ReplayAPI {

	private static ReplayAPI instance;
	
	private HookManager hookManager;
	
	private ReplayAPI() {
		this.hookManager = new HookManager();
	}
	
	public void registerHook(IReplayHook hook) {
		this.hookManager.registerHook(hook);
	}
	
	public void unregisterHook(IReplayHook hook) {
		this.hookManager.unregisterHook(hook);
	}
	
	
	public Replay recordReplay(String name, CommandSender sender, Player... players) {
		List<Player> toRecord;
		
		if (players != null && players.length > 0) { 
			toRecord = Arrays.asList(players);
		} else {
            toRecord = new ArrayList<>(Bukkit.getOnlinePlayers());
		}
		
		return recordReplay(name, sender, toRecord);
	}
	
	public Replay recordReplay(String name, CommandSender sender, List<Player> players) {
		return recordReplay(name, sender, players, null);
	}

	public Replay recordReplay(String name, CommandSender sender, List<Player> players, String recordingWorld) {
		String worldToUse = recordingWorld;
		if (worldToUse == null && ConfigManager.RECORD_WORLD_SEPARATELY) {
			if (sender instanceof Player) {
				worldToUse = ((Player) sender).getWorld().getName();
			} else if (ConfigManager.RECORD_WORLDS != null && ConfigManager.RECORD_WORLDS.size() == 1) {
				worldToUse = ConfigManager.RECORD_WORLDS.get(0);
			}
		}

		List<Player> toRecord = players != null ? new ArrayList<>(players) : new ArrayList<>();
		if (worldToUse != null) {
			String finalWorldToUse = worldToUse;
			toRecord = toRecord.stream()
					.filter(p -> p != null && p.getWorld() != null && finalWorldToUse.equals(p.getWorld().getName()))
					.collect(java.util.stream.Collectors.toList());
		}

		Replay replay = new Replay();
		if (name != null) replay.setId(name);
		replay.recordAll(toRecord, sender, worldToUse);

		return replay;
	}

	public Replay recordReplay(String name, List<Player> players) {
		return recordReplay(name, null, players);
	}

	public Replay recordReplay(String name, Player... players) {
		return recordReplay(name, null, players);
	}
	
	public void stopReplay(String name, boolean save) {
		stopReplay(name, save, false);
	}
	
	public void stopReplay(String name, boolean save, boolean ignoreEmpty) {
		if (ReplayManager.activeReplays.containsKey(name)) {
			Replay replay = ReplayManager.activeReplays.get(name);
			
			boolean shouldSave = save && (replay.getRecorder().getData().getActions().size() > 0 || !ignoreEmpty);
			if (replay.isRecording()) replay.getRecorder().stop(shouldSave);
		}
	}
	
	public void playReplay(String name, Player watcher) {
		playReplay(name, watcher, ReplayPlaybackMode.REAL_NAME);
	}

	public void playReplay(String name, Player watcher, ReplayPlaybackMode mode) {
		if (ReplaySaver.exists(name) && !ReplayHelper.replaySessions.containsKey(watcher.getName())) {
			ReplaySaver.load(name, new Consumer<Replay>() {
				@Override
				public void accept(Replay replay) {
					replay.play(watcher, mode != null ? mode : ReplayPlaybackMode.REAL_NAME);
				}
			});
		}
	}
	
	public void playReplayByUUID(UUID recordingUuid, Player watcher) {
		playReplayByUUID(recordingUuid, watcher, ReplayPlaybackMode.REAL_NAME);
	}
	
	public void playReplayByUUID(UUID recordingUuid, Player watcher, ReplayPlaybackMode mode) {
		if (recordingUuid == null || watcher == null || ReplayHelper.replaySessions.containsKey(watcher.getName())) {
			return;
		}
		
		if (!ConfigManager.STORE_METADATA_MYSQL || !DatabaseRegistry.isRegistered()) {
			watcher.sendMessage(Messages.UUID_MYSQL_REQUIRED.getMessage());
			return;
		}
		
		if (!(DatabaseRegistry.getDatabase().getService() instanceof me.jumper251.replay.database.MySQLService)) {
			watcher.sendMessage(Messages.UUID_DB_NOT_SUPPORTED.getMessage());
			return;
		}
		
		me.jumper251.replay.database.MySQLService service = (me.jumper251.replay.database.MySQLService) DatabaseRegistry.getDatabase().getService();
		service.getPool().execute(() -> {
			String replayId = service.getReplayIdByUUID(recordingUuid);
			if (replayId != null) {
				// 切换回主线程执行
				org.bukkit.Bukkit.getScheduler().runTask(me.jumper251.replay.ReplaySystem.getInstance(), () -> {
					playReplay(replayId, watcher, mode);
				});
			} else {
				org.bukkit.Bukkit.getScheduler().runTask(me.jumper251.replay.ReplaySystem.getInstance(), () -> {
					watcher.sendMessage(Messages.UUID_NOT_FOUND.arg("uuid", recordingUuid.toString()).build());
				});
			}
		});
	}

	public String getPlayingReplayId(Player watcher) {
		if (watcher == null) return null;
		Replayer replayer = ReplayHelper.replaySessions.get(watcher.getName());
		if (replayer == null || replayer.getReplay() == null) return null;
		return replayer.getReplay().getId();
	}

	public String getRecordingReplayId(Player player) {
		if (player == null) return null;
		for (Replay replay : ReplayManager.activeReplays.values()) {
			if (replay == null || !replay.isRecording() || replay.getRecorder() == null) continue;
			List<String> players = replay.getRecorder().getPlayers();
			if (players != null && players.contains(player.getName())) {
				return replay.getId();
			}
		}
		return null;
	}

	public String getAnonymousName(Player watcher, String realName) {
		if (watcher == null || realName == null) return null;
		Replayer replayer = ReplayHelper.replaySessions.get(watcher.getName());
		if (replayer == null || !replayer.isAnonymous()) return null;
		return replayer.getDisplayName(realName);
	}

	public ReplayIdentity getRealIdentity(Player watcher, String anonymousName) {
		if (watcher == null || anonymousName == null) return null;
		Replayer replayer = ReplayHelper.replaySessions.get(watcher.getName());
		if (replayer == null || !replayer.isAnonymous()) return null;
		return replayer.getRealIdentityFromAnonymousName(anonymousName);
	}

	public void getReplayMetadata(String replayId, Consumer<ReplayMetadata> consumer) {
		if (consumer == null) return;
		if (!ConfigManager.STORE_METADATA_MYSQL || !DatabaseRegistry.isRegistered()) {
			consumer.accept(null);
			return;
		}
		if (!(DatabaseRegistry.getDatabase().getService() instanceof me.jumper251.replay.database.MySQLService)) {
			consumer.accept(null);
			return;
		}
		me.jumper251.replay.database.MySQLService service = (me.jumper251.replay.database.MySQLService) DatabaseRegistry.getDatabase().getService();
		service.getPool().execute(() -> consumer.accept(service.getReplayMetadata(replayId)));
	}

	public void getReplayParticipants(String replayId, Consumer<List<ReplayParticipant>> consumer) {
		if (consumer == null) return;
		if (!ConfigManager.STORE_METADATA_MYSQL || !DatabaseRegistry.isRegistered()) {
			consumer.accept(new ArrayList<>());
			return;
		}
		if (!(DatabaseRegistry.getDatabase().getService() instanceof me.jumper251.replay.database.MySQLService)) {
			consumer.accept(new ArrayList<>());
			return;
		}
		me.jumper251.replay.database.MySQLService service = (me.jumper251.replay.database.MySQLService) DatabaseRegistry.getDatabase().getService();
		service.getPool().execute(() -> consumer.accept(service.getReplayParticipants(replayId)));
	}

	public void jumpToReplayTime(Player watcher, Integer second) {
		if (ReplayHelper.replaySessions.containsKey(watcher.getName())) {
			Replayer replayer = ReplayHelper.replaySessions.get(watcher.getName());
			if (replayer != null) {
				int duration = replayer.getReplay().getData().getDuration() / 20;
				if (second > 0 && second <= duration) {
					replayer.getUtils().jumpTo(second);
				}
			}
		}
	}
	
	public void registerReplaySaver(IReplaySaver replaySaver) {
		ReplaySaver.register(replaySaver);
	}

	public IReplaySaver getReplaySaver() {
		return ReplaySaver.getReplaySaver();
	}
	
	public HookManager getHookManager() {
		return hookManager;
	}
	
	
	public static ReplayAPI getInstance() {
		if (instance == null) instance = new ReplayAPI();
		
		return instance;
	}
}
