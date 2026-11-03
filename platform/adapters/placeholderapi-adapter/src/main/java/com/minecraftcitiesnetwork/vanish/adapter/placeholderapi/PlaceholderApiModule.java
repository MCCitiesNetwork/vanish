package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.module.PartnerHook;
import java.nio.file.Path;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Names no PlaceholderAPI type, so it loads even when PlaceholderAPI is missing. */
public final class PlaceholderApiModule extends SimplePluginModule<VanishPlugin> {

    private @Nullable PartnerHook hook;

    public PlaceholderApiModule() {
    }

    @Override
    public void initialize(@NotNull VanishPlugin plugin, @NotNull Path dataFolder) {
        super.initialize(plugin, dataFolder);
        this.hook = PartnerHook.attach(plugin, "PlaceholderAPI", "placeholderapi-adapter", () -> PlaceholderApiBinding.register(plugin));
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
