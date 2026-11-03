package com.minecraftcitiesnetwork.vanish.core.protection;

import java.time.Instant;
import org.jetbrains.annotations.NotNull;

/** Whether a player who just reappeared is still protected from environmental damage. */
public final class GracePeriod {

    private GracePeriod() {
    }

    public static boolean active(@NotNull Instant reappearedAt, @NotNull Instant now, long seconds) {
        return seconds > 0 && now.isBefore(reappearedAt.plusSeconds(seconds));
    }
}
