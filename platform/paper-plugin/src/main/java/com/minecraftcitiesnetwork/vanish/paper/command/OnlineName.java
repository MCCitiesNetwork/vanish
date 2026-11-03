package com.minecraftcitiesnetwork.vanish.paper.command;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;

public record OnlineName(@NotNull UUID id, @NotNull String name) {
}
