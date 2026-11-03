package com.minecraftcitiesnetwork.vanish.paper.storage;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/** Saved vanish state. Futures complete off the main thread; a failure completes them exceptionally. */
public interface VanishStateStore {

    @NotNull CompletableFuture<Optional<VanishStateEntity>> find(@NotNull UUID player);

    @NotNull CompletableFuture<Set<UUID>> vanishedPlayers();

    @NotNull CompletableFuture<Void> saveVanished(@NotNull UUID player, boolean vanished, boolean defaultItemPickups);

    @NotNull CompletableFuture<Void> saveItemPickups(@NotNull UUID player, boolean itemPickups, boolean defaultVanished);
}
