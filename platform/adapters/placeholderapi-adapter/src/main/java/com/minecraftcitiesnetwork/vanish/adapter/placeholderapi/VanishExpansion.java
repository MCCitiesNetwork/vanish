package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * {@code %vanish_*%}. PlaceholderAPI may ask from any thread, asynchronous chat included, so this reads
 * only the thread-safe vanish state and the online-player list, never other Bukkit state.
 */
final class VanishExpansion extends PlaceholderExpansion {

    private final VanishPlugin plugin;

    VanishExpansion(@NotNull VanishPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "vanish";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Technofied";
    }

    @Override
    public @NotNull String getVersion() {
        return this.plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(@Nullable OfflinePlayer player, @NotNull String params) {
        // Null tells PlaceholderAPI the placeholder is not ours.
        return VanishPlaceholders.resolve(params, facts(player)).orElse(null);
    }

    private @NotNull PlaceholderFacts facts(@Nullable OfflinePlayer player) {
        return new LiveFacts(player == null ? null : player.getUniqueId());
    }

    /** Answers from the live vanish state, each only when asked. */
    private final class LiveFacts implements PlaceholderFacts {

        private final @Nullable UUID id;

        LiveFacts(@Nullable UUID id) {
            this.id = id;
        }

        @Override
        public boolean vanished() {
            return this.id != null && VanishExpansion.this.plugin.vanishedPlayers().isVanished(this.id);
        }

        @Override
        public @NotNull OptionalInt useLevel() {
            return this.id == null ? OptionalInt.empty() : VanishExpansion.this.plugin.sessions().useLevel(this.id);
        }

        @Override
        public @NotNull OptionalInt seeLevel() {
            return this.id == null ? OptionalInt.empty() : VanishExpansion.this.plugin.sessions().seeLevel(this.id);
        }

        @Override
        public @NotNull List<String> visibleVanishedNames() {
            boolean hideInvisible = VanishExpansion.this.plugin.settings().get().layers().hideInvisibleInCommands();
            List<String> names = new ArrayList<>();
            for (Player other : VanishExpansion.this.plugin.getServer().getOnlinePlayers()) {
                if (VanishExpansion.this.plugin.vanishedPlayers().isVanished(other.getUniqueId())
                        && (!hideInvisible || seen(other))) {
                    names.add(other.getName());
                }
            }
            names.sort(String.CASE_INSENSITIVE_ORDER);
            return names;
        }

        @Override
        public int visibleOnlineCount() {
            int count = 0;
            for (Player other : VanishExpansion.this.plugin.getServer().getOnlinePlayers()) {
                if (seen(other)) {
                    count++;
                }
            }
            return count;
        }

        @Override
        public @NotNull String yes() {
            return legacy(MessageKeys.INTEGRATION_PLACEHOLDER_YES);
        }

        @Override
        public @NotNull String no() {
            return legacy(MessageKeys.INTEGRATION_PLACEHOLDER_NO);
        }

        @Override
        public @NotNull String prefix() {
            return legacy(MessageKeys.INTEGRATION_PLACEHOLDER_PREFIX);
        }

        @Override
        public @NotNull String suffix() {
            return legacy(MessageKeys.INTEGRATION_PLACEHOLDER_SUFFIX);
        }

        /** Without a requesting player (or for an offline one), only visible players count. */
        private boolean seen(@NotNull Player other) {
            // A session exists exactly while the player is online, and is safe to read off the main thread.
            return session().isPresent()
                    ? VanishExpansion.this.plugin.checker().canSee(this.id, other.getUniqueId())
                    : !VanishExpansion.this.plugin.vanishedPlayers().isVanished(other.getUniqueId());
        }

        private @NotNull Optional<Session> session() {
            return this.id == null ? Optional.empty() : VanishExpansion.this.plugin.sessions().get(this.id);
        }
    }

    /** PlaceholderAPI's callers expect legacy colour codes. */
    private @NotNull String legacy(@NotNull String key) {
        return LegacyComponentSerializer.legacySection().serialize(this.plugin.messages().messageFor(key));
    }
}
