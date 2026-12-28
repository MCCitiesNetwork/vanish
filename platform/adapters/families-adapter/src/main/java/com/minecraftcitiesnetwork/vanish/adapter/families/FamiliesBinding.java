package com.minecraftcitiesnetwork.vanish.adapter.families;

import com.minecraftcitiesnetwork.families.api.FamiliesApi;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.module.VanishPresence;
import java.util.Optional;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** The only place, with {@link FamiliesPresence} and {@link FamiliesListener}, that names Families types. */
final class FamiliesBinding {

    private FamiliesBinding() {
    }

    /** @return an action that undoes everything registered here */
    static @NotNull Runnable register(@NotNull VanishPlugin plugin) {
        return Optional.ofNullable(plugin.getServer().getServicesManager().load(FamiliesApi.class))
                .map(families -> register(plugin, families))
                .orElseGet(() -> withoutService(plugin));
    }

    private static @NotNull Runnable withoutService(@NotNull VanishPlugin plugin) {
        plugin.getLogger().info("Families is installed but has not registered its service; families-adapter does nothing.");
        return () -> { };
    }

    private static @NotNull Runnable register(@NotNull VanishPlugin plugin, @NotNull FamiliesApi families) {
        FamiliesPresence presence = new FamiliesPresence(new VanishPresence(plugin.vanishedPlayers(), plugin.checker()));
        FamiliesListener listener = new FamiliesListener(families, plugin.vanishedPlayers(), plugin.checker(),
                plugin.settings());
        families.addPresenceFilter(presence);
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        return () -> {
            HandlerList.unregisterAll(listener);
            families.removePresenceFilter(presence);
        };
    }
}
