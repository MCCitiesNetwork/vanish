package com.minecraftcitiesnetwork.vanish.adapter.discordsrv;

import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.BroadcastSettings;
import github.scarsz.discordsrv.DiscordSRV;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** Tells Discord a vanishing player left and a reappearing player joined, as the in-game broadcast does. */
final class DiscordAnnouncer implements Listener {

    private final VanishPlugin plugin;
    private final AtomicBoolean failureLogged = new AtomicBoolean();

    DiscordAnnouncer(@NotNull VanishPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHide(@NotNull PostPlayerHideEvent event) {
        BroadcastSettings broadcast = this.plugin.settings().get().messages().broadcast();
        if (FakeAnnouncement.shouldSend(event.isSilent(), broadcast.fakeQuitOnVanish())) {
            Player player = event.getPlayer();
            String text = plainText(player, MessageKeys.INTEGRATION_DISCORD_FAKE_QUIT);
            // As DiscordSRV's own quit listener does: Discord is never waited for on the main thread.
            sendLater(() -> DiscordSRV.getPlugin().sendLeaveMessage(player, text));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onShow(@NotNull PostPlayerShowEvent event) {
        BroadcastSettings broadcast = this.plugin.settings().get().messages().broadcast();
        if (FakeAnnouncement.shouldSend(event.isSilent(), broadcast.fakeJoinOnReappear())) {
            Player player = event.getPlayer();
            String text = plainText(player, MessageKeys.INTEGRATION_DISCORD_FAKE_JOIN);
            sendLater(() -> DiscordSRV.getPlugin().sendJoinMessage(player, text));
        }
    }

    /**
     * Off the main thread, as DiscordSRV's own quit listener does. Skipped while DiscordSRV is not
     * connected; a failure is logged once, because DiscordSRV may be disabled while a send waits.
     */
    private void sendLater(@NotNull Runnable send) {
        this.plugin.getServer().getScheduler().runTaskAsynchronously(this.plugin, () -> {
            try {
                if (DiscordSRV.isReady) {
                    send.run();
                }
            } catch (RuntimeException | LinkageError ex) {
                if (this.failureLogged.compareAndSet(false, true)) {
                    this.plugin.getLogger().log(Level.WARNING, "Could not send a fake join or leave to DiscordSRV; further failures are not logged.", ex);
                }
            }
        });
    }

    /** Main thread: the tags read the player. */
    private @NotNull String plainText(@NotNull Player player, @NotNull String key) {
        return PlainTextComponentSerializer.plainText().serialize(
                this.plugin.messages().messageFor(key, this.plugin.messageTags().forSubject(player)));
    }
}
