package com.minecraftcitiesnetwork.vanish.core.visibility;

import com.minecraftcitiesnetwork.vanish.core.packet.WithheldTeamEntries;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.jetbrains.annotations.NotNull;

/**
 * Which vanished player is hidden from which viewer, the hidden players' names for suggestion filtering,
 * and entity IDs for packet filtering. Written on the main thread; read from network threads, which is
 * why every collection is concurrent and {@link #nobodyHidden()} is a single atomic read.
 */
public final class VisibilityRegistry {

    private final Map<UUID, Set<UUID>> hiddenByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, String> lowerCaseNames = new ConcurrentHashMap<>();
    private final Map<Integer, UUID> playersByEntity = new ConcurrentHashMap<>();
    private final AtomicInteger hiddenPairs = new AtomicInteger();
    private final WithheldTeamEntries withheldTeamEntries = new WithheldTeamEntries();

    public void hide(@NotNull UUID viewer, @NotNull UUID target, @NotNull String targetName) {
        this.lowerCaseNames.put(target, targetName.toLowerCase(Locale.ROOT));
        if (this.hiddenByViewer.computeIfAbsent(viewer, key -> ConcurrentHashMap.newKeySet()).add(target)) {
            this.hiddenPairs.incrementAndGet();
        }
    }

    public void show(@NotNull UUID viewer, @NotNull UUID target) {
        Set<UUID> targets = this.hiddenByViewer.get(viewer);
        if (targets != null && targets.remove(target)) {
            this.hiddenPairs.decrementAndGet();
        }
    }

    public boolean isHidden(@NotNull UUID viewer, @NotNull UUID target) {
        Set<UUID> targets = this.hiddenByViewer.get(viewer);
        return targets != null && targets.contains(target);
    }

    public @NotNull Set<UUID> hiddenFrom(@NotNull UUID viewer) {
        Set<UUID> targets = this.hiddenByViewer.get(viewer);
        return targets == null ? Set.of() : Set.copyOf(targets);
    }

    /** Lower-case names of the players hidden from this viewer. */
    public @NotNull Set<String> hiddenNamesFor(@NotNull UUID viewer) {
        Set<String> names = new HashSet<>();
        for (UUID target : hiddenFrom(viewer)) {
            String name = this.lowerCaseNames.get(target);
            if (name != null) {
                names.add(name);
            }
        }
        return Set.copyOf(names);
    }

    public boolean nobodyHidden() {
        return this.hiddenPairs.get() == 0;
    }

    /** Team entries the team filter kept from viewers; they outlive the hiding. */
    public @NotNull WithheldTeamEntries withheldTeamEntries() {
        return this.withheldTeamEntries;
    }

    /** Removes a player who left, both as a viewer and as a hidden target. */
    public void forgetPlayer(@NotNull UUID player) {
        Set<UUID> asViewer = this.hiddenByViewer.remove(player);
        if (asViewer != null) {
            this.hiddenPairs.addAndGet(-asViewer.size());
        }
        for (Set<UUID> targets : this.hiddenByViewer.values()) {
            if (targets.remove(player)) {
                this.hiddenPairs.decrementAndGet();
            }
        }
        this.lowerCaseNames.remove(player);
        this.withheldTeamEntries.forgetViewer(player);
    }

    /** Every hidden pair, viewer to targets. */
    public @NotNull Map<UUID, Set<UUID>> snapshot() {
        Map<UUID, Set<UUID>> copy = new HashMap<>();
        this.hiddenByViewer.forEach((viewer, targets) -> {
            if (!targets.isEmpty()) {
                copy.put(viewer, Set.copyOf(targets));
            }
        });
        return Map.copyOf(copy);
    }

    public void clear() {
        this.hiddenByViewer.clear();
        this.lowerCaseNames.clear();
        this.hiddenPairs.set(0);
        this.withheldTeamEntries.clear();
    }

    public void trackEntity(int entityId, @NotNull UUID player) {
        this.playersByEntity.put(entityId, player);
    }

    public void untrackEntity(int entityId) {
        this.playersByEntity.remove(entityId);
    }

    /** Only if the ID still maps to this player. */
    public void untrackEntity(int entityId, @NotNull UUID player) {
        this.playersByEntity.remove(entityId, player);
    }

    /** Whether the entity is a player hidden from the viewer. Packet threads; allocates nothing. */
    public boolean isEntityHidden(@NotNull UUID viewer, int entityId) {
        UUID player = this.playersByEntity.get(entityId);
        return player != null && isHidden(viewer, player);
    }

    public @NotNull Optional<UUID> playerForEntity(int entityId) {
        return Optional.ofNullable(this.playersByEntity.get(entityId));
    }
}
