package com.minecraftcitiesnetwork.vanish.core.packet;

import org.jetbrains.annotations.NotNull;

/**
 * The numbers in vanilla's "sleeping / needed" message, with hidden players taken out. A sleeping-ignored
 * player counts as asleep in vanilla, so with {@code hiddenCountAsSleeping} they leave both numbers.
 * Exact when everyone must sleep (vanilla's default); approximate for a lower sleep percentage.
 */
public record SleepCount(int sleeping, int needed) {

    public static @NotNull SleepCount adjust(int sleeping, int needed, int hidden, boolean hiddenCountAsSleeping) {
        int adjustedSleeping = hiddenCountAsSleeping ? Math.max(0, sleeping - hidden) : sleeping;
        return new SleepCount(adjustedSleeping, Math.max(1, needed - hidden));
    }
}
