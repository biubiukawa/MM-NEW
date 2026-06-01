package me.jumper251.replay.api.metadata;

import java.util.UUID;

public class ReplayParticipant {

    private final UUID uuid;
    private final String name;

    public ReplayParticipant(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }
}
