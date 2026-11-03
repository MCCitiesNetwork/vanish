package com.minecraftcitiesnetwork.vanish.adapter.openinv;

import com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.module.PartnerHook;
import java.nio.file.Path;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Names no OpenInv type, so it loads even when OpenInv is missing. */
public final class OpenInvModule extends SimplePluginModule<VanishPlugin> {

    private @Nullable PartnerHook hook;

    public OpenInvModule() {
    }

    @Override
    public void initialize(@NotNull VanishPlugin plugin, @NotNull Path dataFolder) {
        super.initialize(plugin, dataFolder);
        this.hook = PartnerHook.attach(plugin, "OpenInv", "openinv-adapter", () -> OpenInvBinding.register(plugin));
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
