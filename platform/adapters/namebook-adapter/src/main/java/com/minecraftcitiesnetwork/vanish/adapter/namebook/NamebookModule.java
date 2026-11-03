package com.minecraftcitiesnetwork.vanish.adapter.namebook;

import com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.nio.file.Path;
import java.util.logging.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Names no Namebook type, so it loads even when Namebook is missing. */
public final class NamebookModule extends SimplePluginModule<VanishPlugin> {

    private @Nullable Runnable unregister;

    public NamebookModule() {
    }

    @Override
    public void initialize(@NotNull VanishPlugin plugin, @NotNull Path dataFolder) {
        super.initialize(plugin, dataFolder);
        if (!plugin.getServer().getPluginManager().isPluginEnabled("Namebook")) {
            plugin.getLogger().info("Namebook is not installed; namebook-adapter does nothing.");
            return;
        }
        try {
            this.unregister = NamebookBinding.install(plugin);
            if (this.unregister != null) {
                plugin.getLogger().info("Hooked into Namebook.");
            }
        } catch (LinkageError error) {
            plugin.getLogger().log(Level.SEVERE, "Namebook is enabled but its classes are not reachable.", error);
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
