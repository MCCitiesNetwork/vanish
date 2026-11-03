package com.minecraftcitiesnetwork.vanish.adapter.vault;

import com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.nio.file.Path;
import java.util.logging.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Names no Vault type, so it loads even when Vault is missing. */
public final class VaultModule extends SimplePluginModule<VanishPlugin> {

    private @Nullable Runnable unregister;

    public VaultModule() {
    }

    @Override
    public void initialize(@NotNull VanishPlugin plugin, @NotNull Path dataFolder) {
        super.initialize(plugin, dataFolder);
        if (!plugin.getServer().getPluginManager().isPluginEnabled("Vault")) {
            plugin.getLogger().info("Vault is not installed; vault-adapter does nothing.");
            return;
        }
        try {
            this.unregister = VaultBinding.register(plugin);
            if (this.unregister != null) {
                plugin.getLogger().info("Hooked into Vault.");
            }
        } catch (LinkageError error) {
            plugin.getLogger().log(Level.SEVERE, "Vault is enabled but its classes are not reachable.", error);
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
