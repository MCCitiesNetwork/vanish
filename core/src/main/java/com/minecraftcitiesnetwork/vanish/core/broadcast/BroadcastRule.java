package com.minecraftcitiesnetwork.vanish.core.broadcast;

import org.jetbrains.annotations.NotNull;

/** Spec section 6, "Broadcasts". "Staff" means a viewer who would see the player while vanished. */
public final class BroadcastRule {

    private BroadcastRule() {
    }

    public static @NotNull BroadcastMessage decide(boolean playersOnly, boolean staffOnly, boolean staffSeparate,
                                                   boolean silent, boolean viewerIsSubject, boolean viewerIsStaff) {
        if (viewerIsSubject) {
            return silent || staffOnly ? BroadcastMessage.NONE : BroadcastMessage.NORMAL;
        }
        if (viewerIsStaff) {
            if (playersOnly) {
                return BroadcastMessage.NONE;
            }
            return staffSeparate ? BroadcastMessage.STAFF : BroadcastMessage.NORMAL;
        }
        return silent || staffOnly ? BroadcastMessage.NONE : BroadcastMessage.NORMAL;
    }
}
