package me.jumper251.replay.replaysystem.replaying.identity;

import java.util.UUID;

public class ReplayIdentity {

    private final UUID uuid;
    private final String name;

    public ReplayIdentity(UUID uuid, String name) {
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
