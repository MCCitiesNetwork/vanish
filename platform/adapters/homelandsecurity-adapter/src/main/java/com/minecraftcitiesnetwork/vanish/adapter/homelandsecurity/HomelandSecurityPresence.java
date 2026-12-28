package com.minecraftcitiesnetwork.vanish.adapter.homelandsecurity;

import com.minecraftcitiesnetwork.homelandsecurity.api.presence.PresenceFilter;
import com.minecraftcitiesnetwork.vanish.paper.module.VanishPresence;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** What HomelandSecurity asks before it treats a player as online: {@link VanishPresence}, as HomelandSecurity's own type. */
record HomelandSecurityPresence(@NotNull VanishPresence presence) implements PresenceFilter {

    @Override
    public boolean isHidden(@NotNull UUID player) {
        return this.presence.isHidden(player);
    }

    @Override
    public boolean canSee(@NotNull UUID viewer, @NotNull UUID target) {
        return this.presence.canSee(viewer, target);
    }
}
