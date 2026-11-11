package com.minecraftcitiesnetwork.vanish.core.join;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;

/** States read during configuration, waiting for the join. Written on configuration threads, read on the main thread. */
public final class PendingJoins {

    private final Map<UUID, PendingState> pending = new ConcurrentHashMap<>();

    public void put(@NotNull UUID player, @NotNull PendingState state) {
        this.pending.put(player, state);
    }

    public @NotNull Optional<PendingState> take(@NotNull UUID player) {
        return Optional.ofNullable(this.pending.remove(player));
    }

    public void remove(@NotNull UUID player) {
        this.pending.remove(player);
    }
}
