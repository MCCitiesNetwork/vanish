package com.minecraftcitiesnetwork.vanish.core.compat;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jetbrains.annotations.NotNull;

/** PacketEvents 2.14.0 is the first release that supports Minecraft 26.3. */
public final class PacketEventsVersion {

    public static final String MINIMUM = "2.14.0";

    private static final Pattern LEADING_NUMBERS = Pattern.compile("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?");
    private static final int[] MINIMUM_PARTS = {2, 14, 0};

    private PacketEventsVersion() {
    }

    public static boolean isSupported(@NotNull String version) {
        Matcher matcher = LEADING_NUMBERS.matcher(version.strip());
        if (!matcher.find()) {
            return false;
        }
        int[] parts = {
                Integer.parseInt(matcher.group(1)),
                Integer.parseInt(matcher.group(2)),
                matcher.group(3) == null ? 0 : Integer.parseInt(matcher.group(3))
        };
        for (int index = 0; index < parts.length; index++) {
            if (parts[index] != MINIMUM_PARTS[index]) {
                return parts[index] > MINIMUM_PARTS[index];
            }
        }
        return true;
    }
}
