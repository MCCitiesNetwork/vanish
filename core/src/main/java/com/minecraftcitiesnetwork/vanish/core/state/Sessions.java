package com.minecraftcitiesnetwork.vanish.core.state;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import org.jetbrains.annotations.NotNull;

/** Sessions of online players. Written on the main thread, read anywhere. */
public final class Sessions {

    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    public void put(@NotNull UUID player, @NotNull Session session) {
        this.sessions.put(player, session);
    }

    public @NotNull Optional<Session> get(@NotNull UUID player) {
        return Optional.ofNullable(this.sessions.get(player));
    }

    /** Empty when the player is offline. */
    public @NotNull OptionalInt useLevel(@NotNull UUID player) {
        Session session = this.sessions.get(player);
        return session == null ? OptionalInt.empty() : OptionalInt.of(session.access().useLevel());
    }

    /** Empty when the player is offline. */
    public @NotNull OptionalInt seeLevel(@NotNull UUID player) {
        Session session = this.sessions.get(player);
        return session == null ? OptionalInt.empty() : OptionalInt.of(session.access().viewer().seeLevel());
    }

    /** Replaces an existing session; does nothing for a player with none. */
    public void update(@NotNull UUID player, @NotNull UnaryOperator<Session> change) {
        this.sessions.computeIfPresent(player, (key, session) -> change.apply(session));
    }

    public void remove(@NotNull UUID player) {
        this.sessions.remove(player);
    }
}
