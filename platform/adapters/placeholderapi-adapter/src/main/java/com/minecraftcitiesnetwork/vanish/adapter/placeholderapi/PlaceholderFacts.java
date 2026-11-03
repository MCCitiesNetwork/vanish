package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * What {@code %vanish_*%} needs about the requesting player. Each answer is worked out only when a
 * placeholder asks for it: scoreboards request placeholders for every player many times a second.
 */
interface PlaceholderFacts {

    boolean vanished();

    /** Null when the player is offline. */
    @Nullable Integer useLevel();

    /** Null when the player is offline. */
    @Nullable Integer seeLevel();

    /** Sorted, case-insensitively. */
    @NotNull List<String> visibleVanishedNames();

    int visibleOnlineCount();

    @NotNull String yes();

    @NotNull String no();

    @NotNull String prefix();

    @NotNull String suffix();
}
