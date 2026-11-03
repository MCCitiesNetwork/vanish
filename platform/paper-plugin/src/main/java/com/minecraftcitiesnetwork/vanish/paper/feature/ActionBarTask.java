package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageTags;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Every 40 ticks, reminds vanished players on the action bar. An error for one player is logged once. */
public final class ActionBarTask implements Runnable {

    public static final long PERIOD_TICKS = 40;

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final MessageContainer messages;
    private final MessageTags tags;
    private final Server server;
    private final Logger logger;
    private final AtomicBoolean errorLogged = new AtomicBoolean();

    public ActionBarTask(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                         @NotNull MessageContainer messages, @NotNull MessageTags tags, @NotNull Server server, @NotNull Logger logger) {
        this.settings = settings;
        this.vanished = vanished;
        this.messages = messages;
        this.tags = tags;
        this.server = server;
        this.logger = logger;
    }

    @Override
    public void run() {
        if (!this.settings.get().messages().displayActionBar()) {
            return;
        }
        for (UUID id : this.vanished.onlineVanished()) {
            Player player = this.server.getPlayer(id);
            if (player == null) {
                continue;
            }
            try {
                player.sendActionBar(this.messages.messageFor(MessageKeys.VANISH_ACTION_BAR, this.tags.forSubject(player)));
            } catch (RuntimeException ex) {
                if (this.errorLogged.compareAndSet(false, true)) {
                    this.logger.log(Level.WARNING, "Could not send the vanish action bar; further errors are not logged.", ex);
                }
            }
        }
    }
}
