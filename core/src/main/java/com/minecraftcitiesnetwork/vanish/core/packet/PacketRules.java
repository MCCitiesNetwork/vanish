package com.minecraftcitiesnetwork.vanish.core.packet;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/** Pure checks the packet filters share. */
public final class PacketRules {

    private PacketRules() {
    }

    public static boolean nearAny(@NotNull Position point, @NotNull Collection<Position> others, double radiusSquared) {
        for (Position other : others) {
            if (point.distanceSquared(other) <= radiusSquared) {
                return true;
            }
        }
        return false;
    }

    public static @NotNull List<String> withoutHiddenNames(@NotNull Collection<String> names,
                                                           @NotNull Set<String> hiddenLowerCaseNames) {
        return names.stream().filter(name -> !hiddenLowerCaseNames.contains(name.toLowerCase(Locale.ROOT))).toList();
    }
}
