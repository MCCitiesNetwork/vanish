package com.minecraftcitiesnetwork.vanish.paper.listener;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.event.PlayerAutoVanishOnJoinEvent;
import com.minecraftcitiesnetwork.vanish.core.join.JoinDecision;
import com.minecraftcitiesnetwork.vanish.core.join.JoinFacts;
import com.minecraftcitiesnetwork.vanish.core.join.JoinOutcome;
import com.minecraftcitiesnetwork.vanish.core.join.PendingJoins;
import com.minecraftcitiesnetwork.vanish.core.join.PendingState;
import com.minecraftcitiesnetwork.vanish.core.permission.AccessResolver;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageTags;
import com.minecraftcitiesnetwork.vanish.paper.settings.GameModeSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.MessageSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateStore;
import com.minecraftcitiesnetwork.vanish.paper.vanish.PlayerEffects;
import com.minecraftcitiesnetwork.vanish.paper.vanish.VanishService;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Applies a joining player's vanish state before Paper announces them: spec section 5, "Join". */
public final class JoinListener implements Listener {

    private static final long TEAM_DELAY_TICKS = 5;
    private static final long GAMEMODE_DELAY_TICKS = 1;

    private final Plugin plugin;
    private final AtomicReference<VanishSettings> settings;
    private final PendingJoins pending;
    private final Sessions sessions;
    private final VanishedPlayers vanished;
    private final VisibilityRegistry registry;
    private final VisibilityChecker checker;
    private final VanishService service;
    private final VanishStateStore store;
    private final PlayerEffects effects;
    private final MessageContainer messages;
    private final MessageTags tags;
    private final Logger logger;

    public JoinListener(@NotNull Plugin plugin, @NotNull AtomicReference<VanishSettings> settings,
                        @NotNull PendingJoins pending, @NotNull Sessions sessions, @NotNull VanishedPlayers vanished,
                        @NotNull VisibilityRegistry registry, @NotNull VisibilityChecker checker,
                        @NotNull VanishService service, @NotNull VanishStateStore store, @NotNull PlayerEffects effects,
                        @NotNull MessageContainer messages, @NotNull MessageTags tags, @NotNull Logger logger) {
        this.plugin = plugin;
        this.settings = settings;
        this.pending = pending;
        this.sessions = sessions;
        this.vanished = vanished;
        this.registry = registry;
        this.checker = checker;
        this.service = service;
        this.store = store;
        this.effects = effects;
        this.messages = messages;
        this.tags = tags;
        this.logger = logger;
    }

    /** LOWEST, so the player is hidden before any other plugin's join handler and before Paper announces them. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void applyState(@NotNull PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        VanishSettings current = this.settings.get();
        PlayerAccess access = resolveAccess(player, current);
        // JoinFacts takes null for no state read during configuration.
        PendingState pendingState = this.pending.take(id).orElse(null);
        JoinOutcome outcome = JoinDecision.decide(new JoinFacts(pendingState, access.mayVanish(),
                player.hasPermission(Permissions.JOIN_VANISHED), current.state().checkPermissionOnLogin(),
                current.state().autoVanishOnJoin()));
        boolean itemPickups = pendingState instanceof PendingState.Loaded loaded
                ? loaded.itemPickups()
                : current.invisibility().defaultItemPickups();

        this.sessions.put(id, new Session(access, itemPickups));
        this.vanished.markOnline(id);
        this.vanished.setVanished(id, outcome.vanished());
        this.registry.trackEntity(player.getEntityId(), id);
        if (outcome.save()) {
            this.store.saveVanished(id, outcome.vanished(), current.invisibility().defaultItemPickups())
                    .exceptionally(failure -> {
                        this.logger.log(Level.SEVERE, "Could not save " + player.getName() + "'s vanish state at join.", failure);
                        return null;
                    });
        }
        if (outcome.autoVanished()) {
            new PlayerAutoVanishOnJoinEvent(player).callEvent();
        }
        if (outcome.storageError()) {
            player.sendMessage(this.messages.messageFor(MessageKeys.COMMON_STORAGE_ERROR));
        }
        this.service.applyJoin(id);
        if (outcome.vanished()) {
            this.effects.applyJoinEffects(player);
            scheduleDelayedEffects(id, outcome.autoVanished());
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void announce(@NotNull PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!this.vanished.isVanished(player.getUniqueId())) {
            return;
        }
        MessageSettings settingsNow = this.settings.get().messages();
        if (settingsNow.hideRealJoinQuit()) {
            event.joinMessage(null);
            if (settingsNow.announceRealJoinQuitToStaff()) {
                StaffNotices.send(player, MessageKeys.BROADCAST_SILENT_JOIN_STAFF, this.checker, this.messages, this.tags);
            }
        }
        if (settingsNow.remindVanishedOnJoin()) {
            player.sendMessage(this.messages.messageFor(MessageKeys.VANISH_REMINDER, this.tags.forSubject(player)));
        }
    }

    /** For a player already online when Vanish enables: the state in memory stands, nothing is announced. */
    public void adopt(@NotNull Player player) {
        UUID id = player.getUniqueId();
        VanishSettings current = this.settings.get();
        this.sessions.put(id, new Session(resolveAccess(player, current), current.invisibility().defaultItemPickups()));
        this.vanished.markOnline(id);
        this.registry.trackEntity(player.getEntityId(), id);
        this.service.applyJoin(id);
        if (this.vanished.isVanished(id)) {
            this.effects.applyJoinEffects(player);
            if (current.invisibility().disablePush()) {
                this.effects.addNoPushTeam(player);
            }
        }
    }

    private static @NotNull PlayerAccess resolveAccess(@NotNull Player player, @NotNull VanishSettings settings) {
        return AccessResolver.resolve(player::hasPermission, settings.layers().enabled(), settings.layers().maxLevel());
    }

    private void scheduleDelayedEffects(@NotNull UUID id, boolean autoVanished) {
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            Player player = this.plugin.getServer().getPlayer(id);
            if (player != null && this.vanished.isVanished(id) && this.settings.get().invisibility().disablePush()) {
                this.effects.addNoPushTeam(player);
            }
        }, TEAM_DELAY_TICKS);
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            Player player = this.plugin.getServer().getPlayer(id);
            if (player == null || !this.vanished.isVanished(id)) {
                return;
            }
            GameModeSettings gamemode = this.settings.get().gameplay().gamemode();
            boolean apply = autoVanished ? gamemode.alwaysApplyOnJoinVanished() : gamemode.reapplyOnJoin();
            if (apply) {
                this.effects.applyGameMode(player, gamemode.onVanish());
            }
        }, GAMEMODE_DELAY_TICKS);
    }
}
