package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Removes hidden players' entries from tab-list updates. Removal packets are never touched. */
public final class PlayerInfoFilter implements PacketFilter {

    private final VisibilityRegistry registry;

    public PlayerInfoFilter(@NotNull VisibilityRegistry registry) {
        this.registry = registry;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.PLAYER_INFO_UPDATE;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        WrapperPlayServerPlayerInfoUpdate packet = new WrapperPlayServerPlayerInfoUpdate(event);
        List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> entries = packet.getEntries();
        List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> visible = entries.stream()
                .filter(entry -> !this.registry.isHidden(viewer, entry.getProfileId()))
                .toList();
        if (visible.size() == entries.size()) {
            return;
        }
        if (visible.isEmpty()) {
            event.setCancelled(true);
            return;
        }
        packet.setEntries(visible);
        event.markForReEncode(true);
    }
}
