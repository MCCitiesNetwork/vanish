package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.event.PlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PlayerVanishStateChangeEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageTags;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** {@link VanishSteps} on a real server. Every step does nothing for a player who is offline. */
public final class BukkitVanishSteps implements VanishSteps {

    /** Other plugins check this metadata to tell whether a player is vanished. */
    public static final String METADATA_KEY = "vanished";

    private final Plugin plugin;
    private final Server server;
    private final PlayerEffects effects;
    private final MessageContainer messages;
    private final MessageTags tags;

    public BukkitVanishSteps(@NotNull Plugin plugin, @NotNull Server server, @NotNull PlayerEffects effects,
                             @NotNull MessageContainer messages, @NotNull MessageTags tags) {
        this.plugin = plugin;
        this.server = server;
        this.effects = effects;
        this.messages = messages;
        this.tags = tags;
    }

    @Override
    public @NotNull Optional<Boolean> callHideEvent(@NotNull UUID target, boolean silent) {
        Player player = this.server.getPlayer(target);
        if (player == null) {
            return Optional.of(silent);
        }
        PlayerHideEvent event = new PlayerHideEvent(player, silent);
        return event.callEvent() ? Optional.of(event.isSilent()) : Optional.empty();
    }

    @Override
    public @NotNull Optional<Boolean> callShowEvent(@NotNull UUID target, boolean silent) {
        Player player = this.server.getPlayer(target);
        if (player == null) {
            return Optional.of(silent);
        }
        PlayerShowEvent event = new PlayerShowEvent(player, silent);
        return event.callEvent() ? Optional.of(event.isSilent()) : Optional.empty();
    }

    @Override
    public boolean callStateChangeEvent(@NotNull UUID target, @NotNull String name, boolean vanishing,
                                        @Nullable String cause) {
        return new PlayerVanishStateChangeEvent(target, name, vanishing, cause).callEvent();
    }

    @Override
    public @NotNull String nameOf(@NotNull UUID target) {
        Player player = this.server.getPlayer(target);
        return player == null ? target.toString() : player.getName();
    }

    @Override
    public @NotNull Collection<UUID> onlinePlayers() {
        return this.server.getOnlinePlayers().stream().map(Player::getUniqueId).toList();
    }

    // Paper deprecates the metadata API in favour of plugins keeping their own maps, which Vanish does for
    // its own state. The "vanished" flag stays because other plugins read it to detect vanished players.
    @Override
    @SuppressWarnings("deprecation")
    public void setVanishedMetadata(@NotNull UUID target, boolean vanished) {
        Player player = this.server.getPlayer(target);
        if (player == null) {
            return;
        }
        if (vanished) {
            player.setMetadata(METADATA_KEY, new FixedMetadataValue(this.plugin, true));
        } else {
            player.removeMetadata(METADATA_KEY, this.plugin);
        }
    }

    @Override
    public void hide(@NotNull UUID viewer, @NotNull UUID target) {
        Player viewing = this.server.getPlayer(viewer);
        Player hidden = this.server.getPlayer(target);
        if (viewing != null && hidden != null) {
            viewing.hidePlayer(this.plugin, hidden);
        }
    }

    @Override
    public void show(@NotNull UUID viewer, @NotNull UUID target) {
        Player viewing = this.server.getPlayer(viewer);
        Player shown = this.server.getPlayer(target);
        if (viewing != null && shown != null) {
            viewing.showPlayer(this.plugin, shown);
        }
    }

    @Override
    public void applyVanishEffects(@NotNull UUID target) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            this.effects.applyVanishEffects(player);
        }
    }

    @Override
    public void applyReappearEffects(@NotNull UUID target) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            this.effects.applyReappearEffects(player);
        }
    }

    @Override
    @SuppressWarnings("deprecation") // the "vanished" metadata; see setVanishedMetadata
    public void removeTransientEffects(@NotNull UUID target) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            this.effects.removeTransientEffects(player);
            player.removeMetadata(METADATA_KEY, this.plugin);
        }
    }

    @Override
    public void notifyVanished(@NotNull UUID target, @Nullable String actorName, boolean silent) {
        Player player = this.server.getPlayer(target);
        if (player == null) {
            return;
        }
        TagResolver subject = this.tags.forSubject(player);
        player.sendMessage(actorName == null
                ? this.messages.messageFor(MessageKeys.VANISH_VANISHED, subject)
                : this.messages.messageFor(MessageKeys.VANISH_ON_BY_OTHER, subject, MessageContainer.value("actor", actorName)));
        if (silent) {
            player.sendMessage(this.messages.messageFor(MessageKeys.VANISH_APPLIED_SILENT, subject));
        }
    }

    @Override
    public void notifyReappeared(@NotNull UUID target, @Nullable String actorName) {
        Player player = this.server.getPlayer(target);
        if (player == null) {
            return;
        }
        TagResolver subject = this.tags.forSubject(player);
        player.sendMessage(actorName == null
                ? this.messages.messageFor(MessageKeys.VANISH_VISIBLE, subject)
                : this.messages.messageFor(MessageKeys.VANISH_OFF_BY_OTHER, subject, MessageContainer.value("actor", actorName)));
    }

    @Override
    public void notifyStorageError(@NotNull UUID target) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            player.sendMessage(this.messages.messageFor(MessageKeys.COMMON_STORAGE_ERROR));
        }
    }

    @Override
    public void callPostHide(@NotNull UUID target, boolean silent) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            new PostPlayerHideEvent(player, silent).callEvent();
        }
    }

    @Override
    public void callPostShow(@NotNull UUID target, boolean silent) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            new PostPlayerShowEvent(player, silent).callEvent();
        }
    }
}
