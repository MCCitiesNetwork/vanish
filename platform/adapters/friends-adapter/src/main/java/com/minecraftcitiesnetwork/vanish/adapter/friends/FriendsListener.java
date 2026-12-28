package com.minecraftcitiesnetwork.vanish.adapter.friends;

import com.minecraftcitiesnetwork.friends.api.FriendsApi;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.module.NoticeRecipients;
import com.minecraftcitiesnetwork.vanish.paper.settings.BroadcastAudience;
import com.minecraftcitiesnetwork.vanish.paper.settings.BroadcastSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Tells Friends when a player vanishes or reappears. To the friends who cannot see a vanished
 * player those moments are a quit and a join, so Friends records them as the player's last-seen
 * time and sends its own notices to the friends {@link NoticeRecipients} chooses.
 */
final class FriendsListener implements Listener {

    private final FriendsApi friends;
    private final VanishedPlayers vanished;
    private final VisibilityChecker checker;
    private final AtomicReference<VanishSettings> settings;
    private final Logger logger;

    FriendsListener(@NotNull FriendsApi friends, @NotNull VanishedPlayers vanished, @NotNull VisibilityChecker checker,
                    @NotNull AtomicReference<VanishSettings> settings, @NotNull Logger logger) {
        this.friends = friends;
        this.vanished = vanished;
        this.checker = checker;
        this.settings = settings;
        this.logger = logger;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVanish(@NotNull PostPlayerHideEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        BroadcastSettings broadcast = this.settings.get().messages().broadcast();
        logFailure(this.friends.announceLeft(player, recipients(broadcast, broadcast.fakeQuitOnVanish(),
                event.isSilent(), player)), "vanished");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        if (this.vanished.quitWhileVanished(player)) {
            // Reappear-on-quit: the player is gone, and to their friends they were never here.
            return;
        }
        BroadcastSettings broadcast = this.settings.get().messages().broadcast();
        logFailure(this.friends.announceJoined(player, recipients(broadcast, broadcast.fakeJoinOnReappear(),
                event.isSilent(), player)), "reappeared");
    }

    private @NotNull Predicate<UUID> recipients(@NotNull BroadcastSettings broadcast, boolean fakeLine, boolean silent,
                                                @NotNull UUID player) {
        return NoticeRecipients.of(fakeLine, silent, broadcast.audienceType() == BroadcastAudience.STAFF_ONLY, player,
                this.checker);
    }

    private void logFailure(@NotNull CompletableFuture<Void> announced, @NotNull String change) {
        announced.exceptionally(failure -> {
            this.logger.log(Level.WARNING, "Friends could not record that a player " + change + ".", failure);
            return null;
        });
    }
}
