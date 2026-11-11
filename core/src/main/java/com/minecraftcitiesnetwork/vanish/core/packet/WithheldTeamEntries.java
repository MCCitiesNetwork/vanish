package com.minecraftcitiesnetwork.vanish.core.packet;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;

/**
 * Team entries kept from a viewer's client because the player was hidden. The client never learnt of them,
 * so their removal must be kept back too, even once the player is visible again: a vanilla client throws on
 * removing a name from a team the name is not in, and disconnects.
 *
 * <p>A viewer's packets are all sent on that viewer's one network thread, which is the only writer of their
 * entries; {@link #forgetViewer} and {@link #clear} run on the main thread and only drop whole viewers.
 */
public final class WithheldTeamEntries {

    /** Viewer to lower-case player name to the team it was withheld from. A viewer with none has no map. */
    private final Map<UUID, Map<String, String>> byViewer = new ConcurrentHashMap<>();

    /** For the packet gate's fast path. */
    public boolean isEmpty() {
        return this.byViewer.isEmpty();
    }

    public boolean isEmpty(@NotNull UUID viewer) {
        return !this.byViewer.containsKey(viewer);
    }

    /** @return the names to send for a team creation or addition; hidden ones are withheld and remembered */
    public @NotNull List<String> added(@NotNull UUID viewer, @NotNull String team, @NotNull Collection<String> names,
                                       @NotNull Set<String> hiddenLowerCaseNames) {
        List<String> sent = new ArrayList<>(names.size());
        for (String name : names) {
            String key = name.toLowerCase(Locale.ROOT);
            if (hiddenLowerCaseNames.contains(key)) {
                this.byViewer.computeIfAbsent(viewer, ignored -> new ConcurrentHashMap<>()).put(key, team);
            } else {
                // The client now holds the name in this team, which replaces any withheld entry.
                Map<String, String> withheld = this.byViewer.get(viewer);
                if (withheld != null) {
                    withheld.remove(key);
                }
                sent.add(name);
            }
        }
        dropIfEmpty(viewer);
        return sent;
    }

    /** @return the names to send for a removal from a team; withheld entries and hidden names are kept back */
    public @NotNull List<String> removed(@NotNull UUID viewer, @NotNull String team, @NotNull Collection<String> names,
                                         @NotNull Set<String> hiddenLowerCaseNames) {
        Map<String, String> withheld = this.byViewer.get(viewer);
        List<String> sent = new ArrayList<>(names.size());
        for (String name : names) {
            String key = name.toLowerCase(Locale.ROOT);
            boolean wasWithheld = withheld != null && withheld.remove(key, team);
            if (!wasWithheld && !hiddenLowerCaseNames.contains(key)) {
                sent.add(name);
            }
        }
        dropIfEmpty(viewer);
        return sent;
    }

    public void teamRemoved(@NotNull UUID viewer, @NotNull String team) {
        Map<String, String> withheld = this.byViewer.get(viewer);
        if (withheld != null) {
            withheld.values().removeIf(team::equals);
            dropIfEmpty(viewer);
        }
    }

    public void forgetViewer(@NotNull UUID viewer) {
        this.byViewer.remove(viewer);
    }

    public void clear() {
        this.byViewer.clear();
    }

    /** Keeps {@link #isEmpty()} exact. */
    private void dropIfEmpty(@NotNull UUID viewer) {
        Map<String, String> withheld = this.byViewer.get(viewer);
        if (withheld != null && withheld.isEmpty()) {
            this.byViewer.remove(viewer, withheld);
        }
    }
}
