package com.minecraftcitiesnetwork.vanish.adapter.essentials;

import com.earth2me.essentials.Essentials;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import org.bukkit.event.HandlerList;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

/** The only place, with {@link EssentialsListener}, that names Essentials types. */
final class EssentialsBinding {

    private EssentialsBinding() {
    }

    /** @return an action that undoes everything registered here */
    static @NotNull Runnable register(@NotNull VanishPlugin plugin) {
        Essentials essentials = (Essentials) plugin.getServer().getPluginManager().getPlugin("Essentials");
        if (essentials == null) {
            throw new IllegalStateException("Essentials is enabled but could not be found.");
        }
        EssentialsListener listener = new EssentialsListener(plugin, essentials);
        listener.rehideVanished();
        BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(plugin, listener::rehideVanished,
                EssentialsListener.REHIDE_PERIOD_TICKS, EssentialsListener.REHIDE_PERIOD_TICKS);
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        // Nobody is un-hidden here: when Vanish stops it reveals everyone, which runs the show events.
        return () -> {
            task.cancel();
            HandlerList.unregisterAll(listener);
        };
    }
}
