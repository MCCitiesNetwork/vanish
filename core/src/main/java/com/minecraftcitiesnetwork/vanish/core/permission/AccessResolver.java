package com.minecraftcitiesnetwork.vanish.core.permission;

import com.minecraftcitiesnetwork.vanish.core.visibility.LayerLevels;
import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import java.util.function.Predicate;
import org.jetbrains.annotations.NotNull;

/** Turns a player's permissions into their {@link PlayerAccess}. */
public final class AccessResolver {

    private AccessResolver() {
    }

    /** @param holds whether the player holds a permission node; production passes {@code player::hasPermission} */
    public static @NotNull PlayerAccess resolve(@NotNull Predicate<String> holds, boolean layersEnabled, int maxLevel) {
        boolean holdsToggle = holds.test(Permissions.COMMAND_TOGGLE);
        boolean holdsSee = holds.test(Permissions.SEE);
        if (!layersEnabled) {
            return new PlayerAccess(holdsToggle, holdsToggle ? 1 : 0, new ViewerAccess(holdsSee, holdsSee ? 1 : 0));
        }
        int useLevel = LayerLevels.highest(level -> holds.test(Permissions.USE_LEVEL_PREFIX + level), holdsToggle, maxLevel);
        int seeLevel = LayerLevels.highest(level -> holds.test(Permissions.SEE_LEVEL_PREFIX + level), holdsSee, maxLevel);
        return new PlayerAccess(useLevel > 0, useLevel, new ViewerAccess(holdsSee, seeLevel));
    }
}
