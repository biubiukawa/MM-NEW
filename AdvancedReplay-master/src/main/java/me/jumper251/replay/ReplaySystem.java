package me.jumper251.replay;


import net.byteflux.libby.BukkitLibraryManager;
import net.byteflux.libby.Library;
import me.jumper251.replay.database.DatabaseRegistry;
import me.jumper251.replay.filesystem.ConfigManager;
import me.jumper251.replay.filesystem.Messages;
import me.jumper251.replay.filesystem.saving.DatabaseReplaySaver;
import me.jumper251.replay.filesystem.saving.DefaultReplaySaver;
import me.jumper251.replay.filesystem.saving.ReplaySaver;
import me.jumper251.replay.filesystem.saving.S3ReplaySaver;
import me.jumper251.replay.replaysystem.utils.ReplayCleanup;
import me.jumper251.replay.utils.LogUtils;
import me.jumper251.replay.utils.Metrics;
import me.jumper251.replay.utils.ReplayManager;
import me.jumper251.replay.utils.Updater;
import me.jumper251.replay.utils.CompressionInitializer;

import org.bukkit.plugin.java.JavaPlugin;

public class ReplaySystem extends JavaPlugin {

    public static ReplaySystem instance;
    
    public static Updater updater;
    public static Metrics metrics;
    
    public static String PREFIX;

	
	@Override
	public void onEnable() {
		instance = this;
		
		Long start = System.currentTimeMillis();

		BukkitLibraryManager libraryManager = new BukkitLibraryManager(this);
		libraryManager.addMavenCentral();

		LogUtils.log("Loading KReplay v" + getDescription().getVersion());
		
		// Initialize compression system - this will fail if Zstd is not available
		CompressionInitializer.initialize();
		
		ConfigManager.loadConfigs();
		PREFIX = Messages.PREFIX.getFullMessage();
		ReplayManager.register();

		if (ConfigManager.USE_DATABASE) {
			ReplaySaver.register(new DatabaseReplaySaver());
			DatabaseRegistry.getDatabase().getService().getReplays().stream()
					.forEach(info -> DatabaseReplaySaver.replayCache.put(info.getID(), info));
			if (ConfigManager.STORE_METADATA_MYSQL && DatabaseRegistry.isRegistered()) {
				((me.jumper251.replay.database.MySQLService) DatabaseRegistry.getDatabase().getService()).createReplayMetadataTables();
			}
		} else if (ConfigManager.USE_S3) {
			Library minioLibrary = Library.builder()
					.groupId("io{}minio")
					.artifactId("minio")
					.version("8.5.12")
					.build();
			libraryManager.loadLibrary(minioLibrary);
			S3ReplaySaver s3ReplaySaver = new S3ReplaySaver(
					ConfigManager.s3Cfg.getString("endpoint_url"),
					ConfigManager.s3Cfg.getString("access_key"),
					ConfigManager.s3Cfg.getString("secret_key"),
					ConfigManager.s3Cfg.getString("bucket_name")
			);

			s3ReplaySaver.connect().thenAccept(isConnected -> {
				if (!isConnected)
					getLogger().warning("Could not connect to S3 storage backend.");
			});

			ReplaySaver.register(s3ReplaySaver);
		} else {
			ReplaySaver.register(new DefaultReplaySaver());
			if (ConfigManager.STORE_METADATA_MYSQL && DatabaseRegistry.isRegistered()) {
				((me.jumper251.replay.database.MySQLService) DatabaseRegistry.getDatabase().getService()).createReplayMetadataTables();
			}
		}
		
		updater = new Updater();
		metrics = new Metrics(this, 2188);
		
		if (ConfigManager.CLEANUP_REPLAYS > 0) {
			ReplayCleanup.cleanupReplays();
		}
		
		getLogger().info("Finished (" + (System.currentTimeMillis() - start) + "ms)");

	}
	
	
	public static ReplaySystem getInstance() {
		return instance;
	}
}
