package me.jumper251.replay.filesystem;

import me.jumper251.replay.ReplaySystem;
import me.jumper251.replay.utils.LogUtils;
import me.jumper251.replay.utils.version.MaterialBridge;
import me.jumper251.replay.utils.VersionUtil;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class ItemConfig {


    private static final Map<String, String> FIXES = new HashMap<>();

    public static File file;

    public static FileConfiguration cfg;

    public static HashMap<ItemConfigType, ItemConfigOption> items = new HashMap<>();

    static {
        FIXES.put("SKULL_ITEM", "PLAYER_HEAD");
        FIXES.put("WOOD_DOOR", "OAK_DOOR");
        FIXES.put("WATCH", "CLOCK");
    }
    
    /**
     * 从resources复制文件到插件目录
     * @param resourcePath 资源文件路径
     * @param file 目标文件
     */
    private static void saveResource(String resourcePath, File file) {
        if (file.exists()) return;

		try {
			ReplaySystem.getInstance().saveResource(resourcePath, false);
			LogUtils.log("Created default items file: " + file.getName());
		} catch (Exception e) {
			LogUtils.log("Could not save " + file.getName() + ": " + e.getMessage());
		}
    }

    public static void loadConfig() {
        // 初始化文件对象
        file = new File(ReplaySystem.getInstance().getDataFolder(), "items.yml");
        cfg = YamlConfiguration.loadConfiguration(file);
        
        // 如果配置文件不存在，从resources复制
        if (!file.exists()) {
            saveResource("items.yml", file);
            cfg = YamlConfiguration.loadConfiguration(file);
        }
        
        addDefaults();

		// 如果复制仍然失败（例如资源不存在），则回退到旧的默认生成逻辑
		if (!file.exists()) {
            for (ItemConfigType type : items.keySet()) {
                String name = type.name().toLowerCase();
                ItemConfigOption item = items.get(type);

                cfg.set("items." + name + ".name", item.getName());
                cfg.set("items." + name + ".id", item.getMaterial().name() + (item.getData() != 0 ? ":" + item.getData() : ""));
                cfg.set("items." + name + ".slot", item.getSlot());

                if (item.getOwner() != null) {
                    cfg.set("items." + name + ".owner", item.getOwner());
                }

                if (item.getTexture() != null) {
                    cfg.set("items." + name + ".texture", item.getTexture());
                }

                cfg.set("items." + name + ".enabled", item.isEnabled());

            }

            try {
                cfg.save(file);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }


    public static void loadData() {
        boolean updated = false;
        for (ItemConfigType type : ItemConfigType.values()) {
            String name = type.name().toLowerCase();

            ItemConfigOption defaultOption = items.get(type);

            String path = "items." + name;

            if (!cfg.contains(path) && defaultOption != null) {
                cfg.set(path + ".name", defaultOption.getName());
                cfg.set(path + ".id", defaultOption.getMaterial().name() + (defaultOption.getData() != 0 ? ":" + defaultOption.getData() : ""));
                cfg.set(path + ".slot", defaultOption.getSlot());

                if (defaultOption.getOwner() != null) {
                    cfg.set(path + ".owner", defaultOption.getOwner());
                }

                if (defaultOption.getTexture() != null) {
                    cfg.set(path + ".texture", defaultOption.getTexture());
                }

                cfg.set(path + ".enabled", defaultOption.isEnabled());
                updated = true;
            }

            String displayName = cfg.getString(path + ".name", defaultOption != null ? defaultOption.getName() : null);
            String owner = cfg.getString(path + ".owner", defaultOption != null ? defaultOption.getOwner() : null);
            String texture = cfg.getString(path + ".texture", defaultOption != null ? defaultOption.getTexture() : null);

			if (VersionUtil.isAbove(VersionUtil.VersionEnum.V1_18)
					&& (type == ItemConfigType.FORWARD || type == ItemConfigType.BACKWARD || type == ItemConfigType.PAUSE)
					&& (texture == null || texture.isEmpty())
					&& defaultOption != null
					&& defaultOption.getTexture() != null) {
				texture = defaultOption.getTexture();
				cfg.set(path + ".texture", texture);
				updated = true;
			}
            String matString = cfg.getString(path + ".id", defaultOption != null ? defaultOption.getMaterial().name() : Material.STONE.name());
            matString = matString != null ? matString.toUpperCase() : Material.STONE.name();
            int slot = cfg.getInt(path + ".slot", defaultOption != null ? defaultOption.getSlot() : 0);
            boolean enabled = cfg.getBoolean(path + ".enabled", defaultOption == null || defaultOption.isEnabled());

            int data = 0;
            if (matString.contains(":")) {
                String[] split = matString.split(":");
                matString = split[0];
                data = Integer.valueOf(split[1]);
            }

            Material material = Material.STONE;

            if (VersionUtil.isAbove(VersionUtil.VersionEnum.V1_13) && FIXES.containsKey(matString)) {
                matString = FIXES.get(matString);
            }
            try {
                material = Material.valueOf(matString);
            } catch (Exception e) {
                LogUtils.log("Could not load item " + name + " with material " + matString);
            }

            items.put(type, new ItemConfigOption(material, displayName, slot, owner, data, texture).enable(enabled));

        }

        if (updated) {
            try {
                cfg.save(file);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }


    public static ItemConfigOption getItem(ItemConfigType type) {
        return items.get(type);
    }

    public static ItemConfigType getByIdAndName(Material material, String name) {
        for (ItemConfigType type : items.keySet()) {
            ItemConfigOption option = items.get(type);

            if (option.getMaterial() == material && option.getName().equals(name)) return type;
        }
        return null;
    }

    private static void addDefaults() {
        // ========== 回放控制物品配置 ==========
        // 传送物品 - 用于快速移动
        items.put(ItemConfigType.TELEPORT, new ItemConfigOption(Material.COMPASS, "&7传送", 0));
        // 测量工具 - 用于测量距离
        items.put(ItemConfigType.MEASURE, new ItemConfigOption(Material.STICK, "&7测量工具", 2));
        // 速度控制 - 右键减速，左键加速
        items.put(ItemConfigType.SPEED, new ItemConfigOption(MaterialBridge.CLOCK.toMaterial(), "&c减速 &8[&e右键&8] &a加速 &8[&e左键&8]", 1));
        // 离开回放 - 退出当前回放
        items.put(ItemConfigType.LEAVE, new ItemConfigOption(MaterialBridge.OAK_DOOR.toMaterial(), "&7离开回放", 8));
        // 继续播放 - 从暂停状态继续
        items.put(ItemConfigType.RESUME, new ItemConfigOption(Material.SLIME_BLOCK, "&a继续", 4));
        // 查看库存 - 查看回放中的玩家背包
        items.put(ItemConfigType.INVENTORY, new ItemConfigOption(Material.CHEST, "&e查看库存", 6));

        // ========== 头颅控制物品（1.18+支持自定义纹理） ==========
        if (VersionUtil.isAbove(VersionUtil.VersionEnum.V1_18)) {
            // 前进按钮 - 跳转10秒
            items.put(ItemConfigType.FORWARD, new ItemConfigOption(MaterialBridge.PLAYER_HEAD.toMaterial(), "&a» &e前进10秒", 5, "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZDM0ZWYwNjM4NTM3MjIyYjIwZjQ4MDY5NGRhZGMwZjg1ZmJlMDc1OWQ1ODFhYTdmY2RmMmU0MzEzOTM3NzE1OCJ9fX0="));
            // 后退按钮 - 后退10秒
            items.put(ItemConfigType.BACKWARD, new ItemConfigOption(MaterialBridge.PLAYER_HEAD.toMaterial(), "&c« &e后退10秒", 3, "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZjdhYWNhZDE5M2UyMjI2OTcxZWQ5NTMwMmRiYTQzMzQzOGJlNDY0NGZiYWI1ZWJmODE4MDU0MDYxNjY3ZmJlMiJ9fX0="));
            // 暂停按钮 - 暂停回放
            items.put(ItemConfigType.PAUSE, new ItemConfigOption(MaterialBridge.PLAYER_HEAD.toMaterial(), "&c暂停", 4, "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHBzOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzM4NTFjZmI2NzE3Nzk1OTc0ZDMyMmU3YmI2OThlOWFiNTdlMWUwZTIyOTUwNDg2YTY5OWM4MThlMDJlOTBiMjkifX19"));
        } else {
            // 旧版本兼容 - 使用默认头颅皮肤
            items.put(ItemConfigType.FORWARD, new ItemConfigOption(MaterialBridge.PLAYER_HEAD.toMaterial(), "&a» &e前进10秒", 5, "MHF_ArrowRight", 3));
            items.put(ItemConfigType.BACKWARD, new ItemConfigOption(MaterialBridge.PLAYER_HEAD.toMaterial(), "&c« &e后退10秒", 3, "MHF_ArrowLeft", 3));
            items.put(ItemConfigType.PAUSE, new ItemConfigOption(MaterialBridge.PLAYER_HEAD.toMaterial(), "&c暂停", 4, "Push_red_button", 3));
        }
    }


}
