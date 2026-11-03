package com.minecraftcitiesnetwork.vanish.adapter.openinv;

import com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.nio.file.Path;
import java.util.logging.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Names no OpenInv type, so it loads even when OpenInv is missing. */
public final class OpenInvModule extends SimplePluginModule<VanishPlugin> {

    private @Nullable Runnable unregister;

    public OpenInvModule() {
    }

    @Override
    public void initialize(@NotNull VanishPlugin plugin, @NotNull Path dataFolder) {
        super.initialize(plugin, dataFolder);
        if (!plugin.getServer().getPluginManager().isPluginEnabled("OpenInv")) {
            plugin.getLogger().info("OpenInv is not installed; openinv-adapter does nothing.");
            return;
        }
        try {
            this.unregister = OpenInvBinding.register(plugin);
            plugin.getLogger().info("Hooked into OpenInv.");
        } catch (LinkageError error) {
            plugin.getLogger().log(Level.SEVERE, "OpenInv is enabled but its classes are not reachable.", error);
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
