package me.jumper251.replay.api.metadata;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class ReplayMetadata {

    private final String replayId;
    private final UUID recordingUuid;
    private final String serverName;
    private final long startTime;
    private final List<String> worlds;
    private final String recordingWorld;
    private final String gameMode;
    private final String asmwMapName;

    public ReplayMetadata(String replayId, UUID recordingUuid, String serverName, long startTime, List<String> worlds) {
        this(replayId, recordingUuid, serverName, startTime, worlds, null, null, null);
    }

    public ReplayMetadata(String replayId, UUID recordingUuid, String serverName, long startTime, List<String> worlds, String recordingWorld) {
        this(replayId, recordingUuid, serverName, startTime, worlds, recordingWorld, null, null);
    }

    public ReplayMetadata(String replayId, UUID recordingUuid, String serverName, long startTime, List<String> worlds, String recordingWorld, String gameMode, String asmwMapName) {
        this.replayId = replayId;
        this.recordingUuid = recordingUuid;
        this.serverName = serverName;
        this.startTime = startTime;
        this.worlds = worlds != null ? Collections.unmodifiableList(worlds) : Collections.emptyList();
        this.recordingWorld = recordingWorld;
        this.gameMode = gameMode;
        this.asmwMapName = asmwMapName;
    }

    public String getReplayId() {
        return replayId;
    }

    public UUID getRecordingUuid() {
        return recordingUuid;
    }

    public String getServerName() {
        return serverName;
    }

    public long getStartTime() {
        return startTime;
    }

    public List<String> getWorlds() {
        return worlds;
    }

    public String getRecordingWorld() {
        return recordingWorld;
    }

    public String getGameMode() {
        return gameMode;
    }

    public String getAsmwMapName() {
        return asmwMapName;
    }
}
