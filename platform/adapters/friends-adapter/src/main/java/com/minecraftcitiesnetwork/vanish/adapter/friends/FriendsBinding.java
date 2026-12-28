package com.minecraftcitiesnetwork.vanish.adapter.friends;

import com.minecraftcitiesnetwork.friends.api.FriendsApi;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.module.VanishPresence;
import java.util.Optional;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** The only place, with {@link FriendsPresence} and {@link FriendsListener}, that names Friends types. */
final class FriendsBinding {

    private FriendsBinding() {
    }

    /** @return an action that undoes everything registered here */
    static @NotNull Runnable register(@NotNull VanishPlugin plugin) {
        return Optional.ofNullable(plugin.getServer().getServicesManager().load(FriendsApi.class))
                .map(friends -> register(plugin, friends))
                .orElseGet(() -> withoutService(plugin));
    }

    private static @NotNull Runnable withoutService(@NotNull VanishPlugin plugin) {
        plugin.getLogger().info("Friends is installed but has not registered its service; friends-adapter does nothing.");
        return () -> { };
    }

    private static @NotNull Runnable register(@NotNull VanishPlugin plugin, @NotNull FriendsApi friends) {
        FriendsPresence presence = new FriendsPresence(new VanishPresence(plugin.vanishedPlayers(), plugin.checker()));
        FriendsListener listener = new FriendsListener(friends, plugin.vanishedPlayers(), plugin.checker(),
                plugin.settings(), plugin.getLogger());
        friends.addPresenceFilter(presence);
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        return () -> {
            HandlerList.unregisterAll(listener);
            friends.removePresenceFilter(presence);
        };
    }
}
