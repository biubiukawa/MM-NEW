package com.minecraft.murdermystery;

import com.minecraft.murdermystery.api.MurderMysteryAPI;
import com.minecraft.murdermystery.arena.ArenaManager;
import com.minecraft.murdermystery.commands.CommandManager;
import com.minecraft.murdermystery.config.ConfigManager;
import com.minecraft.murdermystery.corpse.CorpseManager;
import com.minecraft.murdermystery.database.DatabaseManager;
import com.minecraft.murdermystery.game.GameEndManager;
import com.minecraft.murdermystery.game.GoldSpawnManager;
import com.minecraft.murdermystery.game.ScoreboardManager;
import com.minecraft.murdermystery.gui.GUIManager;
import com.minecraft.murdermystery.integration.CloudNetIntegration;
import com.minecraft.murdermystery.integration.PlaceholderAPIIntegration;
import com.minecraft.murdermystery.items.GameItemManager;
import com.minecraft.murdermystery.items.ThrowingSword;
import com.minecraft.murdermystery.listeners.GameListener;
import com.minecraft.murdermystery.listeners.GoldListener;
import com.minecraft.murdermystery.listeners.PlayerListener;
import com.minecraft.murdermystery.redis.RedisManager;
import com.minecraft.murdermystery.setup.SetupToolManager;
import com.minecraft.murdermystery.special.SpecialItemManager;
import com.minecraft.murdermystery.utils.Logger;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

@Getter
public class MurderMysteryPlugin extends JavaPlugin {

    private static MurderMysteryPlugin instance;
    
    private ConfigManager configManager;
    private DatabaseManager databaseManager;
    private RedisManager redisManager;
    private ArenaManager arenaManager;
    private CommandManager commandManager;
    private GUIManager guiManager;
    private CloudNetIntegration cloudNetIntegration;
    private MurderMysteryAPI api;
    
    private GameItemManager gameItemManager;
    private ThrowingSword throwingSword;
    private CorpseManager corpseManager;
    private GameEndManager gameEndManager;
    private com.minecraft.murdermystery.game.DeathWordManager deathWordManager;
    private GoldSpawnManager goldSpawnManager;
    private ScoreboardManager scoreboardManager;
    private SetupToolManager setupToolManager;
    private SpecialItemManager specialItemManager;
    private com.minecraft.murdermystery.reward.RewardManager rewardManager;
    private com.minecraft.murdermystery.game.KnifeManager knifeManager;
    private com.minecraft.murdermystery.gui.ShopGUI shopGUI;
    private com.minecraft.murdermystery.gui.KnifeShopGUI knifeShopGUI;
    private com.minecraft.murdermystery.game.VictoryFireworks victoryFireworks;
    
    private String serverName;
    private boolean isLobbyServer;
    private boolean isArenaServer;

    @Override
    public void onEnable() {
        instance = this;
        
        Logger.info("===========================================");
        Logger.info("  MurderMystery Plugin Loading...  ");
        Logger.info("  Version: " + getDescription().getVersion());
        Logger.info("===========================================");
        
        if (!setupPlugin()) {
            Logger.error("Failed to setup plugin! Disabling...");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        
        Logger.info("===========================================");
        Logger.info("  MurderMystery Plugin Enabled Successfully!");
        Logger.info("  Server Type: " + (isLobbyServer ? "LOBBY" : isArenaServer ? "ARENA" : "STANDALONE"));
        Logger.info("  Server Name: " + serverName);
        Logger.info("===========================================");
    }

    @Override
    public void onDisable() {
        Logger.info("===========================================");
        Logger.info("  MurderMystery Plugin Disabling...  ");
        Logger.info("===========================================");
        
        if (guiManager != null) {
            guiManager.closeAll();
        }
        
        if (corpseManager != null) {
            corpseManager.shutdown();
        }
        
        if (arenaManager != null) {
            arenaManager.shutdown();
        }
        
        if (redisManager != null) {
            redisManager.shutdown();
        }
        
        if (databaseManager != null) {
            databaseManager.shutdown();
        }
        
        Logger.info("===========================================");
        Logger.info("  MurderMystery Plugin Disabled!");
        Logger.info("===========================================");
    }

    private boolean setupPlugin() {
        try {
            configManager = new ConfigManager(this);
            configManager.loadConfigs();
            Logger.success("Configuration loaded successfully!");
            
            detectServerType();
            Logger.info("Server type detected: " + (isLobbyServer ? "LOBBY" : isArenaServer ? "ARENA" : "STANDALONE"));
            
            databaseManager = new DatabaseManager(this);
            if (databaseManager.connect()) {
                Logger.success("Database connected successfully!");
            } else {
                Logger.error("Database connection failed or is disabled! Plugin requires database to function.");
                return false;
            }
            
            redisManager = new RedisManager(this);
            if (redisManager.connect()) {
                Logger.success("Redis connected successfully!");
            } else {
                Logger.error("Redis connection failed or is disabled! Plugin requires Redis to function.");
                return false;
            }
            
            arenaManager = new ArenaManager(this);
            arenaManager.initialize();
            Logger.success("Arena Manager initialized!");
            
            guiManager = new GUIManager(this);
            Logger.success("GUI Manager initialized!");
            
            gameItemManager = new GameItemManager(this);
            throwingSword = new ThrowingSword(this);
            
            // 初始化CorpseManager，需要PacketEvents支持
            if (getServer().getPluginManager().getPlugin("packetevents") != null) {
                try {
                    corpseManager = new CorpseManager(this);
                    Logger.success("CorpseManager initialized with PacketEvents support!");
                } catch (NoClassDefFoundError e) {
                    Logger.warning("PacketEvents found but classes not loaded. Corpse system disabled.");
                    corpseManager = null;
                }
            } else {
                Logger.warning("PacketEvents not found! Corpse system will be disabled.");
                corpseManager = null;
            }
            
            deathWordManager = new com.minecraft.murdermystery.game.DeathWordManager(this);
            knifeManager = new com.minecraft.murdermystery.game.KnifeManager(this);
            gameEndManager = new GameEndManager(this);
            goldSpawnManager = new GoldSpawnManager(this);
            scoreboardManager = new ScoreboardManager(this);
            setupToolManager = new SetupToolManager(this);
            specialItemManager = new SpecialItemManager(this);
            rewardManager = new com.minecraft.murdermystery.reward.RewardManager(this);
            shopGUI = new com.minecraft.murdermystery.gui.ShopGUI(this);
            knifeShopGUI = new com.minecraft.murdermystery.gui.KnifeShopGUI(this);
            victoryFireworks = new com.minecraft.murdermystery.game.VictoryFireworks(this);
            Logger.success("Game managers initialized!");
            
            commandManager = new CommandManager(this);
            commandManager.registerCommands();
            Logger.success("Commands registered!");
            
            registerListeners();
            Logger.success("Event listeners registered!");
            
            if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
                new PlaceholderAPIIntegration(this).register();
                Logger.success("PlaceholderAPI integration enabled!");
            }
            
            api = new MurderMysteryAPI(this);
            Logger.success("API initialized!");

            getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");
            Logger.success("BungeeCord messaging channel registered!");
            
            // 如果当前是大厅服务器，启动心跳发布任务
            if (isLobbyServer) {
                startLobbyHeartbeatTask();
            }
            
            return true;
        } catch (Exception e) {
            Logger.error("Error during plugin setup: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    private void detectServerType() {
        cloudNetIntegration = new CloudNetIntegration(this);
        serverName = cloudNetIntegration.getServiceName();
        
        if (serverName == null || serverName.equals("unknown")) {
            serverName = configManager.getMainConfig().getString("Server.Name", "server-1");
            Logger.warning("Could not detect CloudNet service name, using configured name: " + serverName);
        }
        
        String lobbyPattern = configManager.getMainConfig().getString("Server.LobbyPattern", "(?i)lobby-.*");
        String arenaPattern = configManager.getMainConfig().getString("Server.ArenaPattern", "(?i)arena-.*");
        
        isLobbyServer = serverName.matches(lobbyPattern);
        isArenaServer = serverName.matches(arenaPattern);
        
        if (!isLobbyServer && !isArenaServer) {
            Logger.warning("Server name '" + serverName + "' doesn't match lobby or arena pattern!");
            Logger.warning("Running in STANDALONE mode.");
        }
    }

    private void startLobbyHeartbeatTask() {
        // 立即发布一次心跳
        if (redisManager != null && redisManager.isConnected()) {
            redisManager.publishLobbyHeartbeat();
            Logger.success("Lobby server heartbeat published to Redis!");
        }
        
        // 每 30 秒发布一次心跳
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, () -> {
            if (redisManager != null && redisManager.isConnected()) {
                redisManager.publishLobbyHeartbeat();
            }
        }, 600L, 600L); // 30秒 = 600 ticks
        
        Logger.info("Lobby heartbeat task started (every 30 seconds)");
    }

    private void registerListeners() {
        Bukkit.getPluginManager().registerEvents(new PlayerListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GameListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GoldListener(this), this);
        Bukkit.getPluginManager().registerEvents(shopGUI, this);
        Bukkit.getPluginManager().registerEvents(knifeShopGUI, this);
    }

    public static MurderMysteryPlugin getInstance() {
        return instance;
    }
    
    public com.minecraft.murdermystery.game.KnifeManager getKnifeManager() {
        return knifeManager;
    }
    
    public com.minecraft.murdermystery.gui.ShopGUI getShopGUI() {
        return shopGUI;
    }
    
    public com.minecraft.murdermystery.gui.KnifeShopGUI getKnifeShopGUI() {
        return knifeShopGUI;
    }
    
    public com.minecraft.murdermystery.game.VictoryFireworks getVictoryFireworks() {
        return victoryFireworks;
    }
}
