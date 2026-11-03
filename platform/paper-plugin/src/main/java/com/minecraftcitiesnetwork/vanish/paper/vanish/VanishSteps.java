package com.minecraftcitiesnetwork.vanish.paper.vanish;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The server-facing steps of vanishing, one method each, so {@link VanishService}'s order and rules test
 * without a server. Every method runs on the main thread and does nothing for a player who is offline.
 */
public interface VanishSteps {

    /** @return the silent flag after listeners, or empty if a listener cancelled */
    @NotNull Optional<Boolean> callHideEvent(@NotNull UUID target, boolean silent);

    /** @return the silent flag after listeners, or empty if a listener cancelled */
    @NotNull Optional<Boolean> callShowEvent(@NotNull UUID target, boolean silent);

    /** @return true if no listener cancelled */
    boolean callStateChangeEvent(@NotNull UUID target, @NotNull String name, boolean vanishing, @Nullable String cause);

    /** The online player's name, or the UUID as text if they are offline. */
    @NotNull String nameOf(@NotNull UUID target);

    @NotNull Collection<UUID> onlinePlayers();

    void setVanishedMetadata(@NotNull UUID target, boolean vanished);

    void hide(@NotNull UUID viewer, @NotNull UUID target);

    void show(@NotNull UUID viewer, @NotNull UUID target);

    /** Flight, collision, no-push team, game mode, sleeping and mob targets: spec section 5 steps 6 to 10. */
    void applyVanishEffects(@NotNull UUID target);

    /** Team, collision, sleeping, game mode and flight: spec section 5 reappear steps 5, 8 and 9. */
    void applyReappearEffects(@NotNull UUID target);

    /** Undoes effects that must not outlive the plugin: team, collision, sleeping, metadata. */
    void removeTransientEffects(@NotNull UUID target);

    void notifyVanished(@NotNull UUID target, @Nullable String actorName, boolean silent);

    void notifyReappeared(@NotNull UUID target, @Nullable String actorName);

    void notifyStorageError(@NotNull UUID target);

    void callPostHide(@NotNull UUID target, boolean silent);

    void callPostShow(@NotNull UUID target, boolean silent);
}
