package com.minecraftcitiesnetwork.vanish.core.visibility;

import java.util.function.IntPredicate;
import org.jetbrains.annotations.NotNull;

/** Works out a player's see or use level from the level permissions they hold. */
public final class LayerLevels {

    private LayerLevels() {
    }

    /**
     * The highest level from 1 to {@code maxLevel} the player holds; otherwise 1 if they hold the
     * bare permission, or 0 if they hold neither.
     */
    public static int highest(@NotNull IntPredicate holdsLevel, boolean holdsBare, int maxLevel) {
        for (int level = maxLevel; level >= 1; level--) {
            if (holdsLevel.test(level)) {
                return level;
            }
        }
        return holdsBare ? 1 : 0;
    }
}
