package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientTabComplete;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTabComplete;
import com.minecraftcitiesnetwork.vanish.core.suggestion.SuggestionNameFilter;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

/**
 * The backstop for suggestion packets sent around Paper's event. It remembers each request's text by
 * transaction ID, so the whitelist applies as it does in the event filter.
 */
public final class SuggestionPacketFilter implements PacketFilter {

    private final VisibilityRegistry registry;
    private final AtomicReference<VanishSettings> settings;
    private final Map<UUID, Map<Integer, String>> requests = new ConcurrentHashMap<>();

    public SuggestionPacketFilter(@NotNull VisibilityRegistry registry, @NotNull AtomicReference<VanishSettings> settings) {
        this.registry = registry;
        this.settings = settings;
    }

    void recordRequest(@NotNull PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.TAB_COMPLETE) {
            return;
        }
        UUID player = event.getUser().getUUID();
        if (player == null) {
            return;
        }
        WrapperPlayClientTabComplete request = new WrapperPlayClientTabComplete(event);
        request.getTransactionId().ifPresent(id ->
                this.requests.computeIfAbsent(player, key -> new ConcurrentHashMap<>()).put(id, request.getText()));
    }

    void forget(@NotNull UUID player) {
        this.requests.remove(player);
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.TAB_COMPLETE;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        Set<String> hidden = this.registry.hiddenNamesFor(viewer);
        if (hidden.isEmpty()) {
            return;
        }
        WrapperPlayServerTabComplete packet = new WrapperPlayServerTabComplete(event);
        Map<Integer, String> pending = this.requests.get(viewer);
        String buffer = packet.getTransactionId().map(id -> pending == null ? null : pending.remove(id)).orElse(null);
        if (buffer != null && this.settings.get().compatibility().whitelist().matches(buffer)) {
            return;
        }
        List<WrapperPlayServerTabComplete.CommandMatch> matches = packet.getCommandMatches();
        List<WrapperPlayServerTabComplete.CommandMatch> kept = matches.stream()
                .filter(match -> !SuggestionNameFilter.mentionsHiddenName(match.getText(), hidden)
                        && !SuggestionNameFilter.mentionsHiddenName(plain(match.getTooltip()), hidden))
                .toList();
        if (kept.size() != matches.size()) {
            packet.setCommandMatches(kept);
            event.markForReEncode(true);
        }
    }

    private static @NotNull String plain(@NotNull Optional<Component> tooltip) {
        return tooltip.map(component -> PlainTextComponentSerializer.plainText().serialize(component)).orElse("");
    }
}
