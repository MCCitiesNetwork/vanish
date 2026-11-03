package com.minecraftcitiesnetwork.vanish.core.visibility;

import org.jetbrains.annotations.NotNull;

/** Whether a viewer sees a vanished player. A player always sees themselves; callers check that first. */
public final class VisibilityRules {

    private VisibilityRules() {
    }

    public static boolean canSee(@NotNull VisibilityPolicy policy, @NotNull ViewerAccess viewer, int targetUseLevel) {
        if (!policy.layersEnabled()) {
            return policy.seePermissionEnabled() && viewer.holdsSee();
        }
        // A use level of 0 still needs see level 1, so a vanished player is never visible to everyone.
        return viewer.seeLevel() > 0 && viewer.seeLevel() >= Math.max(1, targetUseLevel);
    }
}
