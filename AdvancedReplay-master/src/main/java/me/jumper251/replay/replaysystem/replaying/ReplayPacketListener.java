package me.jumper251.replay.replaysystem.replaying;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import com.comphenix.packetwrapper.WrapperPlayClientUseEntity;
import com.comphenix.packetwrapper.WrapperPlayServerCamera;
import com.comphenix.packetwrapper.WrapperPlayServerEntityDestroy;
import com.comphenix.packetwrapper.WrapperPlayServerGameStateChange;
import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.EnumWrappers.EntityUseAction;

import me.jumper251.replay.ReplaySystem;
import me.jumper251.replay.filesystem.ItemConfig;
import me.jumper251.replay.filesystem.ItemConfigType;
import me.jumper251.replay.filesystem.Messages;
import me.jumper251.replay.listener.AbstractListener;
import me.jumper251.replay.replaysystem.data.types.FullInventoryData;
import me.jumper251.replay.replaysystem.data.types.SerializableItemStack;
import me.jumper251.replay.replaysystem.utils.entities.INPC;
import me.jumper251.replay.utils.VersionUtil;
import me.jumper251.replay.utils.VersionUtil.VersionEnum;

public class ReplayPacketListener extends AbstractListener {
	
	private PacketAdapter packetAdapter;
	
	private Replayer replayer;
	
	private int previous;
	
	private HashMap<Player, Integer> spectating;
	private HashMap<Player, Integer> measureSelection;
	private HashMap<Player, Long> lastMeasureInteractMillis;
	private HashMap<Player, Integer> lastMeasureInteractTarget;
	
	public ReplayPacketListener(Replayer replayer) {
		this.replayer = replayer;
		this.spectating = new HashMap<Player, Integer>();
		this.measureSelection = new HashMap<Player, Integer>();
		this.lastMeasureInteractMillis = new HashMap<Player, Long>();
		this.lastMeasureInteractTarget = new HashMap<Player, Integer>();
		this.previous = -1;
		
	}

	@Override
	public void register() {
		if (isRegistered()) return;
		
		this.packetAdapter = new PacketAdapter(ReplaySystem.getInstance(), ListenerPriority.NORMAL, PacketType.Play.Client.USE_ENTITY, PacketType.Play.Server.ENTITY_DESTROY) {
			
			@SuppressWarnings("deprecation")
			@Override
			public void onPacketReceiving(PacketEvent event) {
				WrapperPlayClientUseEntity packet = new WrapperPlayClientUseEntity(event.getPacket());
				Player p = event.getPlayer();

				if (packet.getType() != EntityUseAction.ATTACK
						&& ReplayHelper.replaySessions.containsKey(p.getName())
						&& ReplayHelper.replaySessions.get(p.getName()) == replayer
						&& replayer.getNPCList().values().stream().anyMatch(ent -> packet.getTargetID() == ent.getId())) {
					ItemStack held = p.getItemInHand();
					boolean emptyHand = held == null || held.getType() == Material.AIR;

					if (emptyHand) {
						if (p.getGameMode() != GameMode.SPECTATOR) previous = p.getGameMode().getValue();
						setCamera(p, packet.getTargetID(), 3F);
						return;
					}

					if (held != null && held.getItemMeta() != null && held.getItemMeta().getDisplayName() != null) {
						ItemConfigType itemType = ItemConfig.getByIdAndName(held.getType(), held.getItemMeta().getDisplayName().replaceAll("§", "&"));
						if (itemType == ItemConfigType.INVENTORY) {
							openNpcInventory(p, packet.getTargetID());
							return;
						}
					}
				}

				if (packet.getType() != EntityUseAction.ATTACK && ReplayHelper.replaySessions.containsKey(p.getName()) && ReplayHelper.replaySessions.get(p.getName()) == replayer) {
					ItemStack held = p.getItemInHand();
					if (held != null && held.getItemMeta() != null) {
						ItemMeta meta = held.getItemMeta();
						if (meta.getDisplayName() != null) {
							String display = meta.getDisplayName().replaceAll("§", "&");
							ItemConfigType itemType = ItemConfig.getByIdAndName(held.getType(), display);
							if (itemType == ItemConfigType.MEASURE) {
								int targetId = packet.getTargetID();
								if (!isDuplicateMeasureInteract(p, targetId)) {
									handleMeasureClick(p, targetId);
								}
							}
						}
					}
				}
				
				if (packet.getType() == EntityUseAction.ATTACK && ReplayHelper.replaySessions.containsKey(p.getName()) && replayer.getNPCList().values().stream().anyMatch(ent -> packet.getTargetID() == ent.getId())) {
					if (p.getGameMode() != GameMode.SPECTATOR) previous = p.getGameMode().getValue();
					setCamera(p, packet.getTargetID(), 3F);
					
				}
			}
			
			@Override
			public void onPacketSending(PacketEvent event) {
				WrapperPlayServerEntityDestroy packet = new WrapperPlayServerEntityDestroy(event.getPacket());
				Player p = event.getPlayer();
				
				if (ReplayHelper.replaySessions.containsKey(p.getName()) && isSpectating(p)) {
					
					List<Integer> entityIds;
        			if (VersionUtil.isAbove(VersionEnum.V1_17)) {
        				entityIds = packet.getHandle().getIntLists().read(0);
        				
        			} else {
        				entityIds = IntStream.of(packet.getEntityIDs()).boxed().collect(Collectors.toList());
        			}
					
					for (int id : entityIds) {
						if (id == spectating.get(p)) {
							setCamera(p, p.getEntityId(), previous);
						}
					}
				}
			}
			
		};
		
	    ProtocolLibrary.getProtocolManager().addPacketListener(this.packetAdapter);
	}

	private void openNpcInventory(Player player, int targetId) {
		String ownerName = replayer.getNPCList().entrySet().stream()
				.filter(e -> e.getValue() != null && e.getValue().getId() == targetId)
				.map(java.util.Map.Entry::getKey)
				.findFirst()
				.orElse(null);
		if (ownerName == null) {
			return;
		}

		FullInventoryData snapshot = replayer.getUtils().getLastFullInventory(ownerName);
		if (snapshot == null || snapshot.getContents() == null) {
				replayer.sendMessage(Messages.NPC_NO_INVENTORY.getBuilder());
			return;
		}

		String title = "§8库存: §f" + replayer.getDisplayName(ownerName);
		Inventory inv = Bukkit.createInventory(null, 54, title);
		SerializableItemStack[] contents = snapshot.getContents();
		int max = Math.min(inv.getSize(), contents.length);
		for (int i = 0; i < max; i++) {
			SerializableItemStack s = contents[i];
			if (s == null) continue;
			inv.setItem(i, s.toItemStack());
		}

		Bukkit.getScheduler().runTask(ReplaySystem.getInstance(), () -> player.openInventory(inv));
	}

	private void handleMeasureClick(Player p, int targetId) {
		Optional<INPC> targetNpc = replayer.getNPCList().values().stream().filter(npc -> npc != null && npc.getId() == targetId).findFirst();
		if (targetNpc.isEmpty()) {
			return;
		}

		int firstId = measureSelection.getOrDefault(p, -1);
		if (firstId == -1) {
			measureSelection.put(p, targetId);
			replayer.sendMessage(Messages.NPC_MEASURE_FIRST.arg("npc", targetNpc.get().getName()));
			return;
		}

		if (firstId == targetId) {
			measureSelection.remove(p);
			replayer.sendMessage(Messages.NPC_SELECTION_RESET.getBuilder());
			return;
		}

		Optional<INPC> firstNpc = replayer.getNPCList().values().stream().filter(npc -> npc != null && npc.getId() == firstId).findFirst();
		measureSelection.remove(p);
		if (firstNpc.isEmpty()) {
				replayer.sendMessage(Messages.NPC_FIRST_NOT_EXIST.getBuilder());
			return;
		}

		if (firstNpc.get().getLocation() == null || targetNpc.get().getLocation() == null || firstNpc.get().getLocation().getWorld() == null || targetNpc.get().getLocation().getWorld() == null) {
				replayer.sendMessage(Messages.NPC_DISTANCE_INVALID.getBuilder());
			return;
		}

		if (!firstNpc.get().getLocation().getWorld().equals(targetNpc.get().getLocation().getWorld())) {
				replayer.sendMessage(Messages.NPC_DIFFERENT_WORLD.getBuilder());
			return;
		}

		double dist = firstNpc.get().getLocation().distance(targetNpc.get().getLocation());
		replayer.sendMessage(Messages.NPC_DISTANCE_FORMAT.arg("distance", String.format(Locale.US, "%.2f", dist)));
	}

	private boolean isDuplicateMeasureInteract(Player player, int targetId) {
		long now = System.currentTimeMillis();
		Long last = lastMeasureInteractMillis.get(player);
		Integer lastTarget = lastMeasureInteractTarget.get(player);

		lastMeasureInteractMillis.put(player, now);
		lastMeasureInteractTarget.put(player, targetId);

		if (last == null || lastTarget == null) {
			return false;
		}

		return lastTarget == targetId && (now - last) < 250L;
	}
	
	@Override
	public void unregister() {
		this.spectating.clear();
		this.measureSelection.clear();
		this.lastMeasureInteractMillis.clear();
		this.lastMeasureInteractTarget.clear();
		ProtocolLibrary.getProtocolManager().removePacketListener(this.packetAdapter);
	}
	
	public boolean isRegistered() {
		return this.packetAdapter != null;
	}
	
	public int getPrevious() {
		return previous;
	}
	
	public boolean isSpectating(Player p) {
		return this.spectating.containsKey(p);
	}
	
	public void setCamera(Player p, int entityID, float gamemode) {
		WrapperPlayServerCamera camera = new WrapperPlayServerCamera();
		camera.setCameraId(entityID);
		
		WrapperPlayServerGameStateChange state = new WrapperPlayServerGameStateChange();
		
		if (VersionUtil.isAbove(VersionEnum.V1_16)) {
			state.getHandle().getGameStateIDs().write(0, 3);
		} else {
			state.setReason(3);
		}
		
		state.setValue(gamemode < 0 ? 0 : gamemode);
		
		state.sendPacket(p);
		camera.sendPacket(p);
		
		if (gamemode == 3F) {
			this.spectating.put(p, entityID);
		} else if (this.spectating.containsKey(p)){
			this.spectating.remove(p);
		}
	}
}
