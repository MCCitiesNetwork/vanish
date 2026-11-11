package com.minecraftcitiesnetwork.vanish.api.event;

import java.util.Optional;
import java.util.UUID;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Fired before a player's saved vanish state changes, in either direction, online or offline. A plain
 * {@link Event} rather than a player event, so it works for offline players.
 */
public final class PlayerVanishStateChangeEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerId;
    private final String playerName;
    private final boolean vanishing;
    private final @Nullable String cause;
    private boolean cancelled;

    /** @param cause the name of whoever made the change, or null when the player did it themselves */
    public PlayerVanishStateChangeEvent(@NotNull UUID playerId, @NotNull String playerName, boolean vanishing,
                                        @Nullable String cause) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.vanishing = vanishing;
        this.cause = cause;
    }

    public @NotNull UUID playerId() {
        return this.playerId;
    }

    public @NotNull String playerName() {
        return this.playerName;
    }

    public boolean isVanishing() {
        return this.vanishing;
    }

    /** The name of whoever made the change, or empty when the player did it themselves. */
    public @NotNull Optional<String> cause() {
        return Optional.ofNullable(this.cause);
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
