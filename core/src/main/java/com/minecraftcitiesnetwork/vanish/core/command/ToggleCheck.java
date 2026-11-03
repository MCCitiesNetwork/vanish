package com.minecraftcitiesnetwork.vanish.core.command;

import org.jetbrains.annotations.NotNull;

/** Spec section 4: protection applies to other players only; hiding is checked first, so it reveals nothing. */
public final class ToggleCheck {

    private ToggleCheck() {
    }

    public static @NotNull ToggleAccess check(boolean senderIsConsole, boolean senderIsTarget, boolean targetProtected,
                                              boolean hideInvisibleInCommands, boolean senderCanSeeTarget) {
        if (senderIsConsole || senderIsTarget) {
            return new ToggleAccess.Allowed();
        }
        if (hideInvisibleInCommands && !senderCanSeeTarget) {
            return new ToggleAccess.Hidden();
        }
        return targetProtected ? new ToggleAccess.Protected() : new ToggleAccess.Allowed();
    }
}
