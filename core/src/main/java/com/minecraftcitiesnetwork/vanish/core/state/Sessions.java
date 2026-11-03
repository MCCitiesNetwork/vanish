package com.minecraftcitiesnetwork.vanish.core.state;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Sessions of online players. Written on the main thread, read anywhere. */
public final class Sessions {

    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    public void put(@NotNull UUID player, @NotNull Session session) {
        this.sessions.put(player, session);
    }

    public @Nullable Session get(@NotNull UUID player) {
        return this.sessions.get(player);
    }

    /** Replaces an existing session; does nothing for a player with none. */
    public void update(@NotNull UUID player, @NotNull UnaryOperator<Session> change) {
        this.sessions.computeIfPresent(player, (key, session) -> change.apply(session));
    }

    public void remove(@NotNull UUID player) {
        this.sessions.remove(player);
    }
}
