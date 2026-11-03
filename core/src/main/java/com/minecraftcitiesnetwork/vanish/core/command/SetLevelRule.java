package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.function.IntPredicate;
import org.jetbrains.annotations.NotNull;

/** Spec section 4, {@code setlevel}. */
public final class SetLevelRule {

    private SetLevelRule() {
    }

    public static @NotNull SetLevelResult check(boolean layersEnabled, boolean vanished, int level, int maxLevel,
                                                boolean strict, @NotNull IntPredicate holdsLevelPermission) {
        if (!layersEnabled) {
            return new SetLevelResult.LayersDisabled();
        }
        if (!vanished) {
            return new SetLevelResult.NotVanished();
        }
        if (level < 1 || level > maxLevel) {
            return new SetLevelResult.Invalid(maxLevel);
        }
        if (strict && !holdsLevelPermission.test(level)) {
            return new SetLevelResult.Denied(level);
        }
        return new SetLevelResult.Accepted(level);
    }
}
