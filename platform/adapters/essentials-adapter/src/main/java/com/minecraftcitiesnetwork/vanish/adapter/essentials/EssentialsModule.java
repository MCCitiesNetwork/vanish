package com.minecraftcitiesnetwork.vanish.adapter.essentials;

import com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.module.PartnerHook;
import java.nio.file.Path;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Names no Essentials type, so it loads even when Essentials is missing. */
public final class EssentialsModule extends SimplePluginModule<VanishPlugin> {

    private @Nullable PartnerHook hook;

    public EssentialsModule() {
    }

    @Override
    public void initialize(@NotNull VanishPlugin plugin, @NotNull Path dataFolder) {
        super.initialize(plugin, dataFolder);
        this.hook = PartnerHook.attach(plugin, "Essentials", "essentials-adapter", () -> EssentialsBinding.register(plugin));
    }

    @Override
    public void shutdown(@NotNull VanishPlugin plugin) {
        if (this.hook != null) {
            this.hook.detach();
            this.hook = null;
        }
        super.shutdown(plugin);
    }
}
