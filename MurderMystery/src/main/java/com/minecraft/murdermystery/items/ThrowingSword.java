package com.minecraft.murdermystery.items;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import org.bukkit.*;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ThrowingSword {
    private final MurderMysteryPlugin plugin;
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private static final long COOLDOWN_TIME = 5000;

    public ThrowingSword(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isOnCooldown(Player player) {
        if (!cooldowns.containsKey(player.getUniqueId())) {
            return false;
        }
        
        long timeLeft = cooldowns.get(player.getUniqueId()) - System.currentTimeMillis();
        return timeLeft > 0;
    }

    public int getCooldownSeconds(Player player) {
        if (!cooldowns.containsKey(player.getUniqueId())) {
            return 0;
        }
        
        long timeLeft = cooldowns.get(player.getUniqueId()) - System.currentTimeMillis();
        return timeLeft > 0 ? (int) Math.ceil(timeLeft / 1000.0) : 0;
    }

    public void throwSword(Player player) {
        if (isOnCooldown(player)) {
            int seconds = getCooldownSeconds(player);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', 
                plugin.getConfigManager().getMessage("actionbar.cooldown")
                    .replace("{seconds}", String.valueOf(seconds))));
            return;
        }
        
        // 获取玩家当前选择的刀具材料
        com.minecraft.murdermystery.database.PlayerStats stats = plugin.getArenaManager().getPlayerStatsCache(player.getUniqueId());
        String knifeId = stats != null ? stats.getSelectedKnife() : "IRON_SWORD";
        com.minecraft.murdermystery.game.KnifeManager.KnifeType knife = plugin.getKnifeManager().getKnifeType(knifeId);
        Material knifeMaterial = knife != null ? knife.getMaterial() : Material.IRON_SWORD;

        cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + COOLDOWN_TIME);

        Location eyeLocation = player.getEyeLocation();
        Vector direction = eyeLocation.getDirection();
        float pitch = eyeLocation.getPitch();
        
        double speed = plugin.getConfigManager().getMainConfig().getDouble("Sword.Speed", 0.65);
        int maxDistance = plugin.getConfigManager().getMainConfig().getInt("Sword.Range", 20);
        double hitRadius = plugin.getConfigManager().getMainConfig().getDouble("Sword.HitRadius", 0.5);

        // 生成位置
        Location spawnLoc = eyeLocation.clone().add(direction.clone().multiply(1.5));
        
        ArmorStand armorStand = player.getWorld().spawn(spawnLoc, ArmorStand.class);
        
        armorStand.setVisible(false);
        armorStand.setGravity(false);
        armorStand.setMarker(true);
        armorStand.setSmall(true);
        armorStand.setInvulnerable(true);
        armorStand.setBasePlate(false);
        armorStand.setArms(true);
        armorStand.setRemoveWhenFarAway(true);
        
        ItemStack sword = new ItemStack(knifeMaterial);
        armorStand.setItemInHand(sword);
        
        // 使用成熟插件的旋转模型 - 让剑水平飞行
        armorStand.setRightArmPose(new EulerAngle(
            Math.toRadians(350.0),           // X轴旋转 (让剑尖向前)
            Math.toRadians(pitch * -1.0),      // Y轴旋转 (基于玩家俯仰角)
            Math.toRadians(90.0)               // Z轴旋转 (让剑水平)
        ));

        // 计算剑尖位置 (用于碰撞检测)
        Vector offset = direction.clone().multiply(0.8); // 剑尖在盔甲架前方0.8格
        Location swordTipLoc = spawnLoc.clone().add(offset);

        new BukkitRunnable() {
            int ticks = 0;
            final int maxTicks = (int) (maxDistance / speed);
            Location currentLoc = armorStand.getLocation().clone();
            Location currentSwordTip = swordTipLoc.clone();
            
            @Override
            public void run() {
                if (ticks >= maxTicks || !armorStand.isValid()) {
                    armorStand.remove();
                    if (player.isOnline() && plugin.getArenaManager().getGamePlayer(player.getUniqueId()) != null) {
                        returnMurdererSword(player);
                    }
                    cancel();
                    return;
                }

                // 移动剑
                currentLoc.add(direction.clone().multiply(speed));
                currentSwordTip.add(direction.clone().multiply(speed));
                armorStand.teleport(currentLoc);
                
                // 粒子效果
                currentLoc.getWorld().spawnParticle(
                    Particle.CRIT,
                    currentLoc,
                    3,
                    0.1, 0.1, 0.1,
                    0.01
                );

                // 检测击中玩家 (使用剑尖位置)
                boolean hitValidTarget = false;
                for (Entity entity : currentSwordTip.getWorld().getNearbyEntities(currentSwordTip, hitRadius, hitRadius, hitRadius)) {
                    if (entity instanceof Player) {
                        Player target = (Player) entity;
                        if (target.equals(player)) continue;
                        if (target.getGameMode() == GameMode.SPECTATOR) continue;
                        
                        // 检查目标是否为旁观者角色
                        com.minecraft.murdermystery.arena.GamePlayer targetGP = plugin.getArenaManager().getGamePlayer(target.getUniqueId());
                        if (targetGP != null && targetGP.getRole() == com.minecraft.murdermystery.arena.Role.SPECTATOR) continue;
                        
                        // 如果是有效的非旁观者目标，造成伤害
                        target.damage(100.0, player);
                        target.setVelocity(direction.clone().multiply(0.5).setY(0.3));
                        
                        currentSwordTip.getWorld().spawnParticle(
                            Particle.BLOCK_CRACK,
                            currentLoc,
                            20,
                            0.5, 0.5, 0.5,
                            0.1,
                            Material.REDSTONE_BLOCK.createBlockData()
                        );
                        
                        currentSwordTip.getWorld().playSound(currentSwordTip, Sound.ENTITY_PLAYER_HURT, 1.0f, 1.0f);
                        
                        hitValidTarget = true;
                        break;
                    }
                }
                
                if (hitValidTarget) {
                    cancel();
                    armorStand.remove();
                    if (player.isOnline() && plugin.getArenaManager().getGamePlayer(player.getUniqueId()) != null) {
                        returnMurdererSword(player);
                    }
                    return;
                }

                // 检测撞墙
                if (currentLoc.getBlock().getType().isSolid()) {
                    cancel();
                    armorStand.remove();
                    if (player.isOnline() && plugin.getArenaManager().getGamePlayer(player.getUniqueId()) != null) {
                        returnMurdererSword(player);
                    }
                    
                    currentLoc.getWorld().playSound(currentLoc, Sound.BLOCK_ANVIL_LAND, 0.5f, 1.5f);
                    return;
                }
                
                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 1L);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1.0f, 0.8f);
        
        player.getInventory().remove(knifeMaterial);
    }

    private void returnMurdererSword(Player player) {
        com.minecraft.murdermystery.arena.GamePlayer gp = plugin.getArenaManager().getGamePlayer(player.getUniqueId());
        if (gp != null && gp.getArena() != null && gp.getArena().getState().isGameActive()) {
            ItemStack sword = plugin.getGameItemManager().createMurdererSword(player);
            player.getInventory().addItem(sword);
        }
    }
}
