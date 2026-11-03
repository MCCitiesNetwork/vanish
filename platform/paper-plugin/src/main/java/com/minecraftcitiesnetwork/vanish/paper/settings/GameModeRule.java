package com.minecraftcitiesnetwork.vanish.paper.settings;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/** A game mode to switch to, or KEEP, with per-world overrides. */
@ConfigSerializable
public record GameModeRule(
        @Setting("default") @Required @NotNull String defaultMode,
        @Setting("worlds") @Required @NotNull Map<String, String> worlds
) {
    public static final String KEEP = "KEEP";

    private static final Set<String> VALID = Set.of(KEEP, "SURVIVAL", "CREATIVE", "ADVENTURE", "SPECTATOR");

    public GameModeRule {
        defaultMode = normalise(defaultMode);
        Map<String, String> normalised = new HashMap<>();
        worlds.forEach((world, mode) -> normalised.put(world, normalise(mode)));
        worlds = Map.copyOf(normalised);
    }

    /** The mode for a world in upper case: a {@code GameMode} name, or {@link #KEEP}. */
    public @NotNull String forWorld(@NotNull String world) {
        return this.worlds.getOrDefault(world, this.defaultMode);
    }

    private static @NotNull String normalise(@NotNull String mode) {
        String upper = mode.strip().toUpperCase(Locale.ROOT);
        if (!VALID.contains(upper)) {
            throw new IllegalArgumentException(
                    "Unknown game mode '" + mode + "': use KEEP, SURVIVAL, CREATIVE, ADVENTURE or SPECTATOR");
        }
        return upper;
    }
}
