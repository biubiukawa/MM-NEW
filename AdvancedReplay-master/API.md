# AdvancedReplay API Guide

This document describes the public API/event surface intended for other plugins.

## Events

### ReplaySessionExitEvent

Fired when a player explicitly exits a replay session (for example via the leave item or the `/replay leave` command).

- Package: `me.jumper251.replay.api.ReplaySessionExitEvent`
- Fields:
  - `Replay getReplay()`
  - `Player getPlayer()`

Example (Spigot/Bukkit):

```java
import me.jumper251.replay.api.ReplaySessionExitEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public class MyListener implements Listener {

    @EventHandler
    public void onReplayExit(ReplaySessionExitEvent event) {
        // event.getPlayer()
        // event.getReplay()
    }
}
```

### ReplaySessionFinishEvent

Fired when a replay session is fully stopped and the player is restored back to normal gameplay.

- Package: `me.jumper251.replay.api.ReplaySessionFinishEvent`

## Configuration

### Pause when playback naturally ends

If enabled, when playback reaches the final moment it will pause instead of auto-exiting. The player can then click the leave item (or use `/replay leave`) to exit.

- `replaying.end.pause_last_tick: false`

## Notes

- The leave item and `/replay leave` are treated as an explicit exit and will fire `ReplaySessionExitEvent`.
