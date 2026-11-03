package com.minecraftcitiesnetwork.vanish.core.state;

import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import org.jetbrains.annotations.NotNull;

/** An online player's runtime state, created on join and dropped after quit. */
public record Session(@NotNull PlayerAccess access, boolean itemPickups) {

    public @NotNull Session withUseLevel(int useLevel) {
        return new Session(new PlayerAccess(this.access.mayVanish(), useLevel, this.access.viewer()), this.itemPickups);
    }

    public @NotNull Session withItemPickups(boolean pickups) {
        return new Session(this.access, pickups);
    }
}
