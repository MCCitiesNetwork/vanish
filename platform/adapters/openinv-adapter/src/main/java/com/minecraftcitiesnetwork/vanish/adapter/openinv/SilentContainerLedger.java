package com.minecraftcitiesnetwork.vanish.adapter.openinv;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Which players' OpenInv silent-container status the adapter turned on, so it only turns off its own. Main thread. */
final class SilentContainerLedger {

    private final Set<UUID> turnedOn = new HashSet<>();

    /** @return true if the adapter should turn the status on now */
    boolean turnOn(@NotNull UUID player, boolean alreadyOn) {
        if (alreadyOn) {
            return false;
        }
        return this.turnedOn.add(player);
    }

    /** @return true if the adapter turned the status on and should turn it off now */
    boolean turnOff(@NotNull UUID player) {
        return this.turnedOn.remove(player);
    }

    /** @return every player whose status the adapter still holds, now forgotten */
    @NotNull Set<UUID> releaseAll() {
        Set<UUID> held = Set.copyOf(this.turnedOn);
        this.turnedOn.clear();
        return held;
    }
}
