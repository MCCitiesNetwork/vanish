package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.minecraftcitiesnetwork.vanish.core.spy.SilentChestSessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * For viewers who can see a vanished player: shows them as a spectator in the tab list when
 * {@code mark-as-spectators} is on, and otherwise hides the spectator mode a silent chest puts them in.
 * Never changes the viewer's own entry.
 */
public final class SpectatorMarkFilter implements PacketFilter {

    private final VanishedPlayers vanished;
    private final VisibilityChecker checker;
    private final SilentChestSessions silentChests;
    private final AtomicReference<VanishSettings> settings;

    public SpectatorMarkFilter(@NotNull VanishedPlayers vanished, @NotNull VisibilityChecker checker,
                               @NotNull SilentChestSessions silentChests, @NotNull AtomicReference<VanishSettings> settings) {
        this.vanished = vanished;
        this.checker = checker;
        this.silentChests = silentChests;
        this.settings = settings;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.PLAYER_INFO_UPDATE;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        WrapperPlayServerPlayerInfoUpdate packet = new WrapperPlayServerPlayerInfoUpdate(event);
        if (!packet.getActions().contains(WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_GAME_MODE)) {
            return;
        }
        boolean mark = this.settings.get().invisibility().markAsSpectators();
        boolean changed = false;
        for (WrapperPlayServerPlayerInfoUpdate.PlayerInfo entry : packet.getEntries()) {
            UUID target = entry.getProfileId();
            if (target.equals(viewer) || !this.vanished.isVanished(target) || !this.checker.canSee(viewer, target)) {
                continue;
            }
            GameMode wanted = mark ? GameMode.SPECTATOR : beforeSilentChest(target);
            if (wanted != null && entry.getGameMode() != wanted) {
                entry.setGameMode(wanted);
                changed = true;
            }
        }
        if (changed) {
            event.markForReEncode(true);
        }
    }

    private @Nullable GameMode beforeSilentChest(@NotNull UUID target) {
        String mode = this.silentChests.gameModeOf(target);
        return mode == null ? null : GameMode.valueOf(mode);
    }
}
