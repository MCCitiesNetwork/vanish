package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** What {@code %vanish_*%} needs about the requesting player, gathered on the main thread. */
public record PlaceholderFacts(boolean vanished, @Nullable Integer useLevel, @Nullable Integer seeLevel,
                               @NotNull List<String> visibleVanishedNames, int visibleOnlineCount,
                               @NotNull String yes, @NotNull String no, @NotNull String prefix, @NotNull String suffix) {
}
