package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** One leak channel. Runs on a network thread, so it reads only thread-safe Vanish state, never Bukkit. */
public interface PacketFilter {

    boolean handles(@NotNull PacketTypeCommon type);

    void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer);
}
