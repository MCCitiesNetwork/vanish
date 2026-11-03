package com.minecraftcitiesnetwork.vanish.paper.listener;

import com.minecraftcitiesnetwork.vanish.core.permission.AccessResolver;
import com.minecraftcitiesnetwork.vanish.core.state.StateRules;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.vanish.PlayerEffects;
import com.minecraftcitiesnetwork.vanish.paper.vanish.VanishService;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Spec section 5, "World change", one tick after the change. */
public final class WorldChangeListener implements Listener {

    private final Plugin plugin;
    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final VanishService service;
    private final PlayerEffects effects;

    public WorldChangeListener(@NotNull Plugin plugin, @NotNull AtomicReference<VanishSettings> settings,
                               @NotNull VanishedPlayers vanished, @NotNull VanishService service,
                               @NotNull PlayerEffects effects) {
        this.plugin = plugin;
        this.settings = settings;
        this.vanished = vanished;
        this.service = service;
        this.effects = effects;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(@NotNull PlayerChangedWorldEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> afterWorldChange(id), 1L);
    }

    private void afterWorldChange(@NotNull UUID id) {
        Player player = this.plugin.getServer().getPlayer(id);
        if (player == null || !this.vanished.isVanished(id)) {
            return;
        }
        VanishSettings current = this.settings.get();
        boolean mayVanish = AccessResolver.resolve(player::hasPermission, current.layers().enabled(),
                current.layers().maxLevel()).mayVanish();
        if (StateRules.reappearOnWorldChange(true, current.state().reappearOnWorldChange(),
                current.state().checkPermissionOnWorldChange(), mayVanish)) {
            this.service.reappear(id, null, true);
            return;
        }
        if (current.gameplay().gamemode().reapplyOnWorldChange()) {
            this.effects.applyGameMode(player, current.gameplay().gamemode().onVanish());
        }
        this.effects.allowFlightOnVanish(player);
    }
}
