package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;

/**
 * Vanish's one PacketEvents listener. When nobody is hidden it returns at once. A filter that throws lets
 * the packet through: the server keeps working, and the first error per filter is logged.
 */
public final class PacketGate implements PacketListener {

    private final VisibilityRegistry registry;
    private final BooleanSupplier anyVanishedOnline;
    private final List<PacketFilter> filters;
    private final SuggestionPacketFilter suggestions;
    private final Logger logger;
    private final Map<Class<?>, Boolean> errorLogged = new ConcurrentHashMap<>();

    public PacketGate(@NotNull VisibilityRegistry registry, @NotNull BooleanSupplier anyVanishedOnline,
                      @NotNull List<PacketFilter> filters,
                      @NotNull SuggestionPacketFilter suggestions, @NotNull Logger logger) {
        this.registry = registry;
        this.anyVanishedOnline = anyVanishedOnline;
        this.filters = List.copyOf(filters);
        this.suggestions = suggestions;
        this.logger = logger;
    }

    @Override
    public void onPacketSend(@NotNull PacketSendEvent event) {
        // Marking matters even when nobody is hidden: every online player may be staff. Withheld team
        // entries outlive the hiding, so team packets alone still need the team filter then.
        if (this.registry.nobodyHidden() && !this.anyVanishedOnline.getAsBoolean()
                && (this.registry.withheldTeamEntries().isEmpty() || event.getPacketType() != PacketType.Play.Server.TEAMS)) {
            return;
        }
        UUID viewer = event.getUser().getUUID();
        if (viewer == null) {
            return;
        }
        for (PacketFilter filter : this.filters) {
            if (event.isCancelled()) {
                return;
            }
            if (!filter.handles(event.getPacketType())) {
                continue;
            }
            try {
                filter.apply(event, viewer);
            } catch (RuntimeException ex) {
                if (this.errorLogged.putIfAbsent(filter.getClass(), Boolean.TRUE) == null) {
                    this.logger.log(Level.SEVERE, filter.getClass().getSimpleName()
                            + " failed; the packet was sent unfiltered. Further errors from it are not logged.", ex);
                }
            }
        }
    }

    @Override
    public void onPacketReceive(@NotNull PacketReceiveEvent event) {
        this.suggestions.recordRequest(event);
    }
}
