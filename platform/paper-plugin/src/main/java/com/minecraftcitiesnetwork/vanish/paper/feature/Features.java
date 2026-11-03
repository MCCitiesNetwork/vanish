package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.time.Clock;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;

/** Registers every feature listener and task. Each reads its setting when it runs, so a reload needs nothing here. */
public final class Features {

    private Features() {
    }

    public static void register(@NotNull VanishPlugin plugin) {
        PluginManager plugins = plugin.getServer().getPluginManager();
        plugins.registerEvents(new ProtectionListener(plugin.settings(), plugin.vanishedPlayers(), plugin.sessions(),
                Clock.systemUTC()), plugin);
        plugins.registerEvents(new RestrictionListener(plugin.settings(), plugin.vanishedPlayers(), plugin.messages()), plugin);
        plugins.registerEvents(new ChatListener(plugin.settings(), plugin.vanishedPlayers(), plugin.messages()), plugin);
        plugins.registerEvents(new CommandListener(plugin.settings(), plugin.vanishedPlayers(), plugin.checker(),
                plugin.messages(), plugin.getServer()), plugin);
        plugins.registerEvents(new BroadcastListener(plugin.settings(), plugin.checker(), plugin.messages(), plugin.messageTags()), plugin);
        plugins.registerEvents(new StateChangeCommandListener(plugin.settings(), plugin.getServer(), plugin.getLogger()), plugin);
        plugins.registerEvents(new ServerListListener(plugin.settings(), plugin.vanishedPlayers(), plugin.getLogger()), plugin);
        plugins.registerEvents(new SuggestionFilterListener(plugin.settings(), plugin.registry()), plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, new ActionBarTask(plugin.settings(), plugin.vanishedPlayers(),
                plugin.messages(), plugin.messageTags(), plugin.getServer(), plugin.getLogger()), ActionBarTask.PERIOD_TICKS, ActionBarTask.PERIOD_TICKS);
    }
}
