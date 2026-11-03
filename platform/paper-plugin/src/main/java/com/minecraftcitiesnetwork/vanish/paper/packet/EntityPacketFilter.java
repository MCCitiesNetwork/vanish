package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerAttachEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockBreakAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCollectItem;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDamageEvent;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityPositionSync;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMoveAndRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityStatus;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityVelocity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerHurtAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerRemoveEntityEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateAttributes;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Drops packets about a hidden player's entity. Destroy packets are never touched (spec section 5). */
public final class EntityPacketFilter implements PacketFilter {

    private static final Set<PacketTypeCommon> TYPES = Set.of(
            PacketType.Play.Server.SPAWN_ENTITY, PacketType.Play.Server.ENTITY_EQUIPMENT,
            PacketType.Play.Server.ENTITY_ANIMATION, PacketType.Play.Server.ATTACH_ENTITY,
            PacketType.Play.Server.SET_PASSENGERS, PacketType.Play.Server.COLLECT_ITEM,
            PacketType.Play.Server.BLOCK_BREAK_ANIMATION, PacketType.Play.Server.ENTITY_RELATIVE_MOVE,
            PacketType.Play.Server.ENTITY_RELATIVE_MOVE_AND_ROTATION, PacketType.Play.Server.ENTITY_ROTATION,
            PacketType.Play.Server.ENTITY_TELEPORT, PacketType.Play.Server.ENTITY_POSITION_SYNC,
            PacketType.Play.Server.ENTITY_STATUS, PacketType.Play.Server.ENTITY_EFFECT,
            PacketType.Play.Server.REMOVE_ENTITY_EFFECT, PacketType.Play.Server.ENTITY_VELOCITY,
            PacketType.Play.Server.ENTITY_HEAD_LOOK, PacketType.Play.Server.ENTITY_METADATA,
            PacketType.Play.Server.UPDATE_ATTRIBUTES, PacketType.Play.Server.HURT_ANIMATION,
            PacketType.Play.Server.DAMAGE_EVENT);

    private final VisibilityRegistry registry;

    public EntityPacketFilter(@NotNull VisibilityRegistry registry) {
        this.registry = registry;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return TYPES.contains(type);
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Server.SET_PASSENGERS) {
            applyToPassengers(event, viewer);
            return;
        }
        for (int entityId : entityIds(event, type)) {
            if (hidden(viewer, entityId)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private void applyToPassengers(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        WrapperPlayServerSetPassengers packet = new WrapperPlayServerSetPassengers(event);
        if (hidden(viewer, packet.getEntityId())) {
            event.setCancelled(true);
            return;
        }
        int[] passengers = packet.getPassengers();
        int[] visible = Arrays.stream(passengers).filter(id -> !hidden(viewer, id)).toArray();
        if (visible.length != passengers.length) {
            packet.setPassengers(visible);
            event.markForReEncode(true);
        }
    }

    private boolean hidden(@NotNull UUID viewer, int entityId) {
        UUID player = this.registry.playerForEntity(entityId);
        return player != null && this.registry.isHidden(viewer, player);
    }

    private static int @NotNull [] entityIds(@NotNull PacketSendEvent event, @NotNull PacketTypeCommon type) {
        if (type == PacketType.Play.Server.ATTACH_ENTITY) {
            WrapperPlayServerAttachEntity packet = new WrapperPlayServerAttachEntity(event);
            return new int[] {packet.getAttachedId(), packet.getHoldingId()};
        }
        if (type == PacketType.Play.Server.COLLECT_ITEM) {
            return new int[] {new WrapperPlayServerCollectItem(event).getCollectorEntityId()};
        }
        return new int[] {singleEntityId(event, type)};
    }

    private static int singleEntityId(@NotNull PacketSendEvent event, @NotNull PacketTypeCommon type) {
        if (type == PacketType.Play.Server.SPAWN_ENTITY) {
            return new WrapperPlayServerSpawnEntity(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_EQUIPMENT) {
            return new WrapperPlayServerEntityEquipment(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_ANIMATION) {
            return new WrapperPlayServerEntityAnimation(event).getEntityId();
        } else if (type == PacketType.Play.Server.BLOCK_BREAK_ANIMATION) {
            return new WrapperPlayServerBlockBreakAnimation(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_RELATIVE_MOVE) {
            return new WrapperPlayServerEntityRelativeMove(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_RELATIVE_MOVE_AND_ROTATION) {
            return new WrapperPlayServerEntityRelativeMoveAndRotation(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_ROTATION) {
            return new WrapperPlayServerEntityRotation(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_TELEPORT) {
            return new WrapperPlayServerEntityTeleport(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_POSITION_SYNC) {
            return new WrapperPlayServerEntityPositionSync(event).getId();
        } else if (type == PacketType.Play.Server.ENTITY_STATUS) {
            return new WrapperPlayServerEntityStatus(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_EFFECT) {
            return new WrapperPlayServerEntityEffect(event).getEntityId();
        } else if (type == PacketType.Play.Server.REMOVE_ENTITY_EFFECT) {
            return new WrapperPlayServerRemoveEntityEffect(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_VELOCITY) {
            return new WrapperPlayServerEntityVelocity(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_HEAD_LOOK) {
            return new WrapperPlayServerEntityHeadLook(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_METADATA) {
            return new WrapperPlayServerEntityMetadata(event).getEntityId();
        } else if (type == PacketType.Play.Server.UPDATE_ATTRIBUTES) {
            return new WrapperPlayServerUpdateAttributes(event).getEntityId();
        } else if (type == PacketType.Play.Server.HURT_ANIMATION) {
            return new WrapperPlayServerHurtAnimation(event).getEntityId();
        }
        return new WrapperPlayServerDamageEvent(event).getEntityId();
    }
}
