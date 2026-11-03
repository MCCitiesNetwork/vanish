package com.minecraftcitiesnetwork.vanish.paper.listener;

import com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent;
import com.minecraftcitiesnetwork.vanish.core.join.PendingJoins;
import com.minecraftcitiesnetwork.vanish.core.join.PendingState;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateEntity;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateStore;
import io.papermc.paper.event.connection.configuration.AsyncPlayerConnectionConfigureEvent;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Reads a joining player's state while their connection is configuring. Paper runs this event on a
 * virtual thread per connection and holds the connection until handlers return, so waiting here blocks
 * neither the main thread nor a network thread.
 */
public final class ConnectionListener implements Listener {

    private static final long READ_TIMEOUT_SECONDS = 10;

    private final VanishStateStore store;
    private final PendingJoins pending;
    private final AtomicReference<VanishSettings> settings;
    private final Logger logger;

    public ConnectionListener(@NotNull VanishStateStore store, @NotNull PendingJoins pending,
                              @NotNull AtomicReference<VanishSettings> settings, @NotNull Logger logger) {
        this.store = store;
        this.pending = pending;
        this.settings = settings;
        this.logger = logger;
    }

    @EventHandler
    public void onConfigure(@NotNull AsyncPlayerConnectionConfigureEvent event) {
        UUID player = event.getConnection().getProfile().getId();
        if (player != null) {
            this.pending.put(player, read(player));
        }
    }

    @EventHandler
    public void onClose(@NotNull PlayerConnectionCloseEvent event) {
        this.pending.remove(event.getPlayerUniqueId());
    }

    private @NotNull PendingState read(@NotNull UUID player) {
        try {
            Optional<VanishStateEntity> row = this.store.find(player).get(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            boolean defaultPickups = this.settings.get().invisibility().defaultItemPickups();
            return new PendingState.Loaded(row.map(VanishStateEntity::vanished).orElse(false),
                    row.map(VanishStateEntity::itemPickups).orElse(defaultPickups));
        } catch (ExecutionException | TimeoutException ex) {
            this.logger.log(Level.WARNING, "Could not read the vanish state of " + player + "; failing closed.", ex);
            return new PendingState.Failed();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new PendingState.Failed();
        }
    }
}
