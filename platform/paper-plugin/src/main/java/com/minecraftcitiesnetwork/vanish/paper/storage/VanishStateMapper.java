package com.minecraftcitiesnetwork.vanish.paper.storage;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Vendor-neutral contract. The SQL lives on the vendor sub-interface. */
public interface VanishStateMapper {

    /** @return the row, or empty when the player has none */
    @NotNull Optional<VanishStateEntity> selectByUuid(@NotNull UUID playerUuid);

    @NotNull List<UUID> selectVanished();

    /** Sets vanished, creating the row with {@code defaultItemPickups} if absent. */
    int upsertVanished(@NotNull UUID playerUuid, boolean vanished, boolean defaultItemPickups);

    /** Sets itemPickups, creating the row with {@code defaultVanished} if absent. */
    int upsertItemPickups(@NotNull UUID playerUuid, boolean itemPickups, boolean defaultVanished);
}
