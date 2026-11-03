package com.minecraftcitiesnetwork.vanish.core.spy;

import java.util.Optional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Double-shift switching: into spectator, remembering the mode left, and back to it. Modes are Bukkit names. */
public final class GameModeToggle {

    private static final String SPECTATOR = "SPECTATOR";

    private GameModeToggle() {
    }

    /** @param remember the mode to remember after switching, or null to forget it */
    public record Switch(@NotNull String target, @Nullable String remember) {
    }

    public static @NotNull Optional<Switch> next(@NotNull String current, @Nullable String remembered) {
        if (!SPECTATOR.equals(current)) {
            return Optional.of(new Switch(SPECTATOR, current));
        }
        return remembered == null ? Optional.empty() : Optional.of(new Switch(remembered, null));
    }
}
