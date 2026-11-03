package com.minecraftcitiesnetwork.vanish.paper.command;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Who a command names. */
public sealed interface Target {

    record Online(@NotNull UUID id, @NotNull String name) implements Target {
    }

    record Offline(@NotNull UUID id, @NotNull String name) implements Target {
    }

    record Unknown(@NotNull String input) implements Target {
    }
}
