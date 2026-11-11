package com.minecraftcitiesnetwork.vanish.core.packet;

import java.util.Collection;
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
}
