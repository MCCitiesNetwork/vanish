package com.minecraftcitiesnetwork.vanish.companion;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.particle.Particle;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleBlockStateData;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleTypes;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.sound.SoundCategory;
import com.github.retrooper.packetevents.protocol.sound.Sounds;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerParticle;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSoundEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTabComplete;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.EnumSet;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Sends one crafted packet the way a careless plugin would, for Vanish's live tests. */
@SuppressWarnings("UnstableApiUsage")
final class LeakCommand implements BasicCommand {

    private final Plugin plugin;

    LeakCommand(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(@NotNull CommandSourceStack source, @NotNull String @NotNull [] args) {
        Player viewer = args.length > 1 ? this.plugin.getServer().getPlayerExact(args[1]) : null;
        Player target = args.length > 2 ? this.plugin.getServer().getPlayerExact(args[2]) : null;
        if (viewer == null || (target == null && !args[0].equals("sleep"))) {
            source.getSender().sendMessage("usage: /vtest <kind> <viewer> <target> [sleeping needed]");
            return;
        }
        PacketWrapper<?> packet = switch (args[0]) {
            case "move" -> new WrapperPlayServerEntityRelativeMove(target.getEntityId(), 0, 0.1, 0, true);
            case "info" -> info(target);
            case "team" -> new WrapperPlayServerTeams("vtest", WrapperPlayServerTeams.TeamMode.ADD_ENTITIES,
                    (WrapperPlayServerTeams.ScoreBoardTeamInfo) null, List.of(target.getName()));
            case "sound" -> sound(target.getLocation());
            case "particle" -> particle(target.getLocation());
            case "suggest" -> new WrapperPlayServerTabComplete(999, new WrapperPlayServerTabComplete.CommandRange(0, 0),
                    List.of(new WrapperPlayServerTabComplete.CommandMatch(target.getName(), null)));
            case "sleep" -> new WrapperPlayServerSystemChatMessage(true, Component.translatable("sleep.players_sleeping",
                    Component.text(args[3]), Component.text(args[4])));
            default -> null;
        };
        if (packet == null) {
            source.getSender().sendMessage("unknown kind " + args[0]);
            return;
        }
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, packet);
        this.plugin.getLogger().info("vtest sent " + args[0] + " " + (target == null ? "-" : target.getName() + " "
                + target.getEntityId()));
    }

    private static @NotNull PacketWrapper<?> info(@NotNull Player target) {
        WrapperPlayServerPlayerInfoUpdate.PlayerInfo entry =
                new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(new UserProfile(target.getUniqueId(), target.getName()));
        entry.setListed(true);
        return new WrapperPlayServerPlayerInfoUpdate(EnumSet.of(WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER,
                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED), entry);
    }

    private static @NotNull PacketWrapper<?> sound(@NotNull Location at) {
        WrapperPlayServerSoundEffect packet = new WrapperPlayServerSoundEffect(Sounds.ENTITY_PLAYER_HURT, SoundCategory.PLAYER,
                new Vector3i(at.getBlockX() * 8, at.getBlockY() * 8, at.getBlockZ() * 8), 1, 1);
        packet.setPosition(new Vector3d(at.getX(), at.getY(), at.getZ()));
        return packet;
    }

    private static @NotNull PacketWrapper<?> particle(@NotNull Location at) {
        return new WrapperPlayServerParticle(new Particle<>(ParticleTypes.BLOCK,
                new ParticleBlockStateData(WrappedBlockState.getDefaultState(StateTypes.STONE))), false,
                new Vector3d(at.getX(), at.getY(), at.getZ()), new Vector3f(0, 0, 0), 0, 1);
    }
}
