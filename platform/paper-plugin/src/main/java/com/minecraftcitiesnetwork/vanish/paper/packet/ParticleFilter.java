package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleType;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerParticle;
import com.minecraftcitiesnetwork.vanish.core.packet.PacketRules;
import com.minecraftcitiesnetwork.vanish.core.packet.PlayerPositions;
import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.Optional;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Drops block and falling-dust particles next to a hidden player: the dust of their footsteps or digging. */
public final class ParticleFilter implements PacketFilter {

    private static final double RADIUS_SQUARED = 3;

    private final VisibilityRegistry registry;
    private final PlayerPositions positions;

    public ParticleFilter(@NotNull VisibilityRegistry registry, @NotNull PlayerPositions positions) {
        this.registry = registry;
        this.positions = positions;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.PARTICLE;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        WrapperPlayServerParticle packet = new WrapperPlayServerParticle(event);
        ParticleType<?> type = packet.getParticle().getType();
        Optional<Position> viewerPosition = this.positions.of(viewer);
        if ((type != ParticleTypes.BLOCK && type != ParticleTypes.FALLING_DUST) || viewerPosition.isEmpty()) {
            return;
        }
        Vector3d at = packet.getPosition();
        Position particle = new Position(viewerPosition.get().world(), at.getX(), at.getY(), at.getZ());
        if (PacketRules.nearAny(particle, HiddenPositions.of(this.registry, this.positions, viewer), RADIUS_SQUARED)) {
            event.setCancelled(true);
        }
    }
}
