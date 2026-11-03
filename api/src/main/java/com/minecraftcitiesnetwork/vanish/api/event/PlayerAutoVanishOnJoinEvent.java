package com.minecraftcitiesnetwork.vanish.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Fired when a player is vanished automatically on join because they hold {@code vanish.joinvanished}. */
public final class PlayerAutoVanishOnJoinEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public PlayerAutoVanishOnJoinEvent(@NotNull Player player) {
        super(player);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
