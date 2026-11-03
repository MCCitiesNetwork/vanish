package com.minecraftcitiesnetwork.vanish.paper.spy;

import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;

/**
 * Night vision while vanished: ambient, infinite, no particles. A night vision effect the player already
 * had is kept in memory and given back on reappear or their next visible join. Also a task that re-adds
 * the effect if something removed it.
 */
public final class NightVisionFeature implements Listener, Runnable {

    public static final long REFRESH_TICKS = 2400;

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final Server server;
    private final Map<UUID, PotionEffect> earlier = new ConcurrentHashMap<>();

    public NightVisionFeature(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                              @NotNull Server server) {
        this.settings = settings;
        this.vanished = vanished;
        this.server = server;
    }

    private static boolean isOurs(@NotNull PotionEffect effect) {
        return effect.isInfinite() && effect.isAmbient() && !effect.hasParticles();
    }

    private void apply(@NotNull Player player) {
        if (!this.settings.get().invisibility().nightVision()) {
            return;
        }
        PotionEffect current = player.getPotionEffect(PotionEffectType.NIGHT_VISION);
        if (current != null && isOurs(current)) {
            return;
        }
        if (current != null) {
            this.earlier.put(player.getUniqueId(), current);
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, PotionEffect.INFINITE_DURATION, 0, true, false, true));
    }

    /** Removes Vanish's effect and, unless the player is leaving, gives back the one they had. */
    private void remove(@NotNull Player player, boolean giveBack) {
        PotionEffect current = player.getPotionEffect(PotionEffectType.NIGHT_VISION);
        if (current != null && isOurs(current)) {
            player.removePotionEffect(PotionEffectType.NIGHT_VISION);
        }
        if (giveBack) {
            PotionEffect previous = this.earlier.remove(player.getUniqueId());
            if (previous != null) {
                player.addPotionEffect(previous);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVanish(@NotNull PostPlayerHideEvent event) {
        apply(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        remove(event.getPlayer(), true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        if (this.vanished.isVanished(event.getPlayer().getUniqueId())) {
            apply(event.getPlayer());
        } else {
            remove(event.getPlayer(), true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(@NotNull PlayerChangedWorldEvent event) {
        if (this.vanished.isVanished(event.getPlayer().getUniqueId())) {
            apply(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        remove(event.getPlayer(), false);
    }

    @Override
    public void run() {
        for (UUID id : this.vanished.onlineVanished()) {
            Player player = this.server.getPlayer(id);
            if (player != null) {
                apply(player);
            }
        }
    }
}
