package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.vanish.api.event.PlayerVanishStateChangeEvent;
import com.minecraftcitiesnetwork.vanish.core.command.StateChangeCommand;
import com.minecraftcitiesnetwork.vanish.paper.settings.InvisibilitySettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** Runs {@code vanish-commands} and {@code reappear-commands} when a player's state changes. */
public final class StateChangeCommandListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final Server server;
    private final Logger logger;

    public StateChangeCommandListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull Server server,
                                      @NotNull Logger logger) {
        this.settings = settings;
        this.server = server;
        this.logger = logger;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onStateChange(@NotNull PlayerVanishStateChangeEvent event) {
        InvisibilitySettings invisibility = this.settings.get().invisibility();
        List<String> entries = event.isVanishing() ? invisibility.vanishCommands() : invisibility.reappearCommands();
        for (String entry : entries) {
            Optional<StateChangeCommand> command = StateChangeCommand.parse(entry, event.playerName());
            if (command.isEmpty()) {
                this.logger.warning("Ignoring an empty entry in vanish-commands or reappear-commands: '" + entry + "'");
                continue;
            }
            if (command.get().asPlayer()) {
                Player player = this.server.getPlayer(event.playerId());
                if (player != null) {
                    player.performCommand(command.get().command());
                }
            } else {
                this.server.dispatchCommand(this.server.getConsoleSender(), command.get().command());
            }
        }
    }
}
