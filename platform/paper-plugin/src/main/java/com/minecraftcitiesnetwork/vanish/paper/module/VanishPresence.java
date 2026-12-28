package com.minecraftcitiesnetwork.vanish.paper.module;

import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/**
 * The rule behind every partner plugin's presence filter: a vanished player is online only to those
 * who can see them. Partners ask from any thread, so this reads only thread-safe state.
 */
public final class VanishPresence {

    private final VanishedPlayers vanished;
    private final VisibilityChecker checker;

    public VanishPresence(@NotNull VanishedPlayers vanished, @NotNull VisibilityChecker checker) {
        this.vanished = vanished;
        this.checker = checker;
    }

    /**
     * A player who quit while vanished stays hidden: reappear-on-quit makes them visible before
     * the partner chooses who hears of the quit, and it would then tell everyone that a player nobody
     * saw online has left.
     */
    public boolean isHidden(@NotNull UUID player) {
        return this.vanished.isVanished(player) || this.vanished.quitWhileVanished(player);
    }

    /** Whether the viewer may know that the target is online. */
    public boolean canSee(@NotNull UUID viewer, @NotNull UUID target) {
        return !isHidden(target) || this.checker.wouldSee(viewer, target);
    }
}
