package com.minecraftcitiesnetwork.vanish.core.join;

import org.jetbrains.annotations.NotNull;

/** Decides a joining player's vanish state, in the order spec section 5 gives. */
public final class JoinDecision {

    private JoinDecision() {
    }

    public static @NotNull JoinOutcome decide(@NotNull JoinFacts facts) {
        boolean loaded = facts.pending() instanceof PendingState.Loaded;
        boolean saved = facts.pending() instanceof PendingState.Loaded state && state.vanished();
        boolean vanished;
        boolean storageError = false;
        if (loaded) {
            vanished = saved;
        } else {
            // Fail closed: hiding a staff member by mistake is safer than revealing one.
            vanished = facts.mayVanish();
            storageError = facts.mayVanish();
        }
        if (loaded && vanished && facts.checkPermissionOnLogin() && !facts.mayVanish()) {
            vanished = false;
        }
        boolean autoVanished = false;
        if (!vanished && facts.autoVanishOnJoin() && facts.holdsJoinVanished()) {
            vanished = true;
            autoVanished = true;
        }
        // An unknown saved state is never overwritten.
        boolean save = loaded && vanished != saved;
        return new JoinOutcome(vanished, save, autoVanished, storageError);
    }
}
