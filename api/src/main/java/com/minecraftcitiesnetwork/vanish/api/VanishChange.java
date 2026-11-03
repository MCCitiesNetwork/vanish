package com.minecraftcitiesnetwork.vanish.api;

/** The outcome of a vanish or reappear request. */
public sealed interface VanishChange {

    /** The state changed and was saved. */
    record Changed() implements VanishChange {
    }

    /** The player was already in the requested state. */
    record AlreadyInState() implements VanishChange {
    }

    /** A listener cancelled the change. */
    record Cancelled() implements VanishChange {
    }

    /**
     * The change could not be saved. A vanish is undone, so the player is visible; a reappear stays,
     * because staying visible is the safer failure.
     */
    record StorageFailed() implements VanishChange {
    }
}
