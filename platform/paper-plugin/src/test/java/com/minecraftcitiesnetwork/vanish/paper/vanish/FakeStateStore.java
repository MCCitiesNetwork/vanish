package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateEntity;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateStore;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/** Saves into a map; set {@link #failWrites} to make every write fail. */
final class FakeStateStore implements VanishStateStore {

    final Map<UUID, Boolean> saved = new HashMap<>();
    boolean failWrites;

    @Override
    public @NotNull CompletableFuture<Optional<VanishStateEntity>> find(@NotNull UUID player) {
        return CompletableFuture.completedFuture(Optional.empty());
    }

    @Override
    public @NotNull CompletableFuture<Set<UUID>> vanishedPlayers() {
        Set<UUID> vanished = new HashSet<>();
        this.saved.forEach((player, isVanished) -> {
            if (isVanished) {
                vanished.add(player);
            }
        });
        return CompletableFuture.completedFuture(Set.copyOf(vanished));
    }

    @Override
    public @NotNull CompletableFuture<Void> saveVanished(@NotNull UUID player, boolean vanished, boolean defaultItemPickups) {
        if (this.failWrites) {
            return CompletableFuture.failedFuture(new IllegalStateException("disk full"));
        }
        this.saved.put(player, vanished);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public @NotNull CompletableFuture<Void> saveItemPickups(@NotNull UUID player, boolean itemPickups, boolean defaultVanished) {
        return this.failWrites
                ? CompletableFuture.failedFuture(new IllegalStateException("disk full"))
                : CompletableFuture.completedFuture(null);
    }
}
