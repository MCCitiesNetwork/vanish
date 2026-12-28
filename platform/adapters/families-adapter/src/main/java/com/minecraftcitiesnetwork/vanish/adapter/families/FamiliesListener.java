package com.minecraftcitiesnetwork.vanish.adapter.families;

import com.minecraftcitiesnetwork.families.api.FamiliesApi;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.module.NoticeRecipients;
import com.minecraftcitiesnetwork.vanish.paper.settings.BroadcastAudience;
import com.minecraftcitiesnetwork.vanish.paper.settings.BroadcastSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Tells Families when a player vanishes or reappears. To those who cannot see a vanished player
 * those moments are a quit and a join, so Families sends its own "your partner has left" and
 * "has joined" to the partners {@link NoticeRecipients} chooses.
 */
final class FamiliesListener implements Listener {

    private final FamiliesApi families;
    private final VanishedPlayers vanished;
    private final VisibilityChecker checker;
    private final AtomicReference<VanishSettings> settings;

    FamiliesListener(@NotNull FamiliesApi families, @NotNull VanishedPlayers vanished, @NotNull VisibilityChecker checker,
                     @NotNull AtomicReference<VanishSettings> settings) {
        this.families = families;
        this.vanished = vanished;
        this.checker = checker;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVanish(@NotNull PostPlayerHideEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        BroadcastSettings broadcast = this.settings.get().messages().broadcast();
        this.families.announceLeft(player, recipients(broadcast, broadcast.fakeQuitOnVanish(), event.isSilent(), player));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        if (this.vanished.quitWhileVanished(player)) {
            // Reappear-on-quit: the player is gone, and to their partners they were never here.
            return;
        }
        BroadcastSettings broadcast = this.settings.get().messages().broadcast();
        this.families.announceJoined(player, recipients(broadcast, broadcast.fakeJoinOnReappear(), event.isSilent(), player));
    }

    private @NotNull Predicate<UUID> recipients(@NotNull BroadcastSettings broadcast, boolean fakeLine, boolean silent,
                                                @NotNull UUID player) {
        return NoticeRecipients.of(fakeLine, silent, broadcast.audienceType() == BroadcastAudience.STAFF_ONLY, player,
                this.checker);
    }
}
