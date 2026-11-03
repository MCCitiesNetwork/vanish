package com.minecraftcitiesnetwork.vanish.paper.storage;

import com.minecraftcitiesnetwork.vanish.paper.storage.sqlite.SqliteDatabase;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import org.jetbrains.annotations.NotNull;

/**
 * Async access to vanish state. Futures complete on the database executor; callers hop to the main
 * thread before touching Bukkit. A database failure completes the future exceptionally.
 */
public final class VanishStateRepository implements VanishStateStore {

    private final SqliteDatabase database;
    private final Executor databaseExecutor;

    public VanishStateRepository(@NotNull SqliteDatabase database, @NotNull Executor databaseExecutor) {
        this.database = database;
        this.databaseExecutor = databaseExecutor;
    }

    @Override
    public @NotNull CompletableFuture<Optional<VanishStateEntity>> find(@NotNull UUID player) {
        return CompletableFuture.supplyAsync(() -> {
            try (SqlSessionWrapper session = this.database.session(true)) {
                return Optional.ofNullable(session.vanishStates().selectByUuid(player));
            }
        }, this.databaseExecutor);
    }

    @Override
    public @NotNull CompletableFuture<Set<UUID>> vanishedPlayers() {
        return CompletableFuture.supplyAsync(() -> {
            try (SqlSessionWrapper session = this.database.session(true)) {
                return Set.copyOf(session.vanishStates().selectVanished());
            }
        }, this.databaseExecutor);
    }

    @Override
    public @NotNull CompletableFuture<Void> saveVanished(@NotNull UUID player, boolean vanished, boolean defaultItemPickups) {
        return CompletableFuture.runAsync(() -> {
            try (SqlSessionWrapper session = this.database.session(true)) {
                session.vanishStates().upsertVanished(player, vanished, defaultItemPickups);
            }
        }, this.databaseExecutor);
    }

    @Override
    public @NotNull CompletableFuture<Void> saveItemPickups(@NotNull UUID player, boolean itemPickups, boolean defaultVanished) {
        return CompletableFuture.runAsync(() -> {
            try (SqlSessionWrapper session = this.database.session(true)) {
                session.vanishStates().upsertItemPickups(player, itemPickups, defaultVanished);
            }
        }, this.databaseExecutor);
    }
}
