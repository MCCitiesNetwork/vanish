package com.minecraftcitiesnetwork.vanish.adapter.libsdisguises;

import com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.nio.file.Path;
import java.util.logging.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Names no LibsDisguises type, so it loads even when LibsDisguises is missing. */
public final class LibsDisguisesModule extends SimplePluginModule<VanishPlugin> {

    private @Nullable Runnable unregister;

    public LibsDisguisesModule() {
    }

    @Override
    public void initialize(@NotNull VanishPlugin plugin, @NotNull Path dataFolder) {
        super.initialize(plugin, dataFolder);
        if (!plugin.getServer().getPluginManager().isPluginEnabled("LibsDisguises")) {
            plugin.getLogger().info("LibsDisguises is not installed; libsdisguises-adapter does nothing.");
            return;
        }
        try {
            this.unregister = LibsDisguisesBinding.register(plugin);
            plugin.getLogger().info("Hooked into LibsDisguises.");
        } catch (LinkageError error) {
            plugin.getLogger().log(Level.SEVERE, "LibsDisguises is enabled but its classes are not reachable.", error);
        }
    }

    @Override
    public void shutdown(@NotNull VanishPlugin plugin) {
        if (this.unregister != null) {
            this.unregister.run();
            this.unregister = null;
        }
        super.shutdown(plugin);
    }
}
