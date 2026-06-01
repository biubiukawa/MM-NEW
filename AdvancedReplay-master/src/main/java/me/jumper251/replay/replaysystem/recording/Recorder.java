package me.jumper251.replay.replaysystem.recording;

import com.comphenix.protocol.wrappers.WrappedGameProfile;
import com.comphenix.protocol.wrappers.WrappedSignedProperty;
import com.google.common.collect.Multimap;
import me.jumper251.replay.ReplaySystem;
import me.jumper251.replay.api.IReplayHook;
import me.jumper251.replay.api.ReplayAPI;
import me.jumper251.replay.api.metadata.ReplayParticipant;
import me.jumper251.replay.database.DatabaseRegistry;
import me.jumper251.replay.filesystem.ConfigManager;
import me.jumper251.replay.filesystem.saving.ReplaySaver;
import me.jumper251.replay.replaysystem.Replay;
import me.jumper251.replay.replaysystem.data.ActionData;
import me.jumper251.replay.replaysystem.data.ActionType;
import me.jumper251.replay.replaysystem.data.ReplayData;
import me.jumper251.replay.replaysystem.data.ReplayInfo;
import me.jumper251.replay.replaysystem.data.types.*;
import me.jumper251.replay.replaysystem.utils.NPCManager;
import me.jumper251.replay.utils.ReplayManager;
import me.jumper251.replay.utils.fetcher.JsonData;
import me.jumper251.replay.utils.fetcher.PlayerInfo;
import me.jumper251.replay.utils.fetcher.SkinInfo;
import me.jumper251.replay.utils.fetcher.WebsiteFetcher;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitScheduler;

import java.util.*;
import java.util.Map.Entry;
import java.util.Queue;
import java.util.UUID;
import java.util.stream.Collectors;

public class Recorder {

    private List<String> players;

    private Replay replay;

    private ReplayData data;

    private BukkitRunnable run;
    private int currentTick;
    private PacketRecorder packetRecorder;

    private CommandSender sender;

	private final UUID recordingUuid;
	private final long startTime;
	private final String recordingWorld;

    public Recorder(Replay replay, List<Player> players, CommandSender sender) {
		this(replay, players, sender, null);
	}

	public Recorder(Replay replay, List<Player> players, CommandSender sender, String recordingWorld) {
		this.players = new ArrayList<>();
		this.data = new ReplayData();
		this.replay = replay;
		this.sender = sender;
		this.recordingUuid = UUID.randomUUID();
		this.startTime = System.currentTimeMillis();
		this.recordingWorld = recordingWorld;

        HashMap<String, PlayerWatcher> tmpWatchers = new HashMap<>();
        for (Player player : players) {
            if (this.players.contains(player.getName())) continue;

            this.players.add(player.getName());
            tmpWatchers.put(player.getName(), new PlayerWatcher(player.getName()));
        }

        this.data.setWatchers(tmpWatchers);
    }

    public void start() {
        this.packetRecorder = new PacketRecorder(this);
        this.packetRecorder.register();

        for (String names : this.players) {
            if (Bukkit.getPlayer(names) != null) {
                Player player = Bukkit.getPlayer(names);
                createSpawnAction(player, player.getLocation(), true);
            }
        }

        this.run = new BukkitRunnable() {

            @Override
            public void run() {

				if (ConfigManager.RECORD_FULL_INVENTORY_SNAPSHOTS
						&& ConfigManager.RECORD_FULL_INVENTORY_SNAPSHOT_INTERVAL_TICKS > 0
						&& (Recorder.this.currentTick % ConfigManager.RECORD_FULL_INVENTORY_SNAPSHOT_INTERVAL_TICKS) == 0) {
					BukkitScheduler scheduler = Bukkit.getScheduler();
					scheduler.runTask(ReplaySystem.getInstance(), () -> {
						for (String name : Recorder.this.players) {
							Player player = Bukkit.getPlayer(name);
							if (player == null) continue;
							if (Recorder.this.recordingWorld != null && (player.getWorld() == null || !Recorder.this.recordingWorld.equals(player.getWorld().getName()))) {
								continue;
							}

							Recorder.this.packetRecorder.addData(name, FullInventoryData.fromContents(player.getInventory().getContents()));
						}
					});
				}

                for (Entry<String, Queue<PacketData>> entry : packetRecorder.getPacketData().entrySet()) {
                    String name = entry.getKey();
                    Queue<PacketData> queue = entry.getValue();
                    if (queue == null) continue;

                    PacketData packetData;
                    while ((packetData = queue.poll()) != null) {

                        if (packetData instanceof BlockChangeData && !ConfigManager.RECORD_BLOCKS) continue;
                        if (packetData instanceof EntityItemData) {
                            EntityItemData data = (EntityItemData) packetData;
                            if (data.getAction() != 2 && !ConfigManager.RECORD_ITEMS) continue;
                        }
                        if ((packetData instanceof EntityData || packetData instanceof EntityMovingData || packetData instanceof EntityAnimationData) && !ConfigManager.RECORD_ENTITIES)
                            continue;
                        if (packetData instanceof ChatData && !ConfigManager.RECORD_CHAT) continue;

                        ActionData actionData = new ActionData(currentTick, ActionType.PACKET, name, packetData);
                        addData(currentTick, actionData);
                    }

                    if (queue.isEmpty()) {
                        packetRecorder.getPacketData().remove(name, queue);
                    }
                }

                if (ReplayAPI.getInstance().getHookManager().isRegistered()) {

                    for (IReplayHook hook : ReplayAPI.getInstance().getHookManager().getHooks()) {
                        for (String names : players) {
                            List<PacketData> customList = hook.onRecord(names);
                            customList.stream().filter(Objects::nonNull).forEach(customData -> {
                                ActionData customAction = new ActionData(currentTick, ActionType.CUSTOM, names, customData);
                                addData(currentTick, customAction);
                            });

                        }
                    }
                }

                Recorder.this.currentTick++;

                if ((Recorder.this.currentTick / 20) >= ConfigManager.MAX_LENGTH) stop(ConfigManager.SAVE_STOP);
            }
        };

        this.run.runTaskTimerAsynchronously(ReplaySystem.getInstance(), 1, 1);
    }

    public void addData(int tick, ActionData actionData) {
        this.data.getActions().computeIfAbsent(tick, k -> new ArrayList<>()).add(actionData);
    }

    public void stop(boolean save) {
        this.packetRecorder.unregister();
        this.run.cancel();

        if (save) {
            this.data.setDuration(this.currentTick);

            String creator = this.sender != null ? this.sender.getName() : "CONSOLE";
            this.data.setCreator(creator);
            this.data.setWatchers(new HashMap<>());
            this.replay.setData(this.data);
            this.replay.setReplayInfo(new ReplayInfo(this.replay.getId(), creator, System.currentTimeMillis(), this.currentTick));
            ReplaySaver.save(this.replay);

			persistMetadataIfEnabled();
        } else {
            this.data.getActions().clear();
        }

        this.replay.setRecording(false);


        if (ReplayManager.activeReplays.containsKey(this.replay.getId())) {
            ReplayManager.activeReplays.remove(this.replay.getId());
        }
    }

	private void persistMetadataIfEnabled() {
		if (!ConfigManager.STORE_METADATA_MYSQL) return;
		if (!DatabaseRegistry.isRegistered()) return;
		if (!(DatabaseRegistry.getDatabase().getService() instanceof me.jumper251.replay.database.MySQLService)) return;

		me.jumper251.replay.database.MySQLService service = (me.jumper251.replay.database.MySQLService) DatabaseRegistry.getDatabase().getService();
		service.createReplayMetadataTables();

		List<String> worlds = this.data.getActions().values().stream()
				.flatMap(Collection::stream)
				.map(ActionData::getPacketData)
				.filter(Objects::nonNull)
				.flatMap(packet -> {
					if (packet instanceof WorldChangeData) {
						return java.util.stream.Stream.of(((WorldChangeData) packet).getLocation().getWorld());
					}
					if (packet instanceof SpawnData) {
						return java.util.stream.Stream.of(((SpawnData) packet).getLocation().getWorld());
					}
					return java.util.stream.Stream.empty();
				})
				.filter(Objects::nonNull)
				.distinct()
				.collect(Collectors.toList());

		// Resolve ASMW map name from world mapping
		String asmwMapName = null;
		if (this.recordingWorld != null && ConfigManager.WORLD_TO_ASMW_MAPPING != null) {
			asmwMapName = ConfigManager.WORLD_TO_ASMW_MAPPING.get(this.recordingWorld);
		}
		
		service.upsertReplayMetadata(this.replay.getId(), this.recordingUuid, ConfigManager.SERVER_NAME, this.startTime, worlds, this.recordingWorld, ConfigManager.GAME_MODE, asmwMapName);

		List<ReplayParticipant> participants = new ArrayList<>();
		for (String name : this.players) {
			UUID uuid = null;
			try {
				uuid = Bukkit.getOfflinePlayer(name).getUniqueId();
			} catch (Exception ignored) {
			}
			participants.add(new ReplayParticipant(uuid, name));
		}

		service.replaceReplayParticipants(this.replay.getId(), participants);
	}

	public String getRecordingWorld() {
		return recordingWorld;
	}

    public void createSpawnAction(Player player, Location loc, boolean first) {
        SignatureData[] signArr = new SignatureData[1];

        if (!Bukkit.getOnlineMode() && ConfigManager.USE_OFFLINE_SKINS) {
            new BukkitRunnable() {

                @Override
                public void run() {
                    PlayerInfo info = (PlayerInfo) WebsiteFetcher.getJson("https://api.mojang.com/users/profiles/minecraft/" + player.getName(), true, new JsonData(true, new PlayerInfo()));

                    if (info != null) {
                        SkinInfo skin = (SkinInfo) WebsiteFetcher.getJson("https://sessionserver.mojang.com/session/minecraft/profile/" + info.getId() + "?unsigned=false", true, new JsonData(true, new SkinInfo()));

                        Map<String, String> props = skin.getProperties().get(0);
                        signArr[0] = new SignatureData(props.get("name"), props.get("value"), props.get("signature"));
                    }

                    ActionData spawnData = new ActionData(0, ActionType.SPAWN, player.getName(), new SpawnData(player.getUniqueId(), LocationData.fromLocation(loc), signArr[0]));
                    addData(first ? 0 : currentTick, spawnData);

                    ActionData invData = new ActionData(0, ActionType.PACKET, player.getName(), NPCManager.copyFromPlayer(player, true, true));
                    addData(first ? 0 : currentTick, invData);
                }
            }.runTaskAsynchronously(ReplaySystem.getInstance());
        }

        Multimap<String, WrappedSignedProperty> map = WrappedGameProfile.fromPlayer(player).getProperties();
        for (String prop : map.asMap().keySet()) {
            for (WrappedSignedProperty sp : map.get(prop)) {
                signArr[0] = new SignatureData(sp.getName(), sp.getValue(), sp.getSignature());
            }
        }

        if (!ConfigManager.USE_OFFLINE_SKINS || Bukkit.getOnlineMode()) {
            ActionData spawnData = new ActionData(0, ActionType.SPAWN, player.getName(), new SpawnData(player.getUniqueId(), LocationData.fromLocation(loc), signArr[0]));
            addData(currentTick, spawnData);

            ActionData invData = new ActionData(currentTick, ActionType.PACKET, player.getName(), NPCManager.copyFromPlayer(player, true, true));
            addData(currentTick, invData);
        }
    }

    public List<String> getPlayers() {
        return players;
    }

    public ReplayData getData() {
        return data;
    }

    public int getCurrentTick() {
        return currentTick;
    }
}
