package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.api.VanishApi;
import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.names.PlayerNames;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/** The {@link VanishApi} other plugins get from the {@code ServicesManager}. */
public final class VanishApiService implements VanishApi {

    private final VanishedPlayers vanished;
    private final VisibilityChecker checker;
    private final Sessions sessions;
    private final VanishService service;
    private final Predicate<UUID> isOnline;
    private final Supplier<PlayerNames> names;
    private final Executor mainThread;
    private final BooleanSupplier isMainThread;

    public VanishApiService(@NotNull VanishedPlayers vanished, @NotNull VisibilityChecker checker,
                            @NotNull Sessions sessions, @NotNull VanishService service,
                            @NotNull Predicate<UUID> isOnline, @NotNull Supplier<PlayerNames> names,
                            @NotNull Executor mainThread, @NotNull BooleanSupplier isMainThread) {
        this.vanished = vanished;
        this.checker = checker;
        this.sessions = sessions;
        this.service = service;
        this.isOnline = isOnline;
        this.names = names;
        this.mainThread = mainThread;
        this.isMainThread = isMainThread;
    }

    @Override
    public @NotNull Set<UUID> vanishedPlayers() {
        return this.vanished.all();
    }

    @Override
    public @NotNull Set<UUID> onlineVanishedPlayers() {
        return this.vanished.onlineVanished();
    }

    @Override
    public boolean isVanished(@NotNull UUID playerId) {
        return this.vanished.isVanished(playerId);
    }

    @Override
    public boolean canSee(@NotNull UUID viewerId, @NotNull UUID targetId) {
        return this.checker.canSee(viewerId, targetId);
    }

    @Override
    public @NotNull OptionalInt useLevel(@NotNull UUID playerId) {
        Session session = this.sessions.get(playerId);
        return session == null ? OptionalInt.empty() : OptionalInt.of(session.access().useLevel());
    }

    @Override
    public @NotNull OptionalInt seeLevel(@NotNull UUID playerId) {
        Session session = this.sessions.get(playerId);
        return session == null ? OptionalInt.empty() : OptionalInt.of(session.access().viewer().seeLevel());
    }

    @Override
    public @NotNull CompletableFuture<VanishChange> vanish(@NotNull UUID playerId, boolean silent) {
        return change(playerId, true, silent);
    }

    @Override
    public @NotNull CompletableFuture<VanishChange> reappear(@NotNull UUID playerId, boolean silent) {
        return change(playerId, false, silent);
    }

    @Override
    public void setUseLevel(@NotNull UUID playerId, int level) {
        if (level < 1) {
            throw new IllegalArgumentException("A use level must be at least 1, not " + level);
        }
        if (!this.isMainThread.getAsBoolean()) {
            throw new IllegalStateException("setUseLevel must be called on the main thread");
        }
        if (this.sessions.get(playerId) == null) {
            throw new IllegalStateException("Player " + playerId + " is not online");
        }
        this.sessions.update(playerId, session -> session.withUseLevel(level));
        this.service.recheckTarget(playerId);
    }

    private @NotNull CompletableFuture<VanishChange> change(@NotNull UUID playerId, boolean vanishing, boolean silent) {
        // Whether the player is online is decided on the main thread, where it cannot change underneath us.
        return CompletableFuture.supplyAsync(() -> this.isOnline.test(playerId), this.mainThread)
                .thenCompose(online -> {
                    if (online) {
                        return vanishing
                                ? this.service.vanish(playerId, null, silent)
                                : this.service.reappear(playerId, null, silent);
                    }
                    return this.names.get().nameOf(playerId)
                            .thenApply(name -> name.orElse(playerId.toString()))
                            .thenComposeAsync(name -> this.service.setOffline(playerId, name, vanishing, null), this.mainThread);
                });
    }
}
