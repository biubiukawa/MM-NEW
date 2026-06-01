package me.jumper251.replay.replaysystem.replaying;

import java.util.ArrayList;



import java.util.Collection;
import java.util.HashMap;





import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.UUID;

import me.jumper251.replay.filesystem.MessageBuilder;
import me.jumper251.replay.filesystem.Messages;
import me.jumper251.replay.replaysystem.replaying.session.ReplaySession;
import me.jumper251.replay.replaysystem.replaying.identity.ReplayIdentity;
import me.jumper251.replay.replaysystem.replaying.identity.ReplayIdentityMapping;
import me.jumper251.replay.replaysystem.replaying.identity.ReplayPlaybackMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;



import me.jumper251.replay.ReplaySystem;
import me.jumper251.replay.api.IReplayHook;
import me.jumper251.replay.api.ReplayAPI;
import me.jumper251.replay.filesystem.ConfigManager;
import me.jumper251.replay.replaysystem.Replay;
import me.jumper251.replay.replaysystem.data.ActionData;
import me.jumper251.replay.replaysystem.data.ActionType;
import me.jumper251.replay.replaysystem.data.ReplayData;
import me.jumper251.replay.replaysystem.data.types.ItemData;
import me.jumper251.replay.replaysystem.data.types.LocationData;
import me.jumper251.replay.replaysystem.data.types.SpawnData;
import me.jumper251.replay.replaysystem.utils.entities.IEntity;
import me.jumper251.replay.replaysystem.utils.entities.INPC;

public class Replayer {

	private HashMap<String, INPC> npcs;
	
	private HashMap<Integer, IEntity> entities;
	
	private Map<Location, ItemData> blockChanges;
	
	private Player watcher;
	
	private Replay replay;
	
	private BukkitRunnable run;
	
	private int currentTicks;
	private double speed, tmpTicks;
	
	private boolean paused, started;
	private boolean ended;
	
	private ReplayingUtils utils;
	private ReplaySession session;
	private ReplayPlaybackMode playbackMode;
	private ReplayIdentityMapping identityMapping;
	private Map<String, UUID> participantUuids;
		
	public Replayer(Replay replay, Player watcher, ReplayPlaybackMode playbackMode) {
		this.replay = replay;
		this.watcher = watcher;
		this.npcs = new HashMap<String, INPC>();
		this.entities = new HashMap<Integer, IEntity>();
		this.blockChanges = new HashMap<>();
		this.participantUuids = new LinkedHashMap<>();
		this.playbackMode = playbackMode != null ? playbackMode : ReplayPlaybackMode.REAL_NAME;
		if (isAnonymous()) {
			this.identityMapping = new ReplayIdentityMapping(ConfigManager.ANONYMOUS_PREFIX);
		}
		
		this.utils = new ReplayingUtils(this);
		this.session = new ReplaySession(this);
		this.paused = false;
		this.ended = false;
	}

	public boolean isAnonymous() {
		return this.playbackMode == ReplayPlaybackMode.ANONYMOUS;
	}

	public ReplayPlaybackMode getPlaybackMode() {
		return playbackMode;
	}

	public ReplayIdentityMapping getIdentityMapping() {
		return identityMapping;
	}

	public String getDisplayName(String realName) {
		if (realName == null) return null;
		
		if (isAnonymous()) {
			UUID uuid = participantUuids.get(realName);
			return identityMapping.getOrCreateAnonymousName(realName, uuid);
		} else {
			// 实名模式，应用前缀（如果有）
			String prefix = ConfigManager.REAL_NAME_PREFIX;
			if (prefix != null && !prefix.isEmpty()) {
				return prefix + realName;
			}
			return realName;
		}
	}
	
	// 获取原始名称（不受前缀影响，用于API和其他插件）
	public String getOriginalName(String realName) {
		return realName;
	}

	public String resolveRealNameFromDisplayName(String displayName) {
		if (displayName == null) return null;
		
		// 匿名模式需要从匿名名称映射到真实名称
		if (isAnonymous()) {
			ReplayIdentity identity = identityMapping.getRealIdentity(displayName);
			return identity != null ? identity.getName() : null;
		}
		
		// 实名模式下，检查是否有前缀，如果有则移除前缀
		String prefix = ConfigManager.REAL_NAME_PREFIX;
		if (prefix != null && !prefix.isEmpty() && displayName.startsWith(prefix)) {
			return displayName.substring(prefix.length());
		}
		
		// 如果没有前缀，直接返回显示名称
		return displayName;
	}

	public ReplayIdentity getRealIdentityFromAnonymousName(String anonymousName) {
		if (!isAnonymous() || anonymousName == null) return null;
		return identityMapping.getRealIdentity(anonymousName);
	}

	public UUID getParticipantUuid(String realName) {
		return participantUuids.get(realName);
	}
	
	
	public boolean start() {
		ReplayData data = this.replay.getData();
		if (isAnonymous()) {
			this.participantUuids = extractParticipantUuids(data);
			for (Map.Entry<String, UUID> entry : this.participantUuids.entrySet()) {
				this.identityMapping.getOrCreateAnonymousName(entry.getKey(), entry.getValue());
			}
		}
		int duration = data.getDuration();
		this.session.setStart(watcher.getLocation());
		SpawnData spawnData = null;
		if (data.getActions().containsKey(0)) {
			for (ActionData startData : data.getActions().get(0)) {
				if (startData.getPacketData() instanceof SpawnData) {
					spawnData = (SpawnData) startData.getPacketData();
					break;
				}
			}
		} else {
			spawnData = findFirstSpawn(data).orElse(null);
		}

		if (spawnData != null && !spawnData.getLocation().isValidWorld()) {
			sendMessage(Messages.REPLAYING_WORLD_NOT_FOUND.arg("world", spawnData.getLocation().getWorld()));
			return false;
		}

		ReplayHelper.replaySessions.put(watcher.getName(), this);

		if (spawnData != null) {
			watcher.teleport(LocationData.toLocation(spawnData.getLocation()));
		}

		this.session.startSession();

		this.speed = 1;
		
		executeTick(0, ReplayingMode.PLAYING);
		
		this.run = new BukkitRunnable() {
			
			@Override
			public void run() {
				if (Replayer.this.ended) {
					return;
				}
				updateProgress();

				if (Replayer.this.paused) return;
				
				Replayer.this.tmpTicks += speed;
				if (Replayer.this.tmpTicks % 1 != 0) return;
				
				if (currentTicks < duration) {

					executeTick(currentTicks++, ReplayingMode.PLAYING);

					if ((currentTicks + 2) < duration && speed == 2)  {
						executeTick(currentTicks++, ReplayingMode.PLAYING);

					}
					
				} else {
					if (ConfigManager.REPLAY_END_PAUSE_LAST_TICK) {
						Replayer.this.ended = true;
						sendMessage(Messages.REPLAYING_FINISHED_PAUSED.getBuilder());
						setPaused(true, true);
						return;
					}

					stop();
				}
			}
		};
		
		this.run.runTaskTimer(ReplaySystem.getInstance(), 1, 1);

		return true;
	}

	private Map<String, UUID> extractParticipantUuids(ReplayData data) {
		Map<String, UUID> result = new LinkedHashMap<>();
		if (data == null || data.getActions() == null) return result;

		data.getActions().values().stream()
				.flatMap(Collection::stream)
				.filter(action -> action != null && action.getType() == ActionType.SPAWN && action.getPacketData() instanceof SpawnData)
				.forEach(action -> {
					SpawnData spawn = (SpawnData) action.getPacketData();
					if (!result.containsKey(action.getName())) {
						result.put(action.getName(), spawn.getUuid());
					}
				});

		return result;
	}

	public void executeTick(int tick, ReplayingMode mode) {
		ReplayData data = this.replay.getData();
		if (!data.getActions().isEmpty() && data.getActions().containsKey(tick)) {

			if (tick == 0 && started) return;
			this.started = true;

			List<ActionData> list = data.getActions().get(tick);
			for (ActionData action : list) {

				utils.handleAction(action, data, mode);

				if (action.getType() == ActionType.CUSTOM) {
					if (ReplayAPI.getInstance().getHookManager().isRegistered()) {
						for (IReplayHook hook : ReplayAPI.getInstance().getHookManager().getHooks()) {
							hook.onPlay(action, Replayer.this);
						}
					}
				}
			
			}
			
			if (tick == 0) data.getActions().remove(tick);
		}
	}

	private void updateProgress() {
		ConfigManager.PROGRESS_TYPE.update(this);
	}
	
	private Optional<SpawnData> findFirstSpawn(ReplayData data) {
		return data.getActions().values().stream()
				.flatMap(Collection::stream)
				.filter(action -> action.getPacketData() instanceof SpawnData)
				.map(action -> (SpawnData) action.getPacketData())
				.findFirst();
	}
	
	public void stop() {
		stop(false);
	}

	public void exit() {
		stop(true);
	}

	private void stop(boolean exited) {
		sendMessage(Messages.REPLAYING_FINISHED_WATCHING.getBuilder());
		
		if (this.run != null) {
			this.run.cancel();
		}
		this.getReplay().getData().getActions().clear();
		
		for (INPC npc : this.npcs.values()) {
			npc.remove();
		}
		
		for (IEntity entity : this.entities.values()) {
			entity.remove();
		}
		
		this.utils.despawn(new ArrayList<>(this.utils.getEntities().values()), null);
				
		this.npcs.clear();
		
		this.replay.setPlaying(false);
		
		if (ConfigManager.WORLD_RESET) this.utils.resetChanges(this.blockChanges);

		this.session.stopSession(exited);

        if (isPaused()) {
            ReplayHelper.sendClientPause(watcher, false);
        }
	}
	
	public HashMap<String, INPC> getNPCList() {
		return npcs;
	}
	
	public HashMap<Integer, IEntity> getEntityList() {
		return entities;
	}
	
	public Map<Location, ItemData> getBlockChanges() {
		return blockChanges;
	}
	
	public Player getWatchingPlayer() {
		return watcher;
	}
	
	public Replay getReplay() {
		return replay;
	}
	
	public ReplayingUtils getUtils() {
		return utils;
	}
	
	public ReplaySession getSession() {
		return session;
	}

	public boolean isPaused() {
		return paused;
	}

    public void setPaused(boolean paused, boolean updateClient) {
        if (updateClient) {
            ReplayHelper.sendClientPause(watcher, paused);
        }

        this.paused = paused;
    }

	public void setPaused(boolean paused) {
        this.setPaused(paused, false);
	}


	
	public void setSpeed(double speed) {
		this.tmpTicks = 1;
		this.speed = speed;
		
		
		ReplayHelper.sendTitle(watcher, " ", speed >= 1 ? "§ax" + speed : "§cx" + speed, 10);
	}
	
	public double getSpeed() {
		return speed;
	}
	
	public int getCurrentTicks() {
		return currentTicks;
	}
	
	public void setCurrentTicks(int currentTicks) {
		this.currentTicks = currentTicks;
	}
	
	public void setEnded(boolean ended) {
		this.ended = ended;
	}
	
	public void sendMessage(String message) {
		if (message != null) {
			this.watcher.sendMessage(Messages.PREFIX.getFullMessage() + message);
		}
	}

	public void sendMessage(MessageBuilder message) {
		if (message != null) {
			message.send(this.watcher);
		}
	}
}
