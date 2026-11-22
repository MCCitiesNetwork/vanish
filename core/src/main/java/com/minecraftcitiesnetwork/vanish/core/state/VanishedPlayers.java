package com.minecraftcitiesnetwork.vanish.core.state;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;

/**
 * Who is vanished, online or offline, which of them are online, and who was vanished as they quit.
 * Written on the main thread, read anywhere.
 */
public final class VanishedPlayers {

    private final Set<UUID> vanished = ConcurrentHashMap.newKeySet();
    private final Set<UUID> online = ConcurrentHashMap.newKeySet();
    private final Set<UUID> quitVanished = ConcurrentHashMap.newKeySet();

    /** Replaces the vanished set with the saved one, at start-up. */
    public void replaceAll(@NotNull Collection<UUID> players) {
        this.vanished.clear();
        this.vanished.addAll(players);
    }

    public void setVanished(@NotNull UUID player, boolean isVanished) {
        if (isVanished) {
            this.vanished.add(player);
        } else {
            this.vanished.remove(player);
        }
    }

    public boolean isVanished(@NotNull UUID player) {
        return this.vanished.contains(player);
    }

    public @NotNull Set<UUID> all() {
        return Set.copyOf(this.vanished);
    }

    public void markOnline(@NotNull UUID player) {
        this.online.add(player);
        this.quitVanished.remove(player);
    }

    /**
     * Call first when a player quits. Remembers whether they were vanished: reappear-on-quit clears
     * that while the quit is still being handled, and whoever handles it later must not treat a
     * player nobody saw as one who was visible.
     */
    public void markQuitting(@NotNull UUID player) {
        if (this.vanished.contains(player)) {
            this.quitVanished.add(player);
        }
    }

    /** Whether the player was vanished when they quit. True from their quit until {@link #forgetQuit} or their next join. */
    public boolean quitWhileVanished(@NotNull UUID player) {
        return this.quitVanished.contains(player);
    }

    /** Call once the quit has been handled by everyone. */
    public void forgetQuit(@NotNull UUID player) {
        this.quitVanished.remove(player);
    }

    public void markOffline(@NotNull UUID player) {
        this.online.remove(player);
    }

    /** Whether any vanished player is online. Cheaper than {@link #onlineVanished()}: no copy. */
    public boolean anyOnlineVanished() {
        for (UUID player : this.vanished) {
            if (this.online.contains(player)) {
                return true;
            }
        }
        return false;
    }

    public @NotNull Set<UUID> onlineVanished() {
        Set<UUID> result = new HashSet<>();
        for (UUID player : this.vanished) {
            if (this.online.contains(player)) {
                result.add(player);
            }
        }
        return Set.copyOf(result);
    }
}
