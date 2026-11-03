package com.minecraftcitiesnetwork.vanish.adapter.openinv;

import com.lishid.openinv.IOpenInv;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** The only place, with {@link SilentContainerListener}, that names OpenInv types. */
final class OpenInvBinding {

    private OpenInvBinding() {
    }

    /** @return an action that undoes everything registered here */
    static @NotNull Runnable register(@NotNull VanishPlugin plugin) {
        Plugin openInvPlugin = plugin.getServer().getPluginManager().getPlugin("OpenInv");
        if (!(openInvPlugin instanceof IOpenInv openInv)) {
            throw new IllegalStateException("OpenInv is enabled but does not offer its API.");
        }
        SilentContainerListener listener = new SilentContainerListener(plugin, openInv);
        // OpenInv opens containers silently now; two silent-chest systems would fight.
        plugin.silentChests().disable();
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        listener.turnOnForOnlineVanished();
        return () -> {
            HandlerList.unregisterAll(listener);
            listener.releaseAll();
            plugin.silentChests().enable();
        };
    }
}
