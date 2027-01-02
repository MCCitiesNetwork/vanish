package com.minecraftcitiesnetwork.vanish.paper.listener;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.permission.AccessResolver;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.StateRules;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageTags;
import com.minecraftcitiesnetwork.vanish.paper.settings.MessageSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.vanish.BukkitVanishSteps;
import com.minecraftcitiesnetwork.vanish.paper.vanish.PlayerEffects;
import com.minecraftcitiesnetwork.vanish.paper.vanish.VanishService;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Spec section 5, "Quit". */
public final class QuitListener implements Listener {

    private static final long REGISTRY_DELAY_TICKS = 1;
    private static final long SESSION_DELAY_TICKS = 5;
    private static final long ENTITY_DELAY_TICKS = 20;

    private final Plugin plugin;
    private final AtomicReference<VanishSettings> settings;
    private final Sessions sessions;
    private final VanishedPlayers vanished;
    private final VisibilityRegistry registry;
    private final VisibilityChecker checker;
    private final VanishService service;
    private final PlayerEffects effects;
    private final MessageContainer messages;
    private final MessageTags tags;

    public QuitListener(@NotNull Plugin plugin, @NotNull AtomicReference<VanishSettings> settings,
                        @NotNull Sessions sessions, @NotNull VanishedPlayers vanished,
                        @NotNull VisibilityRegistry registry, @NotNull VisibilityChecker checker,
                        @NotNull VanishService service, @NotNull PlayerEffects effects,
                        @NotNull MessageContainer messages, @NotNull MessageTags tags) {
        this.plugin = plugin;
        this.settings = settings;
        this.sessions = sessions;
        this.vanished = vanished;
        this.registry = registry;
        this.checker = checker;
        this.service = service;
        this.effects = effects;
        this.messages = messages;
        this.tags = tags;
    }

    @EventHandler
    public void onQuit(@NotNull PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        VanishSettings current = this.settings.get();
        boolean wasVanished = this.vanished.isVanished(id);
        this.vanished.markQuitting(id);
        boolean mayVanish = AccessResolver.resolve(player::hasPermission, current.layers().enabled(),
                current.layers().maxLevel()).mayVanish();
        boolean reappear = StateRules.reappearOnQuit(wasVanished, current.state().reappearOnQuit(),
                player.hasPermission(Permissions.REAPPEAR_ON_QUIT_BYPASS), current.state().checkPermissionOnQuit(), mayVanish);
        MessageSettings messageSettings = current.messages();
        boolean hidden = StateRules.hideQuitMessage(wasVanished, messageSettings.hideRealJoinQuit(), reappear,
                messageSettings.reappearOnQuitHideMessage());
        if (hidden) {
            event.quitMessage(null);
            if (messageSettings.announceRealJoinQuitToStaff()) {
                // Sent while the player still counts as vanished, so only those who could see them are told.
                StaffNotices.send(player, MessageKeys.BROADCAST_SILENT_QUIT_STAFF, this.checker, this.messages, this.tags);
            }
        }
        if (reappear && hidden) {
            this.service.reappearOnQuit(id);
            // The player is offline by then, so this needs the player object and not the ID.
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> removeVanishedMetadata(player));
        } else if (reappear) {
            this.service.reappear(id, null, true);
        } else if (wasVanished) {
            this.effects.removeNoPushTeam(player);
        }
        this.vanished.markOffline(id);
        int entityId = player.getEntityId();
        // Each clean-up is skipped if the player has rejoined in the meantime.
        later(REGISTRY_DELAY_TICKS, id, () -> this.registry.forgetPlayer(id));
        later(SESSION_DELAY_TICKS, id, () -> {
            this.sessions.remove(id);
            this.vanished.forgetQuit(id);
        });
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            // Only if the ID still maps to this player: entity IDs are not reused while the player is gone.
            this.registry.untrackEntity(entityId, id);
        }, ENTITY_DELAY_TICKS);
    }

    @SuppressWarnings("deprecation") // the "vanished" metadata; see BukkitVanishSteps.setVanishedMetadata
    private void removeVanishedMetadata(@NotNull Player player) {
        if (!this.vanished.isVanished(player.getUniqueId())) {
            player.removeMetadata(BukkitVanishSteps.METADATA_KEY, this.plugin);
        }
    }

    private void later(long ticks, @NotNull UUID id, @NotNull Runnable task) {
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            if (this.plugin.getServer().getPlayer(id) == null) {
                task.run();
            }
        }, ticks);
    }
}
