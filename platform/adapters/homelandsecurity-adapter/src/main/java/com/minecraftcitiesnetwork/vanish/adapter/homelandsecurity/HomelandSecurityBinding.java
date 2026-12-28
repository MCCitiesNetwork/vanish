package com.minecraftcitiesnetwork.vanish.adapter.homelandsecurity;

import com.minecraftcitiesnetwork.homelandsecurity.api.presence.PresenceFilter;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.module.VanishPresence;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.ServicesManager;
import org.jetbrains.annotations.NotNull;

/**
 * The only place, with {@link HomelandSecurityPresence}, that names HomelandSecurity types.
 * HomelandSecurity looks filters up in Bukkit's services rather than taking them through its own
 * service, which it registers only once its start-up has finished.
 */
final class HomelandSecurityBinding {

    private HomelandSecurityBinding() {
    }

    /** @return an action that undoes everything registered here */
    static @NotNull Runnable register(@NotNull VanishPlugin plugin) {
        ServicesManager services = plugin.getServer().getServicesManager();
        PresenceFilter presence = new HomelandSecurityPresence(new VanishPresence(plugin.vanishedPlayers(), plugin.checker()));
        services.register(PresenceFilter.class, presence, plugin, ServicePriority.Normal);
        return () -> services.unregister(PresenceFilter.class, presence);
    }
}
