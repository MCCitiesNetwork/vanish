package com.minecraftcitiesnetwork.vanish.core.command;

/** Whether a sender may change another player's vanish state. */
public sealed interface ToggleAccess {

    record Allowed() implements ToggleAccess {
    }

    /** The target holds {@code vanish.toggle.protected}. */
    record Protected() implements ToggleAccess {
    }

    /** The sender cannot see the target and commands hide such players, so it reads as "not found". */
    record Hidden() implements ToggleAccess {
    }
}
