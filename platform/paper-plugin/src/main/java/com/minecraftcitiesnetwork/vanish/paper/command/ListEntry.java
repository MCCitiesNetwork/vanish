package com.minecraftcitiesnetwork.vanish.paper.command;

import java.time.Instant;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** One row of {@code /vanish list}. {@code lastSeen} is null for online players and unknown players. */
public record ListEntry(@NotNull UUID id, @NotNull String name, boolean online, @Nullable Instant lastSeen) {
}
