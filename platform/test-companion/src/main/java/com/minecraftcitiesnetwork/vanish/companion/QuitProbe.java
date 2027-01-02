package com.minecraftcitiesnetwork.vanish.companion;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Logs whether a leaving player carries the "vanished" marker, as the quit is handled and a tick later. */
final class QuitProbe implements Listener {

    private final Plugin plugin;

    QuitProbe(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        Player player = event.getPlayer();
        log("quit", player);
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> log("after", player));
    }

    @SuppressWarnings("deprecation") // the "vanished" metadata is the API other plugins read
    private void log(@NotNull String when, @NotNull Player player) {
        this.plugin.getLogger().info("marker " + when + " " + player.getName() + " " + player.hasMetadata("vanished"));
    }
}
