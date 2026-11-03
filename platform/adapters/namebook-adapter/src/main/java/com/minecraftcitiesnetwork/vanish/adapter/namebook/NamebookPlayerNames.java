package com.minecraftcitiesnetwork.vanish.adapter.namebook;

import com.minecraftcitiesnetwork.namebook.api.Namebook;
import com.minecraftcitiesnetwork.vanish.paper.names.PlayerNames;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/** Vanish's name lookups answered by Namebook. Namebook's futures never fail and complete on its own thread. */
final class NamebookPlayerNames implements PlayerNames {

    private final Namebook namebook;

    NamebookPlayerNames(@NotNull Namebook namebook) {
        this.namebook = namebook;
    }

    @Override
    public @NotNull CompletableFuture<Optional<String>> nameOf(@NotNull UUID player) {
        return this.namebook.nameOf(player);
    }

    @Override
    public @NotNull CompletableFuture<Optional<UUID>> uuidOf(@NotNull String name) {
        if (name.isBlank()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return this.namebook.uuidOf(name);
    }

    @Override
    public @NotNull CompletableFuture<Map<UUID, Optional<String>>> namesOf(@NotNull Collection<UUID> players) {
        return this.namebook.namesOf(players);
    }
}
