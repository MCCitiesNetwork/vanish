package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.sound.SoundCategory;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntitySoundEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSoundEffect;
import com.minecraftcitiesnetwork.vanish.core.packet.PacketRules;
import com.minecraftcitiesnetwork.vanish.core.packet.PlayerPositions;
import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Drops player sounds next to a hidden player, and sounds keyed to a hidden player's entity. */
public final class SoundFilter implements PacketFilter {

    private static final double RADIUS_SQUARED = 2;

    private final VisibilityRegistry registry;
    private final PlayerPositions positions;

    public SoundFilter(@NotNull VisibilityRegistry registry, @NotNull PlayerPositions positions) {
        this.registry = registry;
        this.positions = positions;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.SOUND_EFFECT || type == PacketType.Play.Server.ENTITY_SOUND_EFFECT;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_SOUND_EFFECT) {
            UUID source = this.registry.playerForEntity(new WrapperPlayServerEntitySoundEffect(event).getEntityId());
            if (source != null && this.registry.isHidden(viewer, source)) {
                event.setCancelled(true);
            }
            return;
        }
        WrapperPlayServerSoundEffect packet = new WrapperPlayServerSoundEffect(event);
        Position viewerPosition = this.positions.of(viewer);
        if (packet.getSoundCategory() != SoundCategory.PLAYER || viewerPosition == null) {
            return;
        }
        Vector3d at = packet.getPosition();
        Position sound = new Position(viewerPosition.world(), at.getX(), at.getY(), at.getZ());
        if (PacketRules.nearAny(sound, HiddenPositions.of(this.registry, this.positions, viewer), RADIUS_SQUARED)) {
            event.setCancelled(true);
        }
    }
}
