package com.minecraftcitiesnetwork.vanish.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Fired after a vanished player has reappeared. */
public final class PostPlayerShowEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final boolean silent;

    public PostPlayerShowEvent(@NotNull Player player, boolean silent) {
        super(player);
        this.silent = silent;
    }

    public boolean isSilent() {
        return this.silent;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
