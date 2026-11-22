package com.minecraftcitiesnetwork.vanish.core.broadcast;

import org.jetbrains.annotations.NotNull;

/** Spec section 6, "Broadcasts". "Staff" means a viewer who would see the player while vanished. */
public final class BroadcastRule {

    private BroadcastRule() {
    }

    public static @NotNull BroadcastMessage decide(boolean playersOnly, boolean staffOnly, boolean staffSeparate,
                                                   boolean silent, boolean viewerIsSubject, boolean viewerIsStaff) {
        if (viewerIsSubject) {
            return reachesOrdinaryPlayers(silent, staffOnly) ? BroadcastMessage.NORMAL : BroadcastMessage.NONE;
        }
        if (viewerIsStaff) {
            if (playersOnly) {
                return BroadcastMessage.NONE;
            }
            return staffSeparate ? BroadcastMessage.STAFF : BroadcastMessage.NORMAL;
        }
        return reachesOrdinaryPlayers(silent, staffOnly) ? BroadcastMessage.NORMAL : BroadcastMessage.NONE;
    }

    /** Whether a broadcast that is turned on is shown to players who cannot see the vanished player. */
    public static boolean reachesOrdinaryPlayers(boolean silent, boolean staffOnly) {
        return !silent && !staffOnly;
    }
}
