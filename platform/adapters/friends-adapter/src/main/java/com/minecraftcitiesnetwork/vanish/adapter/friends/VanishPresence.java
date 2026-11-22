package com.minecraftcitiesnetwork.vanish.adapter.friends;

import com.minecraftcitiesnetwork.friends.api.PresenceFilter;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;

/**
 * What Friends asks before it shows, counts or announces a player as online: a vanished player is
 * online only to those who can see them. Friends asks from any thread, so this reads only
 * thread-safe state.
 */
final class VanishPresence implements PresenceFilter {

    private final VanishedPlayers vanished;
    private final VisibilityChecker checker;
    /**
     * Players who were vanished when they quit. Reappear-on-quit makes them visible before Friends
     * handles the quit, and Friends would then tell every friend that a player nobody saw online
     * has left. Forgotten when the player connects again.
     */
    private final Set<UUID> leftVanished = ConcurrentHashMap.newKeySet();

    VanishPresence(@NotNull VanishedPlayers vanished, @NotNull VisibilityChecker checker) {
        this.vanished = vanished;
        this.checker = checker;
    }

    @Override
    public boolean isHidden(@NotNull UUID player) {
        return this.vanished.isVanished(player) || this.leftVanished.contains(player);
    }

    @Override
    public boolean canSee(@NotNull UUID viewer, @NotNull UUID target) {
        return !isHidden(target) || this.checker.wouldSee(viewer, target);
    }

    /** Call when a player quits, before Vanish handles the quit. */
    void leaving(@NotNull UUID player) {
        if (this.vanished.isVanished(player)) {
            this.leftVanished.add(player);
        }
    }

    /** Call when a player starts to connect. */
    void connecting(@NotNull UUID player) {
        this.leftVanished.remove(player);
    }

    /** Whether the player quit while vanished and has not connected since. */
    boolean isLeaving(@NotNull UUID player) {
        return this.leftVanished.contains(player);
    }
}
