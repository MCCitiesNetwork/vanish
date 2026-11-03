package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Records each step as a line of text. A hide records whether the registry already held the pair, which
 * is how the tests check the registry-before-hide rule.
 */
final class RecordingSteps implements VanishSteps {

    final List<String> calls = new ArrayList<>();
    boolean cancelHide;
    boolean cancelShow;
    boolean cancelStateChange;
    @Nullable Boolean silentOverride;

    private final List<UUID> online = new ArrayList<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final VisibilityRegistry registry;

    RecordingSteps(@NotNull VisibilityRegistry registry) {
        this.registry = registry;
    }

    void addOnline(@NotNull UUID player, @NotNull String name) {
        this.online.add(player);
        this.names.put(player, name);
    }

    private @NotNull String name(@NotNull UUID player) {
        return this.names.getOrDefault(player, player.toString());
    }

    @Override
    public @NotNull Optional<Boolean> callHideEvent(@NotNull UUID target, boolean silent) {
        this.calls.add("hideEvent " + name(target));
        return this.cancelHide ? Optional.empty() : Optional.of(this.silentOverride != null ? this.silentOverride : silent);
    }

    @Override
    public @NotNull Optional<Boolean> callShowEvent(@NotNull UUID target, boolean silent) {
        this.calls.add("showEvent " + name(target));
        return this.cancelShow ? Optional.empty() : Optional.of(this.silentOverride != null ? this.silentOverride : silent);
    }

    @Override
    public boolean callStateChangeEvent(@NotNull UUID target, @NotNull String name, boolean vanishing,
                                        @Nullable String cause) {
        this.calls.add("stateChange " + name + " " + vanishing + " " + cause);
        return !this.cancelStateChange;
    }

    @Override
    public @NotNull String nameOf(@NotNull UUID target) {
        return name(target);
    }

    @Override
    public @NotNull Collection<UUID> onlinePlayers() {
        return List.copyOf(this.online);
    }

    @Override
    public void setVanishedMetadata(@NotNull UUID target, boolean vanished) {
        this.calls.add("metadata " + name(target) + " " + vanished);
    }

    @Override
    public void hide(@NotNull UUID viewer, @NotNull UUID target) {
        this.calls.add("hide " + name(viewer) + " " + name(target)
                + (this.registry.isHidden(viewer, target) ? " registered" : " unregistered"));
    }

    @Override
    public void show(@NotNull UUID viewer, @NotNull UUID target) {
        this.calls.add("show " + name(viewer) + " " + name(target)
                + (this.registry.isHidden(viewer, target) ? " registered" : " unregistered"));
    }

    @Override
    public void applyVanishEffects(@NotNull UUID target) {
        this.calls.add("vanishEffects " + name(target));
    }

    @Override
    public void applyReappearEffects(@NotNull UUID target) {
        this.calls.add("reappearEffects " + name(target));
    }

    @Override
    public void removeTransientEffects(@NotNull UUID target) {
        this.calls.add("removeTransientEffects " + name(target));
    }

    @Override
    public void notifyVanished(@NotNull UUID target, @Nullable String actorName, boolean silent) {
        this.calls.add("notifyVanished " + name(target) + " " + actorName + " " + silent);
    }

    @Override
    public void notifyReappeared(@NotNull UUID target, @Nullable String actorName) {
        this.calls.add("notifyReappeared " + name(target) + " " + actorName);
    }

    @Override
    public void notifyStorageError(@NotNull UUID target) {
        this.calls.add("notifyStorageError " + name(target));
    }

    @Override
    public void callPostHide(@NotNull UUID target, boolean silent) {
        this.calls.add("postHide " + name(target) + " " + silent);
    }

    @Override
    public void callPostShow(@NotNull UUID target, boolean silent) {
        this.calls.add("postShow " + name(target) + " " + silent);
    }
}
