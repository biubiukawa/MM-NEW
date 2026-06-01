package me.jumper251.replay.database;


import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import me.jumper251.replay.api.metadata.ReplayMetadata;
import me.jumper251.replay.api.metadata.ReplayParticipant;
import me.jumper251.replay.database.utils.DatabaseService;
import me.jumper251.replay.replaysystem.data.ReplayInfo;


public class MySQLService extends DatabaseService {

	private MySQLDatabase database;
	
	private String table = "replays";
	private String metaTable = "replay_meta";
	private String playersTable = "replay_players";
	
	public MySQLService(MySQLDatabase database, String prefix) {
		if (prefix != null && prefix.length() > 0) {
			this.table = prefix + this.table;
			this.metaTable = prefix + this.metaTable;
			this.playersTable = prefix + this.playersTable;
		}
		
		this.database = database;
	}
	
	@Override
	public void createReplayTable() {
		database.update("CREATE TABLE IF NOT EXISTS " + this.table + " (id VARCHAR(40) PRIMARY KEY UNIQUE, creator VARCHAR(30), duration INT(255), time BIGINT(255), data LONGBLOB)");		
		
	}

	public void createReplayMetadataTables() {
		database.update("CREATE TABLE IF NOT EXISTS " + this.metaTable + " (replay_id VARCHAR(40) PRIMARY KEY UNIQUE, recording_uuid CHAR(36), server_name VARCHAR(64), start_time BIGINT(255), worlds TEXT, recording_world VARCHAR(64), game_mode VARCHAR(64), asmw_map_name VARCHAR(64))");
		database.update("CREATE TABLE IF NOT EXISTS " + this.playersTable + " (replay_id VARCHAR(40), player_uuid CHAR(36), player_name VARCHAR(30), PRIMARY KEY (replay_id, player_uuid))");
		ensureRecordingWorldColumn();
		ensureGameModeColumn();
		ensureAsmwMapNameColumn();
	}

	private void ensureRecordingWorldColumn() {
		try {
			database.getConnection().createStatement().executeUpdate(
					"ALTER TABLE " + this.metaTable + " ADD COLUMN recording_world VARCHAR(64)"
			);
		} catch (SQLException ignored) {
		}
	}

	private void ensureGameModeColumn() {
		try {
			database.getConnection().createStatement().executeUpdate(
					"ALTER TABLE " + this.metaTable + " ADD COLUMN game_mode VARCHAR(64)"
			);
		} catch (SQLException ignored) {
		}
	}

	private void ensureAsmwMapNameColumn() {
		try {
			database.getConnection().createStatement().executeUpdate(
					"ALTER TABLE " + this.metaTable + " ADD COLUMN asmw_map_name VARCHAR(64)"
			);
		} catch (SQLException ignored) {
		}
	}

	public void upsertReplayMetadata(String replayId, UUID recordingUuid, String serverName, long startTime, List<String> worlds) {
		upsertReplayMetadata(replayId, recordingUuid, serverName, startTime, worlds, null, null, null);
	}

	public void upsertReplayMetadata(String replayId, UUID recordingUuid, String serverName, long startTime, List<String> worlds, String recordingWorld) {
		upsertReplayMetadata(replayId, recordingUuid, serverName, startTime, worlds, recordingWorld, null, null);
	}

	public void upsertReplayMetadata(String replayId, UUID recordingUuid, String serverName, long startTime, List<String> worlds, String recordingWorld, String gameMode, String asmwMapName) {
		String worldsStr = worlds != null ? String.join(",", worlds) : "";
		try {
			PreparedStatement pst = database.getConnection().prepareStatement(
					"INSERT INTO " + this.metaTable + " (replay_id, recording_uuid, server_name, start_time, worlds, recording_world, game_mode, asmw_map_name) VALUES (?,?,?,?,?,?,?,?) " +
							"ON DUPLICATE KEY UPDATE recording_uuid = ?, server_name = ?, start_time = ?, worlds = ?, recording_world = ?, game_mode = ?, asmw_map_name = ?");
			pst.setString(1, replayId);
			pst.setString(2, recordingUuid != null ? recordingUuid.toString() : null);
			pst.setString(3, serverName);
			pst.setLong(4, startTime);
			pst.setString(5, worldsStr);
			pst.setString(6, recordingWorld);
			pst.setString(7, gameMode);
			pst.setString(8, asmwMapName);

			pst.setString(9, recordingUuid != null ? recordingUuid.toString() : null);
			pst.setString(10, serverName);
			pst.setLong(11, startTime);
			pst.setString(12, worldsStr);
			pst.setString(13, recordingWorld);
			pst.setString(14, gameMode);
			pst.setString(15, asmwMapName);

			pool.execute(() -> database.update(pst));
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public void replaceReplayParticipants(String replayId, List<ReplayParticipant> participants) {
		if (replayId == null) return;
		try {
			PreparedStatement delete = database.getConnection().prepareStatement("DELETE FROM " + this.playersTable + " WHERE replay_id = ?");
			delete.setString(1, replayId);

			pool.execute(() -> database.update(delete));
		} catch (Exception e) {
			e.printStackTrace();
		}

		if (participants == null || participants.isEmpty()) return;
		for (ReplayParticipant participant : participants) {
			if (participant == null || participant.getUuid() == null) continue;
			try {
				PreparedStatement insert = database.getConnection().prepareStatement(
						"INSERT INTO " + this.playersTable + " (replay_id, player_uuid, player_name) VALUES (?,?,?)");
				insert.setString(1, replayId);
				insert.setString(2, participant.getUuid().toString());
				insert.setString(3, participant.getName());

				pool.execute(() -> database.update(insert));
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
	}

	public ReplayMetadata getReplayMetadata(String replayId) {
		try {
			PreparedStatement pst = database.getConnection().prepareStatement(
					"SELECT recording_uuid, server_name, start_time, worlds, recording_world, game_mode, asmw_map_name FROM " + this.metaTable + " WHERE replay_id = ?");
			pst.setString(1, replayId);
			ResultSet rs = database.query(pst);
			while (rs.next()) {
				String recUuid = rs.getString("recording_uuid");
				String serverName = rs.getString("server_name");
				long startTime = rs.getLong("start_time");
				String worldsStr = rs.getString("worlds");
				String recordingWorld = rs.getString("recording_world");
				String gameMode = rs.getString("game_mode");
				String asmwMapName = rs.getString("asmw_map_name");
				List<String> worlds = (worldsStr == null || worldsStr.isEmpty()) ? new ArrayList<>() : Arrays.stream(worldsStr.split(",")).collect(Collectors.toList());
				return new ReplayMetadata(replayId, recUuid != null ? UUID.fromString(recUuid) : null, serverName, startTime, worlds, recordingWorld, gameMode, asmwMapName);
			}
			pst.close();
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	public List<ReplayParticipant> getReplayParticipants(String replayId) {
		List<ReplayParticipant> participants = new ArrayList<>();
		try {
			PreparedStatement pst = database.getConnection().prepareStatement(
					"SELECT player_uuid, player_name FROM " + this.playersTable + " WHERE replay_id = ?");
			pst.setString(1, replayId);
			ResultSet rs = database.query(pst);
			while (rs.next()) {
				String uuidStr = rs.getString("player_uuid");
				String name = rs.getString("player_name");
				participants.add(new ReplayParticipant(uuidStr != null ? UUID.fromString(uuidStr) : null, name));
			}
			pst.close();
		} catch (Exception e) {
			e.printStackTrace();
		}
		return participants;
	}

	public String getReplayIdByUUID(UUID recordingUuid) {
		if (recordingUuid == null) return null;
		try {
			PreparedStatement pst = database.getConnection().prepareStatement(
					"SELECT replay_id FROM " + this.metaTable + " WHERE recording_uuid = ?");
			pst.setString(1, recordingUuid.toString());
			ResultSet rs = database.query(pst);
			if (rs.next()) {
				return rs.getString("replay_id");
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		return null;
	}

	@Override
	public void addReplay(String id, String creator, int duration, Long time, byte[] data) throws SQLException {
		PreparedStatement pst = database.getConnection().prepareStatement("INSERT INTO " + this.table + " (id, creator, duration, time, data) VALUES (?,?,?,?,?) ON DUPLICATE KEY UPDATE creator = ?, duration = ?, time = ?, data = ?");
		pst.setString(1, id);
		pst.setString(2, creator);
		pst.setInt(3, duration);
		pst.setLong(4, time);
		pst.setBytes(5, data);

		pst.setString(6, creator);
		pst.setInt(7, duration);
		pst.setLong(8, time);
		pst.setBytes(9, data);
		
		pool.execute(new Runnable() {
			
			@Override
			public void run() {
				database.update(pst);
				
			}
		});
		
	}

	@Override
	public byte[] getReplayData(String id) {
		try {
			
			PreparedStatement pst = database.getConnection().prepareStatement("SELECT data FROM " + this.table + " WHERE id = ?");
			pst.setString(1, id);
			
			ResultSet rs = database.query(pst);
			while (rs.next()) {
				return rs.getBytes(1);
			}
			
			pst.close();
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		return null; 
	}
	

	@Override
	public void deleteReplay(String id) {
		try {
			
			PreparedStatement pst = database.getConnection().prepareStatement("DELETE FROM " + this.table + " WHERE id = ?");
			pst.setString(1, id);
			
			pool.execute(new Runnable() {
				
				@Override
				public void run() {
					database.update(pst);
					
				}
			});
			
		} catch (Exception e) {
			e.printStackTrace();
		}
		
	}

	@Override
	public boolean exists(String id) {
		try {
			
			PreparedStatement pst = database.getConnection().prepareStatement("SELECT COUNT(1) FROM " + this.table + " WHERE id = ?");
			pst.setString(1, id);
			
			ResultSet rs = database.query(pst);
			while (rs.next()) {
				return rs.getInt(1) > 0;
			}
			
			pst.close();
		} catch (Exception e) {
			e.printStackTrace();
		}
		return false;
	}

	@Override
	public List<ReplayInfo> getReplays() {
		List<ReplayInfo> replays = new ArrayList<>();
		try {
			
			PreparedStatement pst = database.getConnection().prepareStatement("SELECT id,creator,duration,time FROM " + this.table);
			ResultSet rs = database.query(pst);
			
			while (rs.next()) {
				String id = rs.getString("id");
				String creator = rs.getString("creator");
				int duration = rs.getInt("duration");
				long time = rs.getLong("time");
				
				replays.add(new ReplayInfo(id, creator, time, duration));
			}
			
			pst.close();
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		return replays;
	}

}
