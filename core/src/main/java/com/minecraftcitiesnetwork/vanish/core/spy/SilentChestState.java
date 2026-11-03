package com.minecraftcitiesnetwork.vanish.core.spy;

import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import org.jetbrains.annotations.NotNull;

/** What a player had before a silent chest switched them to spectator. {@code gameMode} is a Bukkit name. */
public record SilentChestState(@NotNull String gameMode, boolean allowFlight, boolean flying, @NotNull Position origin) {
}
