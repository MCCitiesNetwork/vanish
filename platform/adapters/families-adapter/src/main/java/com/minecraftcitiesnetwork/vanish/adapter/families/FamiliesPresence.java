package com.minecraftcitiesnetwork.vanish.adapter.families;

import com.minecraftcitiesnetwork.families.api.PresenceFilter;
import com.minecraftcitiesnetwork.vanish.paper.module.VanishPresence;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** What Families asks before it treats a player as online: {@link VanishPresence}, as Families' own type. */
record FamiliesPresence(@NotNull VanishPresence presence) implements PresenceFilter {

    @Override
    public boolean isHidden(@NotNull UUID player) {
        return this.presence.isHidden(player);
    }

    @Override
    public boolean canSee(@NotNull UUID viewer, @NotNull UUID target) {
        return this.presence.canSee(viewer, target);
    }
}
