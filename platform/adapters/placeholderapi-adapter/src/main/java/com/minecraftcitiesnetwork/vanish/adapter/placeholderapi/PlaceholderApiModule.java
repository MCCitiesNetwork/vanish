package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.nio.file.Path;
import java.util.logging.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Names no PlaceholderAPI type, so it loads even when PlaceholderAPI is missing. */
public final class PlaceholderApiModule extends SimplePluginModule<VanishPlugin> {

    private @Nullable Runnable unregister;

    public PlaceholderApiModule() {
    }

    @Override
    public void initialize(@NotNull VanishPlugin plugin, @NotNull Path dataFolder) {
        super.initialize(plugin, dataFolder);
        if (!plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            plugin.getLogger().info("PlaceholderAPI is not installed; placeholderapi-adapter does nothing.");
            return;
        }
        try {
            this.unregister = PlaceholderApiBinding.register(plugin);
            plugin.getLogger().info("Hooked into PlaceholderAPI.");
        } catch (LinkageError error) {
            plugin.getLogger().log(Level.SEVERE, "PlaceholderAPI is enabled but its classes are not reachable.", error);
        }
    }

    @Override
    public void shutdown(@NotNull VanishPlugin plugin) {
        if (this.unregister != null) {
            this.unregister.run();
            this.unregister = null;
        }
        unregisterListeners();
        super.shutdown(plugin);
    }
}
