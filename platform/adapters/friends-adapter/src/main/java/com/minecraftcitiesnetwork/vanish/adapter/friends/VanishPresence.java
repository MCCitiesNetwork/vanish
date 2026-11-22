package com.minecraftcitiesnetwork.vanish.adapter.friends;

import com.minecraftcitiesnetwork.friends.api.PresenceFilter;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/**
 * What Friends asks before it shows, counts or announces a player as online: a vanished player is
 * online only to those who can see them. Friends asks from any thread, so this reads only
 * thread-safe state.
 */
final class VanishPresence implements PresenceFilter {

    private final VanishedPlayers vanished;
    private final VisibilityChecker checker;

    VanishPresence(@NotNull VanishedPlayers vanished, @NotNull VisibilityChecker checker) {
        this.vanished = vanished;
        this.checker = checker;
    }

    /**
     * A player who quit while vanished stays hidden: reappear-on-quit makes them visible before
     * Friends chooses who hears of the quit, and Friends would then tell every friend that a player
     * nobody saw online has left.
     */
    @Override
    public boolean isHidden(@NotNull UUID player) {
        return this.vanished.isVanished(player) || this.vanished.quitWhileVanished(player);
    }

    @Override
    public boolean canSee(@NotNull UUID viewer, @NotNull UUID target) {
        return !isHidden(target) || this.checker.wouldSee(viewer, target);
    }
}
