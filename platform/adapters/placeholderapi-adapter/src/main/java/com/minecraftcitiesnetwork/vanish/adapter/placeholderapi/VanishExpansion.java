package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.util.ArrayList;
import java.util.List;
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
        return VanishPlaceholders.resolve(params, facts(player));
    }

    private @NotNull PlaceholderFacts facts(@Nullable OfflinePlayer player) {
        UUID id = player == null ? null : player.getUniqueId();
        Player online = player == null ? null : player.getPlayer();
        boolean hideInvisible = this.plugin.settings().get().layers().hideInvisibleInCommands();
        List<String> names = new ArrayList<>();
        int visibleOnline = 0;
        for (Player other : this.plugin.getServer().getOnlinePlayers()) {
            boolean vanished = this.plugin.vanishedPlayers().isVanished(other.getUniqueId());
            boolean seen = online == null ? !vanished : this.plugin.checker().canSee(online.getUniqueId(), other.getUniqueId());
            if (seen) {
                visibleOnline++;
            }
            if (vanished && (!hideInvisible || seen)) {
                names.add(other.getName());
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        Session session = id == null ? null : this.plugin.sessions().get(id);
        return new PlaceholderFacts(id != null && this.plugin.vanishedPlayers().isVanished(id),
                session == null ? null : session.access().useLevel(),
                session == null ? null : session.access().viewer().seeLevel(),
                names, visibleOnline, legacy(MessageKeys.INTEGRATION_PLACEHOLDER_YES), legacy(MessageKeys.INTEGRATION_PLACEHOLDER_NO),
                legacy(MessageKeys.INTEGRATION_PLACEHOLDER_PREFIX), legacy(MessageKeys.INTEGRATION_PLACEHOLDER_SUFFIX));
    }

    /** PlaceholderAPI's callers expect legacy colour codes. */
    private @NotNull String legacy(@NotNull String key) {
        return LegacyComponentSerializer.legacySection().serialize(this.plugin.messages().messageFor(key));
    }
}
