package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.minecraftcitiesnetwork.vanish.core.packet.PlayerPositions;
import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** The last known positions of the players hidden from one viewer. */
final class HiddenPositions {

    private HiddenPositions() {
    }

    static @NotNull List<Position> of(@NotNull VisibilityRegistry registry, @NotNull PlayerPositions positions,
                                      @NotNull UUID viewer) {
        List<Position> hidden = new ArrayList<>();
        for (UUID target : registry.hiddenFrom(viewer)) {
            Position position = positions.of(target);
            if (position != null) {
                hidden.add(position);
            }
        }
        return hidden;
    }
}
