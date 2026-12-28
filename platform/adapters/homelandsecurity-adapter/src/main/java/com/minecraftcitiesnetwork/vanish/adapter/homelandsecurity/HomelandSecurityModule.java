package com.minecraftcitiesnetwork.vanish.adapter.homelandsecurity;

import com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.module.PartnerHook;
import java.nio.file.Path;
import org.jetbrains.annotations.NotNull;

/** Names no HomelandSecurity type, so it loads even when HomelandSecurity is missing. */
public final class HomelandSecurityModule extends SimplePluginModule<VanishPlugin> {

    /** Undoes the hook; does nothing until there is one. */
    private Runnable unhook = () -> { };

    public HomelandSecurityModule() {
    }

    @Override
    public void initialize(@NotNull VanishPlugin plugin, @NotNull Path dataFolder) {
        super.initialize(plugin, dataFolder);
        PartnerHook hook = PartnerHook.attach(plugin, "HomelandSecurity", "homelandsecurity-adapter", () -> HomelandSecurityBinding.register(plugin));
        this.unhook = hook::detach;
    }

    @Override
    public void shutdown(@NotNull VanishPlugin plugin) {
        this.unhook.run();
        this.unhook = () -> { };
        super.shutdown(plugin);
    }
}
