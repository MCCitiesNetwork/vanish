package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.settings.ServerListSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** Leaves vanished players out of the server list's count and hover list. */
public final class ServerListListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final Logger logger;
    private final AtomicBoolean errorLogged = new AtomicBoolean();

    public ServerListListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                              @NotNull Logger logger) {
        this.settings = settings;
        this.vanished = vanished;
        this.logger = logger;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPing(@NotNull PaperServerListPingEvent event) {
        try {
            ServerListSettings serverList = this.settings.get().serverList();
            Set<UUID> hidden = this.vanished.onlineVanished();
            if (hidden.isEmpty()) {
                return;
            }
            if (serverList.adjustOnlineCount()) {
                event.setNumPlayers(Math.max(0, event.getNumPlayers() - hidden.size()));
            }
            if (serverList.adjustPlayerSample()) {
                event.getListedPlayers().removeIf(listed -> hidden.contains(listed.id()));
            }
        } catch (RuntimeException ex) {
            if (this.errorLogged.compareAndSet(false, true)) {
                this.logger.log(Level.WARNING, "Could not adjust the server list; further errors are not logged.", ex);
            }
        }
    }
}
