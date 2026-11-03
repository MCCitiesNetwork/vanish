package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.core.packet.PlayerPositions;
import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

/** Keeps {@link PlayerPositions} current: every player's world, and vanished players' coordinates as they move. */
public final class PositionListener implements Listener {

    private final PlayerPositions positions;
    private final VanishedPlayers vanished;
    private final SuggestionPacketFilter suggestions;

    public PositionListener(@NotNull PlayerPositions positions, @NotNull VanishedPlayers vanished,
                            @NotNull SuggestionPacketFilter suggestions) {
        this.positions = positions;
        this.vanished = vanished;
        this.suggestions = suggestions;
    }

    public static @NotNull Position of(@NotNull Location location) {
        return new Position(location.getWorld().getName(), location.getX(), location.getY(), location.getZ());
    }

    public void record(@NotNull Player player) {
        this.positions.update(player.getUniqueId(), of(player.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        record(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(@NotNull PlayerMoveEvent event) {
        if (this.vanished.isVanished(event.getPlayer().getUniqueId()) && event.hasChangedPosition()) {
            this.positions.update(event.getPlayer().getUniqueId(), of(event.getTo()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(@NotNull PlayerTeleportEvent event) {
        this.positions.update(event.getPlayer().getUniqueId(), of(event.getTo()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(@NotNull PlayerChangedWorldEvent event) {
        record(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(@NotNull PlayerRespawnEvent event) {
        this.positions.update(event.getPlayer().getUniqueId(), of(event.getRespawnLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVanish(@NotNull PostPlayerHideEvent event) {
        record(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        this.positions.remove(event.getPlayer().getUniqueId());
        this.suggestions.forget(event.getPlayer().getUniqueId());
    }
}
