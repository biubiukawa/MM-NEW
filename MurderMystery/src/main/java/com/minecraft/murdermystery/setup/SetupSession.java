package com.minecraft.murdermystery.setup;

import com.minecraft.murdermystery.arena.Arena;

public class SetupSession {

    public enum InputState {
        IDLE,
        AWAITING_ARENA_ID,
        AWAITING_DISPLAY_NAME,
        AWAITING_GAME_TIME
    }

    private Arena arena;
    private InputState inputState;
    private String pendingArenaId;

    public SetupSession() {
        this.inputState = InputState.IDLE;
    }

    public SetupSession(Arena arena) {
        this.arena = arena;
        this.inputState = InputState.IDLE;
    }

    public Arena getArena() { return arena; }
    public void setArena(Arena arena) { this.arena = arena; }

    public InputState getInputState() { return inputState; }
    public void setInputState(InputState inputState) { this.inputState = inputState; }

    public String getPendingArenaId() { return pendingArenaId; }
    public void setPendingArenaId(String pendingArenaId) { this.pendingArenaId = pendingArenaId; }
}
