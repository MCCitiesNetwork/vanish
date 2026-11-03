package com.minecraftcitiesnetwork.vanish.core.spy;

import java.time.Duration;
import java.time.Instant;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The double-shift hint is shown at most once every five minutes per player. */
public final class HintThrottle {

    public static final Duration INTERVAL = Duration.ofMinutes(5);

    private HintThrottle() {
    }

    public static boolean shouldShow(@Nullable Instant lastShown, @NotNull Instant now) {
        return lastShown == null || !now.isBefore(lastShown.plus(INTERVAL));
    }
}
