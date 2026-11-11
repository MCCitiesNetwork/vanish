package com.minecraftcitiesnetwork.vanish.core.spy;

import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;

/** Players in a silent chest. Written on the main thread; the mark filter reads it on network threads. */
public final class SilentChestSessions {

    private static final double MOVE_LIMIT_SQUARED = 0.25;

    private final Map<UUID, SilentChestState> sessions = new ConcurrentHashMap<>();

    public void start(@NotNull UUID player, @NotNull SilentChestState state) {
        this.sessions.put(player, state);
    }

    public @NotNull Optional<SilentChestState> end(@NotNull UUID player) {
        return Optional.ofNullable(this.sessions.remove(player));
    }

    public @NotNull Optional<SilentChestState> of(@NotNull UUID player) {
        return Optional.ofNullable(this.sessions.get(player));
    }

    public boolean isActive(@NotNull UUID player) {
        return this.sessions.containsKey(player);
    }

    /** The mode the player had before the chest, or empty if they are not in one. */
    public @NotNull Optional<String> gameModeOf(@NotNull UUID player) {
        return of(player).map(SilentChestState::gameMode);
    }

    public @NotNull Set<UUID> active() {
        return Set.copyOf(this.sessions.keySet());
    }

    public static boolean movedTooFar(@NotNull Position origin, @NotNull Position now) {
        return origin.distanceSquared(now) > MOVE_LIMIT_SQUARED;
    }
}
