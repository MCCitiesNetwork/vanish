package com.minecraftcitiesnetwork.vanish.core.packet;

import org.jetbrains.annotations.NotNull;

/** A player's world and coordinates, as last seen on the main thread. */
public record Position(@NotNull String world, double x, double y, double z) {

    /** Squared distance, or {@link Double#POSITIVE_INFINITY} in another world. */
    public double distanceSquared(@NotNull Position other) {
        if (!this.world.equals(other.world)) {
            return Double.POSITIVE_INFINITY;
        }
        double dx = this.x - other.x;
        double dy = this.y - other.y;
        double dz = this.z - other.z;
        return dx * dx + dy * dy + dz * dz;
    }
}
