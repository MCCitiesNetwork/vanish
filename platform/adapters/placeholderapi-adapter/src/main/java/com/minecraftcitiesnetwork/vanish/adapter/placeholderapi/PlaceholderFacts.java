package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import java.util.List;
import java.util.OptionalInt;
import org.jetbrains.annotations.NotNull;

/**
 * What {@code %vanish_*%} needs about the requesting player. Each answer is worked out only when a
 * placeholder asks for it: scoreboards request placeholders for every player many times a second.
 */
interface PlaceholderFacts {

    boolean vanished();

    /** Empty when the player is offline. */
    @NotNull OptionalInt useLevel();

    /** Empty when the player is offline. */
    @NotNull OptionalInt seeLevel();

    /** Sorted, case-insensitively. */
    @NotNull List<String> visibleVanishedNames();

    int visibleOnlineCount();

    @NotNull String yes();

    @NotNull String no();

    @NotNull String prefix();

    @NotNull String suffix();
}
