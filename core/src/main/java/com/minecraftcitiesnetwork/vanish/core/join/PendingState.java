package com.minecraftcitiesnetwork.vanish.core.join;

/** A joining player's saved state, read while they are still configuring. */
public sealed interface PendingState {

    record Loaded(boolean vanished, boolean itemPickups) implements PendingState {
    }

    /** The read failed or timed out, so the saved state is unknown. */
    record Failed() implements PendingState {
    }
}
