package com.minecraftcitiesnetwork.vanish.adapter.discordsrv;

import com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.nio.file.Path;
import java.util.logging.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Names no DiscordSRV type, so it loads even when DiscordSRV is missing. */
public final class DiscordSrvModule extends SimplePluginModule<VanishPlugin> {

    private @Nullable Runnable unregister;

    public DiscordSrvModule() {
    }

    @Override
    public void initialize(@NotNull VanishPlugin plugin, @NotNull Path dataFolder) {
        super.initialize(plugin, dataFolder);
        if (!plugin.getServer().getPluginManager().isPluginEnabled("DiscordSRV")) {
            plugin.getLogger().info("DiscordSRV is not installed; discordsrv-adapter does nothing.");
            return;
        }
        try {
            this.unregister = DiscordSrvBinding.register(plugin);
            plugin.getLogger().info("Hooked into DiscordSRV.");
        } catch (LinkageError error) {
            plugin.getLogger().log(Level.SEVERE, "DiscordSRV is enabled but its classes are not reachable.", error);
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
