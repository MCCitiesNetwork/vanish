package com.minecraftcitiesnetwork.vanish.core.packet;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;

/**
 * Where players are, for packet filters on network threads, which must not read Bukkit state. Written on
 * the main thread: every player's world on join and world change, and vanished players' positions on move.
 */
public final class PlayerPositions {

    private final Map<UUID, Position> positions = new ConcurrentHashMap<>();

    public void update(@NotNull UUID player, @NotNull Position position) {
        this.positions.put(player, position);
    }

    public @NotNull Optional<Position> of(@NotNull UUID player) {
        return Optional.ofNullable(this.positions.get(player));
    }

    public void remove(@NotNull UUID player) {
        this.positions.remove(player);
    }
}
