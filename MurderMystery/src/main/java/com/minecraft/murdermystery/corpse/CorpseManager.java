package com.minecraft.murdermystery.corpse;

import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.minecraft.murdermystery.MurderMysteryPlugin;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

// ProtocolLib imports
import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.BlockPosition;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.WrappedGameProfile;
import com.comphenix.protocol.wrappers.WrappedDataWatcher;
import com.comphenix.protocol.wrappers.WrappedBlockData;

// ViaVersion imports
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * 尸体管理器 - 基于Corpse-master优秀实现，适配1.18.2
 * 核心功能：生成躺地的玩家尸体NPC
 */
public class CorpseManager {
    private final MurderMysteryPlugin plugin;
    private final Map<Integer, CorpseData> corpses = new ConcurrentHashMap<>();
    private final Random random = new Random();
    private int viewDistance = 50; // 默认50格可见距离
    private BukkitRunnable tickTask;

    public CorpseManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
        this.viewDistance = plugin.getConfigManager().getMainConfig().getInt("Corpse.ViewDistance", 50);
        startCorpseTick();
    }

    /**
     * 生成尸体
     */
    public void spawnCorpse(Player deadPlayer, Location location, com.minecraft.murdermystery.arena.Arena arena) {
        if (!plugin.getConfigManager().getMainConfig().getBoolean("Corpse.Enabled", true)) {
            return;
        }

        int entityId = getFreeEntityId();
        int duration = plugin.getConfigManager().getMainConfig().getInt("Corpse.Duration", 30);
        
        // 获取玩家皮肤纹理
        List<TextureProperty> textures = SpigotReflectionUtil.getUserProfile(deadPlayer);
        
        // 修正尸体朝向：玩家面向的180度反转
        Location corpseLocation = location.clone();
        corpseLocation.setYaw((location.getYaw() + 180) % 360);
        
        CorpseData corpse = new CorpseData(
            entityId,
            UUID.randomUUID(), // 使用随机UUID防止与在线玩家冲突
            deadPlayer.getName(),
            corpseLocation,
            textures,
            arena
        );
        
        corpses.put(entityId, corpse);

        // 创建全息图
        Location holoLoc = location.clone().add(0, 1.5, 0); // Set to 1.5 blocks above corpse
        org.bukkit.entity.ArmorStand holo1 = location.getWorld().spawn(holoLoc.clone().add(0, 0.3, 0), org.bukkit.entity.ArmorStand.class);
        holo1.setVisible(false);
        holo1.setGravity(false);
        holo1.setMarker(true);
        holo1.setCustomNameVisible(true);
        holo1.setCustomName(org.bukkit.ChatColor.translateAlternateColorCodes('&', "&c&l" + deadPlayer.getName() + " 的尸体"));
        
        org.bukkit.entity.ArmorStand holo2 = location.getWorld().spawn(holoLoc, org.bukkit.entity.ArmorStand.class);
        holo2.setVisible(false);
        holo2.setGravity(false);
        holo2.setMarker(true);
        holo2.setCustomNameVisible(true);
        
        // 获取玩家遗言
        com.minecraft.murdermystery.database.PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(deadPlayer.getUniqueId());
        String deathWord = plugin.getDeathWordManager().getDeathWord(0);
        if (stats != null) {
            deathWord = plugin.getDeathWordManager().getDeathWord(stats.getSelectedDeathWord());
        }
        holo2.setCustomName(deathWord);
        
        corpse.setHolograms(holo1, holo2);

        // 游戏中的尸体不自动移除，保留到游戏结束
        // 只在竞技场RESETTING状态时统一清理
        // 配置文件中的duration设置被忽略，以保证烟花效果正常
    }

    /**
     * 自动显示/隐藏尸体任务 - 基于距离和区块加载状态
     */
    private void startCorpseTick() {
        double distanceSquared = Math.pow(viewDistance, 2);
        
        tickTask = new BukkitRunnable() {
            @Override
            public void run() {
                for (CorpseData corpse : corpses.values()) {
                    com.minecraft.murdermystery.arena.Arena arena = corpse.getArena();
                    if (arena == null) continue;
                    
                    Location corpseLoc = corpse.getLocation();
                    
                    // 只遍历同竞技场的玩家
                    for (com.minecraft.murdermystery.arena.GamePlayer gp : arena.getPlayers().values()) {
                        Player player = plugin.getServer().getPlayer(gp.getUuid());
                        if (player == null || !player.isOnline()) continue;
                        
                        Location playerLoc = player.getLocation();
                        boolean isShown = corpse.isShownFor(player);

                        // 不同世界
                        if (!corpseLoc.getWorld().equals(playerLoc.getWorld())) {
                            if (isShown) {
                                hideCorpse(player, corpse);
                            }
                            continue;
                        }

                        // 区块未加载
                        if (!corpseLoc.getWorld().isChunkLoaded(corpseLoc.getBlockX() >> 4, corpseLoc.getBlockZ() >> 4)) {
                            if (isShown) {
                                hideCorpse(player, corpse);
                            }
                            continue;
                        }

                        boolean inRange = corpseLoc.distanceSquared(playerLoc) <= distanceSquared;

                        if (!inRange && isShown) {
                            hideCorpse(player, corpse);
                        } else if (inRange && !isShown) {
                            showCorpse(player, corpse);
                        }
                    }
                }
            }
        };
        tickTask.runTaskTimer(plugin, 20L, 2L);
    }

    /**
     * 显示尸体给玩家
     * 完全使用尸体插件的逻辑 - 对所有版本都使用 ProtocolLib
     */
    private void showCorpse(Player player, CorpseData corpse) {
        corpse.addViewer(player);
        
        int clientVersion = -1;
        try {
            clientVersion = Via.getAPI().getPlayerVersion(player.getUniqueId());
        } catch (Exception e) {
            plugin.getLogger().warning("ViaVersion 未安装或无法获取协议版本");
            return;
        }
        
        boolean is1_14OrNewer = clientVersion >= 477;
        
        try {
            sendPlayerInfo(player, corpse, EnumWrappers.PlayerInfoAction.ADD_PLAYER);
            spawnNamedEntity(player, corpse);
            
            if (is1_14OrNewer) {
                sendMetadataPose(player, corpse);
            } else {
                sendFakeBed(player, corpse);
                sendRawUseBedPacket(player, corpse);
                sendTeleport(player, corpse);
            }
            
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                try {
                    sendPlayerInfo(player, corpse, EnumWrappers.PlayerInfoAction.REMOVE_PLAYER);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }, 20L);
            
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to show corpse: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * 发送玩家信息包（ADD_PLAYER 或 REMOVE_PLAYER）
     * 从尸体插件复制的逻辑
     */
    private void sendPlayerInfo(Player viewer, CorpseData corpse, EnumWrappers.PlayerInfoAction action) {
        try {
            ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
            PacketContainer packet = protocolManager.createPacket(PacketType.Play.Server.PLAYER_INFO);
            packet.getPlayerInfoAction().write(0, action);
            
            WrappedGameProfile profile = new WrappedGameProfile(corpse.getPlayerUuid(), corpse.getPlayerName());
            
            // 添加皮肤纹理（从 TextureProperty 转换）
            if (action == EnumWrappers.PlayerInfoAction.ADD_PLAYER) {
                for (TextureProperty texture : corpse.getTextures()) {
                    profile.getProperties().put("textures", 
                        new com.comphenix.protocol.wrappers.WrappedSignedProperty("textures", texture.getValue(), texture.getSignature()));
                }
            }
            
            com.comphenix.protocol.wrappers.PlayerInfoData data = new com.comphenix.protocol.wrappers.PlayerInfoData(
                profile,
                0,
                EnumWrappers.NativeGameMode.SURVIVAL,
                com.comphenix.protocol.wrappers.WrappedChatComponent.fromText(corpse.getPlayerName())
            );
            
            packet.getPlayerInfoDataLists().write(0, Collections.singletonList(data));
            protocolManager.sendServerPacket(viewer, packet);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to send player info: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * 生成玩家实体
     * 从尸体插件复制的逻辑
     */
    private void spawnNamedEntity(Player viewer, CorpseData corpse) {
        try {
            ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
            PacketContainer packet = protocolManager.createPacket(PacketType.Play.Server.NAMED_ENTITY_SPAWN);
            packet.getIntegers().write(0, corpse.getEntityId());
            packet.getUUIDs().write(0, corpse.getPlayerUuid());
            
            Location loc = corpse.getLocation();
            packet.getDoubles()
                .write(0, loc.getX())
                .write(1, loc.getY())
                .write(2, loc.getZ());
                
            packet.getBytes()
                .write(0, (byte) (loc.getYaw() * 256.0F / 360.0F))
                .write(1, (byte) (loc.getPitch() * 256.0F / 360.0F));
                
            protocolManager.sendServerPacket(viewer, packet);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to spawn named entity: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * 发送实体元数据（Pose=SLEEPING）用于 1.14+
     * 从尸体插件复制的逻辑
     */
    private void sendMetadataPose(Player viewer, CorpseData corpse) {
        try {
            ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
            PacketContainer packet = protocolManager.createPacket(PacketType.Play.Server.ENTITY_METADATA);
            packet.getIntegers().write(0, corpse.getEntityId());
            
            List<com.comphenix.protocol.wrappers.WrappedWatchableObject> watchables = new ArrayList<>();

            // Index 6 is Pose in 1.14+
            Class<?> poseClass = EnumWrappers.getEntityPoseClass();
            com.comphenix.protocol.wrappers.WrappedDataWatcher.Serializer poseSerializer = 
                com.comphenix.protocol.wrappers.WrappedDataWatcher.Registry.get(poseClass);
            com.comphenix.protocol.wrappers.WrappedDataWatcher.WrappedDataWatcherObject poseWatcherObject = 
                new com.comphenix.protocol.wrappers.WrappedDataWatcher.WrappedDataWatcherObject(6, poseSerializer);
            Object nmsPose = EnumWrappers.EntityPose.SLEEPING.toNms();
            
            com.comphenix.protocol.wrappers.WrappedWatchableObject watchable = 
                new com.comphenix.protocol.wrappers.WrappedWatchableObject(poseWatcherObject, nmsPose);
            watchables.add(watchable);
            
            packet.getWatchableCollectionModifier().write(0, watchables);
            protocolManager.sendServerPacket(viewer, packet);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to send metadata pose: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * 发送假床方块
     * 从尸体插件复制的逻辑
     */
    private void sendFakeBed(Player viewer, CorpseData corpse) {
        try {
            ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
            Location bedLoc = corpse.getLocation().clone();
            bedLoc.setY(1); // Bed at Y=1 to hide it
            
            PacketContainer packet = protocolManager.createPacket(PacketType.Play.Server.BLOCK_CHANGE);
            packet.getBlockPositionModifier().write(0, new BlockPosition(
                bedLoc.getBlockX(),
                bedLoc.getBlockY(),
                bedLoc.getBlockZ()
            ));
            
            org.bukkit.block.data.type.Bed bedData = (org.bukkit.block.data.type.Bed) Bukkit.createBlockData(org.bukkit.Material.WHITE_BED);
            bedData.setPart(org.bukkit.block.data.type.Bed.Part.HEAD);
            bedData.setFacing(yawToBlockFace(corpse.getLocation().getYaw()));
            
            packet.getBlockData().write(0, WrappedBlockData.createData(bedData));
            protocolManager.sendServerPacket(viewer, packet);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to send fake bed: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * 传送实体到实际位置
     * 从尸体插件复制的逻辑
     */
    private void sendTeleport(Player viewer, CorpseData corpse) {
        try {
            ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
            PacketContainer packet = protocolManager.createPacket(PacketType.Play.Server.ENTITY_TELEPORT);
            packet.getIntegers().write(0, corpse.getEntityId());
            
            Location loc = corpse.getLocation();
            packet.getDoubles()
                .write(0, loc.getX())
                .write(1, loc.getY())
                .write(2, loc.getZ());
                
            packet.getBytes()
                .write(0, (byte) (loc.getYaw() * 256.0F / 360.0F))
                .write(1, (byte) (loc.getPitch() * 256.0F / 360.0F));
                
            packet.getBooleans().write(0, false);
            protocolManager.sendServerPacket(viewer, packet);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to send teleport: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * 将 yaw 转换为 BlockFace
     */
    private org.bukkit.block.BlockFace yawToBlockFace(float yaw) {
        float normalizedYaw = (yaw % 360 + 360) % 360;
        if (normalizedYaw < 45 || normalizedYaw >= 315) return org.bukkit.block.BlockFace.SOUTH;
        if (normalizedYaw < 135) return org.bukkit.block.BlockFace.WEST;
        if (normalizedYaw < 225) return org.bukkit.block.BlockFace.NORTH;
        return org.bukkit.block.BlockFace.EAST;
    }

    /**
     * 获取 USE_BED 包的 ID（根据协议版本）
     * 从尸体插件复制的映射表
     */
    private int getUseBedPacketId(int protocolVersion) {
        if (protocolVersion >= 461) return -1; // Removed in 1.14 (19w04a)
        if (protocolVersion >= 451) return 0x34;
        if (protocolVersion >= 389) return 0x33;
        if (protocolVersion >= 352) return 0x32;
        if (protocolVersion >= 345) return 0x31;
        if (protocolVersion >= 336) return 0x30;
        if (protocolVersion >= 332) return 0x2F;
        if (protocolVersion >= 318) return 0x30;
        if (protocolVersion >= 86)  return 0x2F;
        if (protocolVersion >= 80)  return 0x30;
        if (protocolVersion >= 67)  return 0x2F;
        return 0x0A; // 1.8 (47) and below
    }

    /**
     * 使用 ViaVersion 发送原生 USE_BED 包
     * 从尸体插件复制的逻辑 - 这是关键！直接发送原生包，绕过 ViaVersion 的协议转换
     */
    private void sendRawUseBedPacket(Player viewer, CorpseData corpse) {
        try {
            int clientVersion = Via.getAPI().getPlayerVersion(viewer.getUniqueId());
            int packetId = getUseBedPacketId(clientVersion);
            
            if (packetId == -1) return; // 1.14+ clients don't use this packet
            
            UserConnection user = Via.getAPI().getConnection(viewer.getUniqueId());
            if (user == null) return;
            
            Location bedLoc = corpse.getLocation().clone();
            bedLoc.setY(1); // Bed at Y=1
            
            ByteBuf buf = Unpooled.buffer();
            
            // Packet ID
            com.viaversion.viaversion.api.type.Types.VAR_INT.writePrimitive(buf, packetId);
            
            // Entity ID
            com.viaversion.viaversion.api.type.Types.VAR_INT.writePrimitive(buf, corpse.getEntityId());
            
            // Block Position (1.8 - 1.13.2 format: X, Y, Z layout)
            long blockPos = ((bedLoc.getBlockX() & 0x3FFFFFFL) << 38) | 
                            ((bedLoc.getBlockY() & 0xFFFL) << 26) | 
                            (bedLoc.getBlockZ() & 0x3FFFFFFL);
            buf.writeLong(blockPos);
            
            user.sendRawPacket(buf);
        } catch (Exception e) {
            plugin.getLogger().warning("Could not send raw USE_BED packet via ViaVersion: " + e.getMessage());
        }
    }

    /**
     * 隐藏尸体
     * 使用 ProtocolLib 发送销毁实体包
     */
    private void hideCorpse(Player player, CorpseData corpse) {
        corpse.removeViewer(player);
        
        try {
            ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
            PacketContainer packet = protocolManager.createPacket(PacketType.Play.Server.ENTITY_DESTROY);
            packet.getIntLists().write(0, Collections.singletonList(corpse.getEntityId()));
            protocolManager.sendServerPacket(player, packet);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to hide corpse: " + e.getMessage());
        }
    }

    /**
     * 移除尸体
     */
    public void removeCorpse(int entityId) {
        CorpseData corpse = corpses.remove(entityId);
        if (corpse == null) return;

        corpse.removeHolograms();

        // 对所有看到尸体的玩家隐藏
        for (Player viewer : new ArrayList<>(corpse.getViewers())) {
            hideCorpse(viewer, corpse);
        }
    }

    /**
     * 移除所有尸体
     */
    public void removeAllCorpses() {
        new ArrayList<>(corpses.keySet()).forEach(this::removeCorpse);
    }

    /**
     * 移除指定竞技场的所有尸体
     * 立即清理，由调用者决定清理时机（通常在竞技场RESETTING状态）
     */
    public void removeCorpsesForArena(com.minecraft.murdermystery.arena.Arena arena) {
        if (arena == null) return;
        
        corpses.entrySet().removeIf(entry -> {
            CorpseData corpse = entry.getValue();
            if (corpse.getArena() == arena) {
                corpse.removeHolograms();
                // 对所有看到尸体的玩家隐藏
                for (Player viewer : new ArrayList<>(corpse.getViewers())) {
                    hideCorpse(viewer, corpse);
                }
                return true;
            }
            return false;
        });
    }

    /**
     * 获取空闲实体ID
     */
    private int getFreeEntityId() {
        int id;
        do {
            id = random.nextInt(Integer.MAX_VALUE);
        } while (corpses.containsKey(id));
        return id;
    }

    /**
     * 关闭管理器
     */
    public void shutdown() {
        if (tickTask != null) {
            tickTask.cancel();
        }
        
        for (int entityId : new ArrayList<>(corpses.keySet())) {
            removeCorpse(entityId);
        }
        
        corpses.clear();
    }
    
    public List<Location> getCorpseLocations(com.minecraft.murdermystery.arena.Arena arena) {
        List<Location> locations = new ArrayList<>();
        for (CorpseData corpse : corpses.values()) {
            if (corpse.getArena() != null && corpse.getArena().equals(arena)) {
                locations.add(corpse.getLocation().clone());
            }
        }
        return locations;
    }

    /**
     * 尸体数据类
     */
    private static class CorpseData {
        private final int entityId;
        private final UUID playerUuid;
        private final String playerName;
        private final Location location;
        private final List<TextureProperty> textures;
        private final Set<Player> viewers = new CopyOnWriteArraySet<>();
        private final com.minecraft.murdermystery.arena.Arena arena;
        private org.bukkit.entity.ArmorStand holoLine1;
        private org.bukkit.entity.ArmorStand holoLine2;

        public CorpseData(int entityId, UUID playerUuid, String playerName, Location location, List<TextureProperty> textures, com.minecraft.murdermystery.arena.Arena arena) {
            this.entityId = entityId;
            this.playerUuid = playerUuid;
            this.playerName = playerName;
            this.location = location;
            this.textures = textures;
            this.arena = arena;
        }

        public void setHolograms(org.bukkit.entity.ArmorStand holo1, org.bukkit.entity.ArmorStand holo2) {
            this.holoLine1 = holo1;
            this.holoLine2 = holo2;
        }
        
        public void removeHolograms() {
            if (holoLine1 != null && holoLine1.isValid()) holoLine1.remove();
            if (holoLine2 != null && holoLine2.isValid()) holoLine2.remove();
        }

        public int getEntityId() {
            return entityId;
        }

        public UUID getPlayerUuid() {
            return playerUuid;
        }

        public String getPlayerName() {
            return playerName;
        }

        public Location getLocation() {
            return location;
        }

        public List<TextureProperty> getTextures() {
            return textures;
        }

        public void addViewer(Player player) {
            viewers.add(player);
        }

        public void removeViewer(Player player) {
            viewers.remove(player);
        }

        public boolean isShownFor(Player player) {
            return viewers.contains(player);
        }

        public Set<Player> getViewers() {
            return viewers;
        }

        public com.minecraft.murdermystery.arena.Arena getArena() {
            return arena;
        }
    }
}
