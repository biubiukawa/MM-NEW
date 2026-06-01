package me.jumper251.replay.replaysystem.replaying;

import com.comphenix.packetwrapper.WrapperPlayServerTickState;
import com.comphenix.packetwrapper.WrapperPlayServerTitle;
import com.comphenix.protocol.wrappers.EnumWrappers.TitleAction;
import com.comphenix.protocol.wrappers.WrappedChatComponent;
import com.comphenix.protocol.wrappers.WrappedGameProfile;
import com.google.gson.Gson;
import me.jumper251.replay.filesystem.*;
import me.jumper251.replay.utils.version.MaterialBridge;
import me.jumper251.replay.utils.ReflectionHelper;
import me.jumper251.replay.utils.VersionUtil;
import me.jumper251.replay.utils.VersionUtil.VersionEnum;
import me.jumper251.replay.utils.fetcher.TextureInfo;
import me.jumper251.replay.replaysystem.utils.entities.INPC;
import me.jumper251.replay.replaysystem.utils.entities.PacketNPC;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.Base64;
import java.util.stream.Collectors;


public class ReplayHelper {

    private final static Gson GSON = new Gson();
    public static HashMap<String, Replayer> replaySessions = new HashMap<>();

    public static ItemStack createItem(ItemConfigOption option) {
        String displayName = ChatColor.translateAlternateColorCodes('&', option.getName());

        ItemStack stack = createItem(option.getMaterial(), displayName, option.getData());


        if (stack.getItemMeta() instanceof SkullMeta) {

            SkullMeta meta = (SkullMeta) stack.getItemMeta();
            if (option.getTexture() != null) {
                setSkullTexture(meta, option.getTexture());
            } else if (option.getOwner() != null) {
                setSkullOwner(meta, option.getOwner());
            }
            meta.setDisplayName(displayName);
            stack.setItemMeta(meta);
        }

        return stack;
    }

    public static ItemStack createItem(Material material, String name, int data) {
        ItemStack stack;
        // 检查版本是否为1.20.5或更高（通过检查Bukkit版本）
        String bukkitVersion = Bukkit.getBukkitVersion();
        boolean is1205OrHigher = false;
        if (bukkitVersion.startsWith("1.")) {
            String[] parts = bukkitVersion.split("\\.");
            if (parts.length >= 2) {
                int minor = Integer.parseInt(parts[1]);
                if (minor > 20) {
                    is1205OrHigher = true;
                } else if (minor == 20 && parts.length >= 3) {
                    int patch = Integer.parseInt(parts[2].split("-")[0]);
                    is1205OrHigher = patch >= 5;
                }
            }
        }
        
        if (is1205OrHigher) {
            stack = new ItemStack(material, 1);
        } else {
            stack = new ItemStack(material, 1, (byte) data);
        }
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        stack.setItemMeta(meta);

        return stack;
    }

    public static ItemStack getPauseItem() {
        return createItem(ItemConfig.getItem(ItemConfigType.PAUSE));
    }

    public static ItemStack getResumeItem() {
        return createItem(ItemConfig.getItem(ItemConfigType.RESUME));
    }

    public static void createTeleporter(Player player, Replayer replayer, int page) {
        List<String> npcNames = new ArrayList<>(replayer.getNPCList().keySet());
        // 对于所有模式，都使用getDisplayName来获取显示名称（包含前缀）
        npcNames = npcNames.stream().map(replayer::getDisplayName).collect(Collectors.toList());
        int size = (int) Math.ceil(npcNames.size() / 9.0) * 9;

        int pageSize = 9 * 6; // 改为6行，支持54个格子
        int pages = (int) Math.ceil((double) size / pageSize);
        if (size <= (9 * 6)) {
            pages = 1;
            pageSize = size;
        }

        List<String> elements = npcNames.subList((page - 1) * pageSize, Math.min(page * pageSize, npcNames.size()));

        int inventorySize = Math.max(54, pages > 1 ? 54 : 54); // 使用54个格子的大箱子
        Inventory inv = Bukkit.createInventory(null, inventorySize, "§7Teleporter");

        int index = 0;

        for (String displayName : elements) {
            // 获取真实名称
            String realName = replayer.resolveRealNameFromDisplayName(displayName);
            
            ItemStack stack;
            // 使用相同的版本检查逻辑
            String bukkitVersion = Bukkit.getBukkitVersion();
            boolean is1205OrHigher = false;
            if (bukkitVersion.startsWith("1.")) {
                String[] parts = bukkitVersion.split("\\.");
                if (parts.length >= 2) {
                    int minor = Integer.parseInt(parts[1]);
                    if (minor > 20) {
                        is1205OrHigher = true;
                    } else if (minor == 20 && parts.length >= 3) {
                        int patch = Integer.parseInt(parts[2].split("-")[0]);
                        is1205OrHigher = patch >= 5;
                    }
                }
            }
            
            if (is1205OrHigher) {
                stack = new ItemStack(MaterialBridge.PLAYER_HEAD.toMaterial(), 1);
            } else {
                stack = new ItemStack(MaterialBridge.PLAYER_HEAD.toMaterial(), 1, (short) 3);
            }
            SkullMeta meta = (SkullMeta) stack.getItemMeta();
            meta.setDisplayName("§6" + displayName);
            
            // 尝试设置正确的皮肤
            INPC npc = replayer.getNPCList().get(realName);
            if (npc != null && npc instanceof PacketNPC) {
                WrappedGameProfile profile = ((PacketNPC) npc).getProfile();
                if (profile != null) {
                    // 尝试从WrappedGameProfile创建PlayerProfile
                    try {
                        // 获取皮肤纹理
                        String textureValue = null;
                        if (profile.getProperties() != null && !profile.getProperties().get("textures").isEmpty()) {
                            textureValue = profile.getProperties().get("textures").iterator().next().getValue();
                        }
                        
                        if (textureValue != null) {
                            // 使用纹理值设置皮肤
                            setSkullTexture(meta, textureValue);
                        } else {
                            setSkullOwner(meta, displayName);
                        }
                    } catch (Exception e) {
                        // 如果设置失败，尝试使用setOwner
                        setSkullOwner(meta, displayName);
                    }
                } else {
                    // 如果没有profile，尝试使用签名数据
                    var signatures = replayer.getUtils().getSignatures();
                    if (signatures != null && signatures.containsKey(realName)) {
                        var signature = signatures.get(realName);
                        if (signature != null) {
                            setSkullTexture(meta, signature.getValue());
                        } else {
                            setSkullOwner(meta, displayName);
                        }
                    } else {
                        setSkullOwner(meta, displayName);
                    }
                }
            } else {
                setSkullOwner(meta, displayName);
            }
            
            stack.setItemMeta(meta);

            inv.setItem(index, stack);

            index++;
        }

        // 添加导航按钮
        if (page < pages) {
            ItemStack nextPage = new ItemStack(Material.ARROW);
            ItemMeta nextMeta = nextPage.getItemMeta();
            nextMeta.setDisplayName(Messages.GUI_TELEPORTER_NEXT_PAGE.getFullMessage());
            nextPage.setItemMeta(nextMeta);
            inv.setItem(53, nextPage); // 最后一格
        }
        if (page > 1) {
            ItemStack previousPage = new ItemStack(Material.ARROW);
            ItemMeta previousMeta = previousPage.getItemMeta();
            previousMeta.setDisplayName(Messages.GUI_TELEPORTER_PREVIOUS_PAGE.getFullMessage());
            previousPage.setItemMeta(previousMeta);
            inv.setItem(45, previousPage); // 倒数第二行第一格
        }


        player.openInventory(inv);
    }


    public static void sendTitle(Player player, String title, String subTitle, int stay) {
        if (VersionUtil.isAbove(VersionEnum.V1_17)) {
            ReflectionHelper.getInstance().sendTitle(player, title, subTitle, 0, stay, 20);
            return;
        }

        WrapperPlayServerTitle packet = new WrapperPlayServerTitle();
        packet.setAction(TitleAction.TIMES);
        packet.setStay(stay);
        packet.setFadeIn(0);
        packet.setFadeOut(20);

        packet.sendPacket(player);

        if (subTitle != null) {
            WrapperPlayServerTitle sub = new WrapperPlayServerTitle();
            sub.setAction(TitleAction.SUBTITLE);
            sub.setTitle(WrappedChatComponent.fromText(subTitle));

            sub.sendPacket(player);
        }

        WrapperPlayServerTitle titlePacket = new WrapperPlayServerTitle();
        titlePacket.setAction(TitleAction.TITLE);
        titlePacket.setTitle(title != null ? WrappedChatComponent.fromText(title) : WrappedChatComponent.fromText(""));

        titlePacket.sendPacket(player);


    }

    public static boolean isInRange(Location loc1, Location loc2) {
        return loc1.getWorld().getName().equals(loc2.getWorld().getName()) && (loc1.distance(loc2) <= 48D);
    }

    public static void setSkullTexture(SkullMeta meta, String texture) {
        if (meta == null || texture == null || texture.isEmpty()) {
            return;
        }

        String input = texture.trim();

        URL skinUrl = null;

        if (input.startsWith("http://") || input.startsWith("https://")) {
            try {
                skinUrl = new URL(input);
            } catch (Exception ignored) {
            }
        } else {
            String json = input;
            try {
                if (!json.startsWith("{")) {
                    json = new String(Base64.getDecoder().decode(input), StandardCharsets.UTF_8);
                }

                TextureInfo info = GSON.fromJson(json, TextureInfo.class);
                if (info != null && info.getTextures() != null && info.getTextures().getSkin() != null) {
                    skinUrl = info.getTextures().getSkin().getUrl();
                }
            } catch (Exception ignored) {
            }

            if (skinUrl == null) {
                try {
                    skinUrl = new URL("https://textures.minecraft.net/texture/" + input);
                } catch (Exception ignored) {
                }
            }
        }

        if (skinUrl == null) {
            return;
        }

        // 1.19+ 使用新的 PlayerProfile API
        if (VersionUtil.isAbove(VersionUtil.VersionEnum.V1_19)) {
            PlayerProfile profile = Bukkit.createPlayerProfile(UUID.nameUUIDFromBytes(("kr:" + skinUrl).getBytes(StandardCharsets.UTF_8)), "KReplay");
            PlayerTextures textures = profile.getTextures();
            textures.setSkin(skinUrl);
            profile.setTextures(textures);

            meta.setOwnerProfile(profile);
            try {
                meta.getClass().getMethod("setPlayerProfile", PlayerProfile.class).invoke(meta, profile);
            } catch (Exception ignored) {
            }
        } else {
            // 1.18.2 及以下版本使用反射设置纹理
            try {
                // 获取 SkullMeta 的 CraftMetaSkull 实现
                Object craftMetaSkull = meta;
                
                // 创建 GameProfile 对象
                Class<?> gameProfileClass = Class.forName("com.mojang.authlib.GameProfile");
                Object gameProfile = gameProfileClass.getConstructor(UUID.class, String.class)
                    .newInstance(UUID.nameUUIDFromBytes(("kr:" + skinUrl).getBytes(StandardCharsets.UTF_8)), "KReplay");
                
                // 设置属性
                Class<?> propertyClass = Class.forName("com.mojang.authlib.properties.Property");
                
                // 创建纹理属性
                Object property = propertyClass.getConstructor(String.class, String.class).newInstance("textures", input);
                
                // 设置属性到 GameProfile
                Object properties = gameProfileClass.getMethod("getProperties").invoke(gameProfile);
                properties.getClass().getMethod("put", Object.class, Object.class).invoke(properties, "textures", property);
                
                // 通过反射设置 profile
                Class<?> craftMetaSkullClass = craftMetaSkull.getClass();
                try {
                    java.lang.reflect.Field profileField = craftMetaSkullClass.getDeclaredField("profile");
                    profileField.setAccessible(true);
                    profileField.set(craftMetaSkull, gameProfile);
                } catch (NoSuchFieldException e) {
                    // 尝试其他可能的字段名
                    try {
                        java.lang.reflect.Field gameProfileField = craftMetaSkullClass.getDeclaredField("gameProfile");
                        gameProfileField.setAccessible(true);
                        gameProfileField.set(craftMetaSkull, gameProfile);
                    } catch (NoSuchFieldException e2) {
                        // 如果都找不到，尝试通过方法设置
                        try {
                            craftMetaSkullClass.getMethod("setProfile", gameProfileClass).invoke(craftMetaSkull, gameProfile);
                        } catch (Exception e3) {
                            // 最后尝试使用 setOwner 方法（虽然不会显示自定义纹理）
                            setSkullOwner(meta, "KReplay");
                        }
                    }
                }
            } catch (Exception e) {
                // 如果所有方法都失败，至少设置一个名称
                setSkullOwner(meta, "KReplay");
            }
        }
    }

    public static void sendClientPause(Player player, boolean pause) {
        if (VersionUtil.isBelow(VersionEnum.V1_21) || !ConfigManager.USE_MODERN_PAUSE) {
            return;
        }

        WrapperPlayServerTickState packet = new WrapperPlayServerTickState();
        packet.setTickRate(20f);
        packet.setFrozen(pause);

        packet.sendPacket(player);
    }

    @SuppressWarnings("deprecation")
    private static void setSkullOwner(SkullMeta meta, String name) {
        meta.setOwner(name);
    }

}
