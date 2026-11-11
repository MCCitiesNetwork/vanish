package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.minecraftcitiesnetwork.vanish.core.packet.WithheldTeamEntries;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Removes hidden names from team packets, so team membership cannot reveal a vanished player. See {@link WithheldTeamEntries}. */
public final class TeamPacketFilter implements PacketFilter {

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
        WithheldTeamEntries withheld = this.registry.withheldTeamEntries();
        Set<String> hidden = this.registry.hiddenNamesFor(viewer);
        if (hidden.isEmpty() && withheld.isEmpty(viewer)) {
            return;
        }
        WrapperPlayServerTeams packet = new WrapperPlayServerTeams(event);
        String team = packet.getTeamName();
        WrapperPlayServerTeams.TeamMode mode = packet.getTeamMode();
        if (mode == WrapperPlayServerTeams.TeamMode.REMOVE) {
            withheld.teamRemoved(viewer, team);
            return;
        }
        if (mode == WrapperPlayServerTeams.TeamMode.UPDATE) {
            return;
        }
        Collection<String> players = packet.getPlayers();
        List<String> sent = mode == WrapperPlayServerTeams.TeamMode.REMOVE_ENTITIES
                ? withheld.removed(viewer, team, players, hidden)
                : withheld.added(viewer, team, players, hidden);
        if (sent.size() != players.size()) {
            packet.setPlayers(sent);
            event.markForReEncode(true);
        }
    }
}
