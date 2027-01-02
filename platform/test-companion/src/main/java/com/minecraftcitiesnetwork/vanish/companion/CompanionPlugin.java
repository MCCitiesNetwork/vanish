package com.minecraftcitiesnetwork.vanish.companion;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

/** Test-only helpers for Vanish's live tests. Never install on a real server. */
public final class CompanionPlugin extends JavaPlugin {

    @Override
    @SuppressWarnings("UnstableApiUsage")
    public void onEnable() {
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                event -> event.registrar().register("vtest", "Vanish live-test helpers", new LeakCommand(this)));
        SuggestionCommands.register(this);
        getServer().getPluginManager().registerEvents(new QuitProbe(this), this);
    }
}
