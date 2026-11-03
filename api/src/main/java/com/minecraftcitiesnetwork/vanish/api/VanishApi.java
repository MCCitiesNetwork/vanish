package com.minecraftcitiesnetwork.vanish.api;

import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/**
 * Vanish's service, registered with Bukkit's {@code ServicesManager} while Vanish is enabled:
 * {@code Bukkit.getServicesManager().load(VanishApi.class)}.
 *
 * <p>Queries read memory only and are safe from any thread. {@link #vanish} and {@link #reappear} may be
 * called from any thread; they run on the main thread and their futures complete there.
 */
public interface VanishApi {

    /** Every vanished player, online or offline. */
    @NotNull Set<UUID> vanishedPlayers();

    /** Vanished players who are online on this server. */
    @NotNull Set<UUID> onlineVanishedPlayers();

    boolean isVanished(@NotNull UUID playerId);

    /**
     * Whether the viewer can see the target. True if the target is not vanished. False if the target is
     * vanished and the viewer is offline, because the viewer's permissions are unknown.
     */
    boolean canSee(@NotNull UUID viewerId, @NotNull UUID targetId);

    /** Empty if the player is offline, because levels come from live permissions. */
    @NotNull OptionalInt useLevel(@NotNull UUID playerId);

    /** Empty if the player is offline. */
    @NotNull OptionalInt seeLevel(@NotNull UUID playerId);

    /** Works for offline players too: only their saved state changes. */
    @NotNull CompletableFuture<VanishChange> vanish(@NotNull UUID playerId, boolean silent);

    @NotNull CompletableFuture<VanishChange> reappear(@NotNull UUID playerId, boolean silent);

    /**
     * Sets an online player's use level until they rejoin or Vanish reloads. Call on the main thread.
     *
     * @throws IllegalStateException if the player is offline or this is not the main thread
     * @throws IllegalArgumentException if {@code level} is below 1
     */
    void setUseLevel(@NotNull UUID playerId, int level);
}
