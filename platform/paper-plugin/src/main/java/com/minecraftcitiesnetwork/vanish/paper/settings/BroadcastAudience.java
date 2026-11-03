package com.minecraftcitiesnetwork.vanish.paper.settings;

import java.util.Locale;
import org.jetbrains.annotations.NotNull;

/** Who receives vanish and reappear broadcasts. */
public enum BroadcastAudience {
    EVERYONE,
    PLAYERS_ONLY,
    STAFF_ONLY;

    public static @NotNull BroadcastAudience fromSetting(@NotNull String setting) {
        return switch (setting.strip().toLowerCase(Locale.ROOT)) {
            case "everyone" -> EVERYONE;
            case "players-only" -> PLAYERS_ONLY;
            case "staff-only" -> STAFF_ONLY;
            default -> throw new IllegalArgumentException(
                    "Unknown broadcast audience '" + setting + "': use everyone, players-only or staff-only");
        };
    }
}
