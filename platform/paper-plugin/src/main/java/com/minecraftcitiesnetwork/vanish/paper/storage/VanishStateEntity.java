package com.minecraftcitiesnetwork.vanish.paper.storage;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** One row of PlayerVanishState. */
public record VanishStateEntity(@NotNull UUID playerUuid, boolean vanished, boolean itemPickups) {
}
