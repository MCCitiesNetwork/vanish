package com.minecraftcitiesnetwork.vanish.adapter.discordsrv;

import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** The only place, with {@link DiscordAnnouncer}, that names DiscordSRV types. */
final class DiscordSrvBinding {

    private DiscordSrvBinding() {
    }

    /** @return an action that undoes everything registered here */
    static @NotNull Runnable register(@NotNull VanishPlugin plugin) {
        DiscordAnnouncer announcer = new DiscordAnnouncer(plugin);
        plugin.getServer().getPluginManager().registerEvents(announcer, plugin);
        return () -> HandlerList.unregisterAll(announcer);
    }
}
