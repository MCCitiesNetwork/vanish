package com.minecraftcitiesnetwork.vanish.adapter.essentials;

import com.earth2me.essentials.Essentials;
import com.earth2me.essentials.User;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Keeps Essentials' hidden flag in step with Vanish, so /list, /who and /near leave vanished players out. */
final class EssentialsListener implements Listener {

    static final long REHIDE_PERIOD_TICKS = 100;

    private final VanishPlugin plugin;
    private final Essentials essentials;
    /** AFK players hidden a tick early by {@link #onCommand}; main thread only. */
    private final Set<UUID> hiddenBeforeVanish = new HashSet<>();

    EssentialsListener(@NotNull VanishPlugin plugin, @NotNull Essentials essentials) {
        this.plugin = plugin;
        this.essentials = essentials;
    }

    /** After Vanish's own join handling, so the vanished state is final. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        User user = user(event.getPlayer());
        if (user != null) {
            user.setHidden(this.plugin.vanishedPlayers().isVanished(event.getPlayer().getUniqueId()));
        }
    }

    /** After the vanish, which may still fail between {@code PlayerHideEvent} and here. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onHide(@NotNull PostPlayerHideEvent event) {
        User user = user(event.getPlayer());
        if (user == null) {
            return;
        }
        // Two vanish systems must not fight over one player.
        if (user.isVanished()) {
            user.setVanished(false);
        }
        this.hiddenBeforeVanish.remove(event.getPlayer().getUniqueId());
        user.setHidden(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onShow(@NotNull PostPlayerShowEvent event) {
        User user = user(event.getPlayer());
        if (user != null) {
            user.setHidden(false);
        }
    }

    /**
     * Running a command takes a player out of AFK, and Essentials announces that unless the player is
     * hidden. An AFK player about to vanish is hidden a tick early, and un-hidden if no vanish followed.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommand(@NotNull PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        Session session = this.plugin.sessions().get(id);
        if (session == null || !session.access().mayVanish() || this.plugin.vanishedPlayers().isVanished(id)
                || !VanishCommandLine.isVanishCommand(event.getMessage())) {
            return;
        }
        User user = user(player);
        if (user == null || !user.isAfk() || user.isHidden()) {
            return;
        }
        user.setHidden(true);
        this.hiddenBeforeVanish.add(id);
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            if (this.hiddenBeforeVanish.remove(id) && !this.plugin.vanishedPlayers().isVanished(id)) {
                user.setHidden(false);
            }
        }, 1);
    }

    /** Other Essentials features can clear the flag, so it is set again regularly. */
    void rehideVanished() {
        for (Player player : this.plugin.getServer().getOnlinePlayers()) {
            if (this.plugin.vanishedPlayers().isVanished(player.getUniqueId())) {
                User user = user(player);
                if (user != null && !user.isHidden()) {
                    user.setHidden(true);
                }
            }
        }
    }

    private @Nullable User user(@NotNull Player player) {
        return this.essentials.getUser(player);
    }
}
