package com.minecraftcitiesnetwork.vanish.adapter.openinv;

import com.lishid.openinv.IOpenInv;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

/** Vanished players with {@code vanish.silentchest} open containers silently through OpenInv. */
final class SilentContainerListener implements Listener {

    private final VanishPlugin plugin;
    private final IOpenInv openInv;
    private final SilentContainerLedger ledger = new SilentContainerLedger();

    SilentContainerListener(@NotNull VanishPlugin plugin, @NotNull IOpenInv openInv) {
        this.plugin = plugin;
        this.openInv = openInv;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHide(@NotNull PostPlayerHideEvent event) {
        turnOn(event.getPlayer());
    }

    /** After Vanish's own join handling, so the vanished state is final. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        if (this.plugin.vanishedPlayers().isVanished(event.getPlayer().getUniqueId())) {
            turnOn(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onShow(@NotNull PostPlayerShowEvent event) {
        turnOff(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        turnOff(event.getPlayer());
    }

    /** Every online vanished player, for players already online when the adapter starts. */
    void turnOnForOnlineVanished() {
        for (Player player : this.plugin.getServer().getOnlinePlayers()) {
            if (this.plugin.vanishedPlayers().isVanished(player.getUniqueId())) {
                turnOn(player);
            }
        }
    }

    /** At shutdown: nobody is left with a status the adapter set. */
    void releaseAll() {
        for (UUID id : this.ledger.releaseAll()) {
            this.openInv.setSilentContainerStatus(this.plugin.getServer().getOfflinePlayer(id), false);
        }
    }

    private void turnOn(@NotNull Player player) {
        if (player.hasPermission(Permissions.SILENT_CHEST)
                && this.ledger.turnOn(player.getUniqueId(), this.openInv.getSilentContainerStatus(player))) {
            this.openInv.setSilentContainerStatus(player, true);
        }
    }

    private void turnOff(@NotNull Player player) {
        if (this.ledger.turnOff(player.getUniqueId())) {
            this.openInv.setSilentContainerStatus(player, false);
        }
    }
}
