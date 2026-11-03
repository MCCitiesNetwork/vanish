package com.minecraftcitiesnetwork.vanish.core.spy;

import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Players in a silent chest. Written on the main thread; the mark filter reads it on network threads. */
public final class SilentChestSessions {

    private static final double MOVE_LIMIT_SQUARED = 0.25;

    private final Map<UUID, SilentChestState> sessions = new ConcurrentHashMap<>();

    public void start(@NotNull UUID player, @NotNull SilentChestState state) {
        this.sessions.put(player, state);
    }

    public @Nullable SilentChestState end(@NotNull UUID player) {
        return this.sessions.remove(player);
    }

    public @Nullable SilentChestState of(@NotNull UUID player) {
        return this.sessions.get(player);
    }

    public boolean isActive(@NotNull UUID player) {
        return this.sessions.containsKey(player);
    }

    /** The mode the player had before the chest, or null if they are not in one. */
    public @Nullable String gameModeOf(@NotNull UUID player) {
        SilentChestState state = this.sessions.get(player);
        return state == null ? null : state.gameMode();
    }

    public @NotNull Set<UUID> active() {
        return Set.copyOf(this.sessions.keySet());
    }

    public static boolean movedTooFar(@NotNull Position origin, @NotNull Position now) {
        return origin.distanceSquared(now) > MOVE_LIMIT_SQUARED;
    }
}
