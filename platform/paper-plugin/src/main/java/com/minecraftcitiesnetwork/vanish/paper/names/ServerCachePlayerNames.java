package com.minecraftcitiesnetwork.vanish.paper.names;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.jetbrains.annotations.NotNull;

/** The default lookups: the server's own player cache, never Mojang. Completes immediately. */
public final class ServerCachePlayerNames implements PlayerNames {

    private final Function<String, Optional<UUID>> cachedUuidByName;
    private final Function<UUID, Optional<String>> nameByUuid;

    public ServerCachePlayerNames(@NotNull Function<String, Optional<UUID>> cachedUuidByName,
                                  @NotNull Function<UUID, Optional<String>> nameByUuid) {
        this.cachedUuidByName = cachedUuidByName;
        this.nameByUuid = nameByUuid;
    }

    public static @NotNull ServerCachePlayerNames forServer(@NotNull Server server) {
        // getOfflinePlayerIfCached never contacts Mojang; getOfflinePlayer(UUID) never does either.
        return new ServerCachePlayerNames(
                name -> Optional.ofNullable(server.getOfflinePlayerIfCached(name)).map(OfflinePlayer::getUniqueId),
                uuid -> Optional.ofNullable(server.getOfflinePlayer(uuid).getName()));
    }

    @Override
    public @NotNull CompletableFuture<Optional<String>> nameOf(@NotNull UUID player) {
        return CompletableFuture.completedFuture(this.nameByUuid.apply(player));
    }

    @Override
    public @NotNull CompletableFuture<Optional<UUID>> uuidOf(@NotNull String name) {
        if (name.isBlank()) {
            // Paper's getOfflinePlayerIfCached throws on an empty name.
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return CompletableFuture.completedFuture(this.cachedUuidByName.apply(name));
    }

    @Override
    public @NotNull CompletableFuture<Map<UUID, Optional<String>>> namesOf(@NotNull Collection<UUID> players) {
        Map<UUID, Optional<String>> names = new LinkedHashMap<>();
        for (UUID player : players) {
            names.put(player, this.nameByUuid.apply(player));
        }
        return CompletableFuture.completedFuture(names);
    }
}
