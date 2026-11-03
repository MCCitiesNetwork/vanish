package com.minecraftcitiesnetwork.vanish.paper.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;

/** Finds keys the bundled file has and the operator's file lacks, so an upgrade does not add them silently. */
public final class MissingKeys {

    private MissingKeys() {
    }

    public static @NotNull List<String> find(@NotNull ConfigurationNode bundled, @NotNull ConfigurationNode operator) {
        List<String> missing = new ArrayList<>();
        collect(bundled, operator, missing);
        return missing;
    }

    public static @NotNull String dottedPath(@NotNull ConfigurationNode node) {
        StringBuilder path = new StringBuilder();
        for (Object part : node.path()) {
            if (!path.isEmpty()) {
                path.append('.');
            }
            path.append(part);
        }
        return path.toString();
    }

    private static void collect(@NotNull ConfigurationNode bundled, @NotNull ConfigurationNode operator,
                                @NotNull List<String> missing) {
        for (Map.Entry<Object, ? extends ConfigurationNode> entry : bundled.childrenMap().entrySet()) {
            ConfigurationNode theirs = operator.node(entry.getKey());
            if (theirs.virtual()) {
                missing.add(dottedPath(entry.getValue()));
            } else if (entry.getValue().isMap()) {
                collect(entry.getValue(), theirs, missing);
            }
        }
    }
}
