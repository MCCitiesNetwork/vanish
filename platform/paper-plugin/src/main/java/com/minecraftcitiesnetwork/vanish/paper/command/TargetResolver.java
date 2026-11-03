package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.vanish.paper.names.PlayerNames;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/**
 * Finds a command's target: an online player by name, then a full UUID, then a name through
 * {@link PlayerNames}. Call on the main thread; the future may complete on another thread.
 */
public final class TargetResolver {

    private final Function<String, Optional<Target.Online>> onlineByName;
    private final Function<UUID, Optional<Target.Online>> onlineById;
    private final Supplier<PlayerNames> names;

    public TargetResolver(@NotNull Function<String, Optional<Target.Online>> onlineByName,
                          @NotNull Function<UUID, Optional<Target.Online>> onlineById,
                          @NotNull Supplier<PlayerNames> names) {
        this.onlineByName = onlineByName;
        this.onlineById = onlineById;
        this.names = names;
    }

    public @NotNull CompletableFuture<Target> resolve(@NotNull String input) {
        if (input.isBlank()) {
            return CompletableFuture.completedFuture(new Target.Unknown(input));
        }
        Optional<Target.Online> online = this.onlineByName.apply(input);
        if (online.isPresent()) {
            return CompletableFuture.completedFuture(online.get());
        }
        Optional<UUID> id = parseUuid(input);
        if (id.isPresent()) {
            Optional<Target.Online> onlineWithId = this.onlineById.apply(id.get());
            if (onlineWithId.isPresent()) {
                return CompletableFuture.completedFuture(onlineWithId.get());
            }
            return this.names.get().nameOf(id.get())
                    .thenApply(name -> new Target.Offline(id.get(), name.orElse(input)));
        }
        return this.names.get().uuidOf(input)
                .thenApply(found -> found.<Target>map(uuid -> new Target.Offline(uuid, input))
                        .orElseGet(() -> new Target.Unknown(input)));
    }

    private static @NotNull Optional<UUID> parseUuid(@NotNull String input) {
        try {
            return Optional.of(UUID.fromString(input));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
