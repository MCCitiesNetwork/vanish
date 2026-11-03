package com.minecraftcitiesnetwork.vanish.core.format;

import java.util.Locale;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/** Spec section 9: how ping, TPS and health are coloured and written. Colours are Adventure colour names. */
public final class StatColors {

    public static final int PING_CAP = 999_999;
    private static final double MAX_TPS = 20;

    private StatColors() {
    }

    public static int cappedPing(int ping) {
        return Math.min(Math.max(ping, 0), PING_CAP);
    }

    public static @NotNull String pingColor(int ping) {
        if (ping < 80) {
            return "dark_green";
        }
        if (ping < 150) {
            return "green";
        }
        if (ping < 300) {
            return "gold";
        }
        return ping < 600 ? "red" : "dark_red";
    }

    public static @NotNull String tpsColor(double tps) {
        if (tps > 19) {
            return "dark_green";
        }
        if (tps > 15) {
            return "green";
        }
        if (tps > 12) {
            return "gold";
        }
        return tps > 8 ? "red" : "dark_red";
    }

    public static @NotNull String formatTps(double tps) {
        return String.format(Locale.ROOT, "%.1f", Math.min(tps, MAX_TPS));
    }

    public static @NotNull Optional<String> healthColor(double health) {
        return health < 1 ? Optional.of("red") : Optional.empty();
    }

    public static @NotNull String formatHealth(double health) {
        return String.format(Locale.ROOT, "%.1f", health);
    }
}
