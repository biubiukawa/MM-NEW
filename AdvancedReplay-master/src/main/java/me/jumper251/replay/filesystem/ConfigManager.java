package me.jumper251.replay.filesystem;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;

import me.jumper251.replay.replaysystem.replaying.session.ReplayProgressType;
import me.jumper251.replay.replaysystem.replaying.session.ReplayProgression;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import me.jumper251.replay.ReplaySystem;
import me.jumper251.replay.database.DatabaseRegistry;
import me.jumper251.replay.database.MySQLDatabase;
import me.jumper251.replay.replaysystem.recording.optimization.ReplayQuality;
import me.jumper251.replay.utils.LogUtils;

public class ConfigManager {

	public static File sqlFile;
	public static FileConfiguration sqlCfg;

	public static File s3File;
	public static FileConfiguration s3Cfg;

	public static File file;
	public static FileConfiguration cfg;
	
	public static int MAX_LENGTH, CLEANUP_REPLAYS;
	
	public static boolean RECORD_BLOCKS, REAL_CHANGES;
	public static boolean RECORD_ITEMS, RECORD_ENTITIES;
	public static boolean RECORD_CHAT;
	public static boolean RECORD_FULL_INVENTORY_SNAPSHOTS;
	public static int RECORD_FULL_INVENTORY_SNAPSHOT_INTERVAL_TICKS;
	public static boolean SAVE_STOP, RECORD_STARTUP, USE_OFFLINE_SKINS, HIDE_PLAYERS, UPDATE_NOTIFY, USE_DATABASE, ADD_PLAYERS;
	public static boolean STORE_METADATA_MYSQL;
	public static boolean RECORD_WORLD_SEPARATELY;
	public static List<String> RECORD_WORLDS;
	public static boolean WORLD_RESET;
    public static boolean USE_MODERN_PAUSE;
	public static boolean REPLAY_END_PAUSE_LAST_TICK;
	public static String ANONYMOUS_PREFIX;
	public static String REAL_NAME_PREFIX;
	public static String SERVER_NAME;
	public static String GAME_MODE;
	public static java.util.Map<String, String> WORLD_TO_ASMW_MAPPING;

	public static ReplayProgression PROGRESS_TYPE = ReplayProgressType.XP_BAR;

	public static boolean USE_S3;


	public static ReplayQuality QUALITY = ReplayQuality.HIGH;
	
	public static String CHAT_FORMAT;
	
	/**
	 * 从resources复制配置文件到插件目录
	 * @param resourcePath 资源文件路径
	 * @param file 目标文件
	 */
	private static void saveResource(String resourcePath, File file) {
		if (file.exists()) return;

		try {
			ReplaySystem.getInstance().saveResource(resourcePath, false);
			LogUtils.log("Created default config file: " + file.getName());
		} catch (Exception e) {
			LogUtils.log("Could not save " + file.getName() + ": " + e.getMessage());
		}
	}
	
	public static void loadConfigs() {
		// 初始化文件对象
		sqlFile = new File(ReplaySystem.getInstance().getDataFolder(), "mysql.yml");
		sqlCfg = YamlConfiguration.loadConfiguration(sqlFile);
		
		s3File = new File(ReplaySystem.getInstance().getDataFolder(), "s3.yml");
		s3Cfg = YamlConfiguration.loadConfiguration(s3File);
		
		file = new File(ReplaySystem.getInstance().getDataFolder(), "config.yml");
		cfg = YamlConfiguration.loadConfiguration(file);
		
		if (!sqlFile.exists()) {
			saveResource("mysql.yml", sqlFile);
			sqlCfg = YamlConfiguration.loadConfiguration(sqlFile);
		}

		if (!s3File.exists()) {
			saveResource("s3.yml", s3File);
			s3Cfg = YamlConfiguration.loadConfiguration(s3File);
		}
		
		if (!file.exists()) {
			saveResource("config.yml", file);
			cfg = YamlConfiguration.loadConfiguration(file);
		}
			
		ItemConfig.loadConfig();
		Messages.loadMessages();
		
		loadData(true);
		
	}
	
	public static void loadData(boolean initial) {
		MAX_LENGTH = cfg.getInt("general.max_length");
		SAVE_STOP = cfg.getBoolean("general.save_on_stop");
		RECORD_STARTUP = cfg.getBoolean("general.record_on_startup", false);
		USE_OFFLINE_SKINS = cfg.getBoolean("general.use_offline_skins");
		QUALITY = ReplayQuality.valueOf(cfg.getString("general.quality", "high").toUpperCase());
		HIDE_PLAYERS = cfg.getBoolean("general.hide_players");
		CLEANUP_REPLAYS = cfg.getInt("general.cleanup_replays", -1);
		ADD_PLAYERS = cfg.getBoolean("general.add_new_players");
		UPDATE_NOTIFY = cfg.getBoolean("general.update_notifications");
		if (initial ) {
			USE_DATABASE = cfg.getBoolean("general.use_mysql");
			STORE_METADATA_MYSQL = cfg.getBoolean("general.store_metadata_mysql", false);
		}
		SERVER_NAME = cfg.getString("general.server_name", "server");
		GAME_MODE = cfg.getString("general.game_mode", "default");
		
		// Load world to ASMW mapping
		WORLD_TO_ASMW_MAPPING = new java.util.HashMap<>();
		if (cfg.isConfigurationSection("general.world_to_asmw_mapping")) {
			for (String key : cfg.getConfigurationSection("general.world_to_asmw_mapping").getKeys(false)) {
				String asmwMap = cfg.getString("general.world_to_asmw_mapping." + key);
				WORLD_TO_ASMW_MAPPING.put(key, asmwMap);
			}
		}
		
		WORLD_RESET = cfg.getBoolean("replaying.world.reset_changes", false);
        USE_MODERN_PAUSE = cfg.getBoolean("replaying.use_modern_pause", true);
		REPLAY_END_PAUSE_LAST_TICK = cfg.getBoolean("replaying.end.pause_last_tick", false);
		ANONYMOUS_PREFIX = cfg.getString("replaying.anonymous.prefix", "ATG");
		REAL_NAME_PREFIX = cfg.getString("replaying.real_name.prefix", "");
		
		CHAT_FORMAT = cfg.getString("recording.chat.format");
		RECORD_BLOCKS = cfg.getBoolean("recording.blocks.enabled");
		REAL_CHANGES = cfg.getBoolean("recording.blocks.real_changes");
		RECORD_ITEMS = cfg.getBoolean("recording.entities.items.enabled");
		RECORD_ENTITIES = cfg.getBoolean("recording.entities.enabled");
		RECORD_FULL_INVENTORY_SNAPSHOTS = cfg.getBoolean("recording.inventory.full_snapshot.enabled", false);
		RECORD_FULL_INVENTORY_SNAPSHOT_INTERVAL_TICKS = cfg.getInt("recording.inventory.full_snapshot.interval_ticks", 20);
		RECORD_CHAT = cfg.getBoolean("recording.chat.enabled");
		RECORD_WORLD_SEPARATELY = cfg.getBoolean("recording.world.separate", false);
		List<String> sqlWorlds = sqlCfg.getStringList("worlds");
		List<String> cfgWorlds = cfg.getStringList("recording.world.worlds");
		RECORD_WORLDS = (sqlWorlds != null && !sqlWorlds.isEmpty()) ? sqlWorlds : cfgWorlds;

		PROGRESS_TYPE = ReplayProgressType.valueOf(cfg.getString("replaying.progress_display", ReplayProgressType.getDefault().name()).toUpperCase());

		USE_S3 = cfg.getBoolean("general.use_s3");

		if (USE_DATABASE || STORE_METADATA_MYSQL) {
			
			String host = sqlCfg.getString("host");
			int port = sqlCfg.getInt("port", 3306);
			String username = sqlCfg.getString("username");
			String database = sqlCfg.getString("database");
			String password = sqlCfg.getString("password");
			String prefix = sqlCfg.getString("prefix", "");
			List<String> properties = (List<String>) sqlCfg.getList("properties", MySQLDatabase.DEFAULT_PROPERTIES);

			MySQLDatabase mysql = new MySQLDatabase(host, port, database, username, password, prefix, properties);
			DatabaseRegistry.registerDatabase(mysql);
			DatabaseRegistry.getDatabase().getService().createReplayTable();
			
		}


		ItemConfig.loadData();
	}
	
	public static void reloadConfig() {
		try {
			cfg.load(file);
			ItemConfig.cfg.load(ItemConfig.file);
			Messages.loadMessages();
		} catch (FileNotFoundException e) {
			e.printStackTrace();
		} catch (IOException e) {
			e.printStackTrace();
		} catch (InvalidConfigurationException e) {
			e.printStackTrace();
		}
		
		loadData(false);
	}
}
