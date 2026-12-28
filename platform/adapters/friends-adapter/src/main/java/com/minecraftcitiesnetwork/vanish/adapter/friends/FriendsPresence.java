package com.minecraftcitiesnetwork.vanish.adapter.friends;

import com.minecraftcitiesnetwork.friends.api.PresenceFilter;
import com.minecraftcitiesnetwork.vanish.paper.module.VanishPresence;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** What Friends asks before it treats a player as online: {@link VanishPresence}, as Friends' own type. */
record FriendsPresence(@NotNull VanishPresence presence) implements PresenceFilter {

    @Override
    public boolean isHidden(@NotNull UUID player) {
        return this.presence.isHidden(player);
    }

    @Override
    public boolean canSee(@NotNull UUID viewer, @NotNull UUID target) {
        return this.presence.canSee(viewer, target);
    }
}
