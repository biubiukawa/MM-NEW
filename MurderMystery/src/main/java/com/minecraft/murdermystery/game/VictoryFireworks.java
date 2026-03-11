package com.minecraft.murdermystery.game;

import com.minecraft.murdermystery.MurderMysteryPlugin;
import com.minecraft.murdermystery.arena.Arena;
import com.minecraft.murdermystery.arena.GamePlayer;
import com.minecraft.murdermystery.arena.Role;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class VictoryFireworks {
    private final MurderMysteryPlugin plugin;
    private final Random random;

    public VictoryFireworks(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
        this.random = new Random();
    }

    public void celebrateGoodGuysVictory(Arena arena) {
        List<Location> fireworkLocations = new ArrayList<>();
        
        for (GamePlayer gp : arena.getPlayers().values()) {
            if (gp.isAlive() && (gp.getRole() == Role.INNOCENT || gp.getRole() == Role.DETECTIVE)) {
                Player player = plugin.getServer().getPlayer(gp.getUuid());
                if (player != null && player.isOnline()) {
                    fireworkLocations.add(player.getLocation().clone());
                }
            }
        }
        
        if (fireworkLocations.isEmpty()) {
            return;
        }
        
        int endingCountdown = plugin.getConfigManager().getMainConfig().getInt("PostGame.EndingCountdown", 15);
        // 让烟花的时间是倒计时的一半，且最多不超过 10 秒（对应20次发射，每次0.5秒）
        int fireworksDurationSeconds = Math.min(10, Math.max(3, endingCountdown / 2));
        int totalExecutions = fireworksDurationSeconds * 2; // 每0.5秒一次
        
        launchFireworksSequence(fireworkLocations, getGoodGuysColors(), totalExecutions, 2);
    }

    public void celebrateMurdererVictory(Arena arena) {
        List<Location> fireworkLocations = new ArrayList<>();
        
        for (GamePlayer gp : arena.getPlayers().values()) {
            if (gp.isAlive() && gp.getRole() == Role.MURDERER) {
                Player player = plugin.getServer().getPlayer(gp.getUuid());
                if (player != null && player.isOnline()) {
                    fireworkLocations.add(player.getLocation().clone());
                }
            }
        }
        
        if (plugin.getCorpseManager() != null) {
            List<Location> corpseLocations = plugin.getCorpseManager().getCorpseLocations(arena);
            fireworkLocations.addAll(corpseLocations);
        }
        
        if (fireworkLocations.isEmpty()) {
            return;
        }
        
        int endingCountdown = plugin.getConfigManager().getMainConfig().getInt("PostGame.EndingCountdown", 15);
        int fireworksDurationSeconds = Math.min(10, Math.max(3, endingCountdown / 2));
        int totalExecutions = fireworksDurationSeconds * 2; 
        
        launchFireworksSequence(fireworkLocations, getMurdererColors(), totalExecutions, 2);
    }

    private void launchFireworksSequence(List<Location> locations, Color[] colors, int totalTicks, int maxFireworksPerWave) {
        new BukkitRunnable() {
            int ticksElapsed = 0;

            @Override
            public void run() {
                if (ticksElapsed >= totalTicks) {
                    cancel();
                    return;
                }

                // 每次发射1-2个烟花，避免过于密集
                int fireworkCount = random.nextInt(maxFireworksPerWave) + 1;
                for (int i = 0; i < fireworkCount; i++) {
                    Location baseLocation = locations.get(random.nextInt(locations.size()));
                    Location fireworkLocation = baseLocation.clone().add(
                        random.nextDouble() * 6 - 3,  // 扩大范围到±3格
                        random.nextDouble() * 3,      // 高度0-3格
                        random.nextDouble() * 6 - 3   // 扩大范围到±3格
                    );
                    
                    launchFirework(fireworkLocation, colors);
                }

                ticksElapsed++;
            }
        }.runTaskTimer(plugin, 0L, 10L);  // 每10个tick（0.5秒）发射一次
    }

    private void launchFirework(Location location, Color[] colors) {
        Firework firework = (Firework) location.getWorld().spawnEntity(location, EntityType.FIREWORK);
        FireworkMeta meta = firework.getFireworkMeta();

        FireworkEffect.Type[] types = {
            FireworkEffect.Type.BALL,
            FireworkEffect.Type.BALL_LARGE,
            FireworkEffect.Type.STAR,
            FireworkEffect.Type.BURST,
            FireworkEffect.Type.CREEPER
        };

        Color primaryColor = colors[random.nextInt(colors.length)];
        Color fadeColor = colors[random.nextInt(colors.length)];

        FireworkEffect effect = FireworkEffect.builder()
            .with(types[random.nextInt(types.length)])
            .withColor(primaryColor)
            .withFade(fadeColor)
            .flicker(random.nextBoolean())
            .trail(random.nextBoolean())
            .build();

        meta.addEffect(effect);
        meta.setPower(random.nextInt(2) + 1);
        firework.setFireworkMeta(meta);
    }

    private Color[] getGoodGuysColors() {
        return new Color[] {
            Color.LIME,
            Color.GREEN,
            Color.AQUA,
            Color.BLUE,
            Color.YELLOW,
            Color.WHITE
        };
    }

    private Color[] getMurdererColors() {
        return new Color[] {
            Color.RED,
            Color.MAROON,
            Color.ORANGE,
            Color.BLACK,
            Color.GRAY,
            Color.PURPLE
        };
    }
}
