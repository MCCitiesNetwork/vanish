package com.minecraftcitiesnetwork.vanish.adapter.libsdisguises;

import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** The only place, with {@link DisguiseListener}, that names LibsDisguises types. */
final class LibsDisguisesBinding {

    private LibsDisguisesBinding() {
    }

    /** @return an action that undoes everything registered here */
    static @NotNull Runnable register(@NotNull VanishPlugin plugin) {
        DisguiseListener listener = new DisguiseListener(plugin);
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        return () -> HandlerList.unregisterAll(listener);
    }
}
