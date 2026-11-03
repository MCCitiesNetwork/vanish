package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.minecraftcitiesnetwork.vanish.core.packet.PacketRules;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Removes hidden names from team packets, so team membership cannot reveal a vanished player. */
public final class TeamPacketFilter implements PacketFilter {

    private static final Set<WrapperPlayServerTeams.TeamMode> MODES = Set.of(WrapperPlayServerTeams.TeamMode.CREATE,
            WrapperPlayServerTeams.TeamMode.ADD_ENTITIES, WrapperPlayServerTeams.TeamMode.REMOVE_ENTITIES);

    private final VisibilityRegistry registry;

    public TeamPacketFilter(@NotNull VisibilityRegistry registry) {
        this.registry = registry;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.TEAMS;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        Set<String> hidden = this.registry.hiddenNamesFor(viewer);
        if (hidden.isEmpty()) {
            return;
        }
        WrapperPlayServerTeams packet = new WrapperPlayServerTeams(event);
        if (!MODES.contains(packet.getTeamMode())) {
            return;
        }
        Collection<String> players = packet.getPlayers();
        List<String> visible = PacketRules.withoutHiddenNames(players, hidden);
        if (visible.size() != players.size()) {
            packet.setPlayers(visible);
            event.markForReEncode(true);
        }
    }
}
