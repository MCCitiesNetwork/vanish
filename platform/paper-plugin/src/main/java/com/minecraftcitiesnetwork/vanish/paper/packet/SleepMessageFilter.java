package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import com.minecraftcitiesnetwork.vanish.core.packet.PlayerPositions;
import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import com.minecraftcitiesnetwork.vanish.core.packet.SleepCount;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import org.jetbrains.annotations.NotNull;

/** Takes players hidden from the viewer out of vanilla's "sleeping / needed" message. */
public final class SleepMessageFilter implements PacketFilter {

    private static final String KEY = "sleep.players_sleeping";

    private final VisibilityRegistry registry;
    private final PlayerPositions positions;
    private final AtomicReference<VanishSettings> settings;

    public SleepMessageFilter(@NotNull VisibilityRegistry registry, @NotNull PlayerPositions positions,
                              @NotNull AtomicReference<VanishSettings> settings) {
        this.registry = registry;
        this.positions = positions;
        this.settings = settings;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.SYSTEM_CHAT_MESSAGE;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        WrapperPlayServerSystemChatMessage packet = new WrapperPlayServerSystemChatMessage(event);
        if (!(packet.getMessage() instanceof TranslatableComponent message) || !KEY.equals(message.key())
                || message.arguments().size() != 2) {
            return;
        }
        Optional<Position> viewerPosition = this.positions.of(viewer);
        if (viewerPosition.isEmpty()) {
            return;
        }
        String world = viewerPosition.get().world();
        int hidden = (int) HiddenPositions.of(this.registry, this.positions, viewer).stream()
                .filter(position -> position.world().equals(world))
                .count();
        OptionalInt sleeping = number(message.arguments().get(0));
        OptionalInt needed = number(message.arguments().get(1));
        if (hidden == 0 || sleeping.isEmpty() || needed.isEmpty()) {
            return;
        }
        SleepCount adjusted = SleepCount.adjust(sleeping.getAsInt(), needed.getAsInt(), hidden,
                this.settings.get().invisibility().setSleepingIgnored());
        packet.setMessage(message.arguments(List.of(TranslationArgument.numeric(adjusted.sleeping()),
                TranslationArgument.numeric(adjusted.needed()))));
        event.markForReEncode(true);
    }

    private static @NotNull OptionalInt number(@NotNull TranslationArgument argument) {
        if (argument.value() instanceof Number number) {
            return OptionalInt.of(number.intValue());
        }
        Component component = argument.asComponent();
        if (component instanceof TextComponent text) {
            try {
                return OptionalInt.of(Integer.parseInt(text.content().strip()));
            } catch (NumberFormatException ex) {
                return OptionalInt.empty();
            }
        }
        return OptionalInt.empty();
    }
}
