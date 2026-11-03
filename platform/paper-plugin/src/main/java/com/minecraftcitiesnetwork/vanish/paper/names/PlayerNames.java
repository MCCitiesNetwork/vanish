package com.minecraftcitiesnetwork.vanish.paper.names;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/**
 * Name and UUID lookups. Futures never fail: an unknown player is an empty result. They may complete
 * on any thread, so callers hop to the main thread before touching Bukkit.
 */
public interface PlayerNames {

    @NotNull CompletableFuture<Optional<String>> nameOf(@NotNull UUID player);

    /** Case-insensitive. */
    @NotNull CompletableFuture<Optional<UUID>> uuidOf(@NotNull String name);

    /** Every requested UUID is a key, in request order. */
    @NotNull CompletableFuture<Map<UUID, Optional<String>>> namesOf(@NotNull Collection<UUID> players);
}
