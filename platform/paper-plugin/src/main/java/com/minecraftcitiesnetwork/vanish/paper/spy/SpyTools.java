package com.minecraftcitiesnetwork.vanish.paper.spy;

import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.time.Clock;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;

/** Registers the spy tools. */
public final class SpyTools {

    private SpyTools() {
    }

    /** @return the silent chest listener, which the plugin restores on disable and offers to modules */
    public static @NotNull SilentChestListener register(@NotNull VanishPlugin plugin) {
        PluginManager plugins = plugin.getServer().getPluginManager();
        SilentChestListener silentChests = new SilentChestListener(plugin, plugin.settings(), plugin.vanishedPlayers(),
                plugin.silentChestSessions());
        plugins.registerEvents(silentChests, plugin);
        plugins.registerEvents(new DoubleShiftListener(plugin.settings(), plugin.vanishedPlayers(), silentChests,
                plugin.messages(), plugin.getLogger(), Clock.systemUTC()), plugin);
        NightVisionFeature nightVision = new NightVisionFeature(plugin.settings(), plugin.vanishedPlayers(), plugin.getServer());
        plugins.registerEvents(nightVision, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, nightVision, NightVisionFeature.REFRESH_TICKS,
                NightVisionFeature.REFRESH_TICKS);
        return silentChests;
    }
}
