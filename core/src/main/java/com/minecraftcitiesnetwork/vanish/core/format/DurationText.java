package com.minecraftcitiesnetwork.vanish.core.format;

import java.time.Duration;
import org.jetbrains.annotations.NotNull;

/** How long ago something happened, in the two largest units: {@code 2d 3h}, {@code 3h 4m} or {@code 4m}. */
public final class DurationText {

    private DurationText() {
    }

    public static @NotNull String ago(@NotNull Duration elapsed) {
        Duration span = elapsed.isNegative() ? Duration.ZERO : elapsed;
        long days = span.toDays();
        if (days > 0) {
            return days + "d " + span.toHoursPart() + "h";
        }
        long hours = span.toHours();
        if (hours > 0) {
            return hours + "h " + span.toMinutesPart() + "m";
        }
        return span.toMinutes() + "m";
    }
}
