package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/** One entry of {@code vanish-commands} or {@code reappear-commands}: console by default, the player with {@code [P]}. */
public record StateChangeCommand(boolean asPlayer, @NotNull String command) {

    private static final String PLAYER_PREFIX = "[P]";

    public static @NotNull Optional<StateChangeCommand> parse(@NotNull String entry, @NotNull String playerName) {
        String text = entry.strip();
        boolean asPlayer = text.startsWith(PLAYER_PREFIX);
        if (asPlayer) {
            text = text.substring(PLAYER_PREFIX.length()).strip();
        }
        if (text.startsWith("/")) {
            text = text.substring(1);
        }
        if (text.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new StateChangeCommand(asPlayer, text.replace("<player>", playerName)));
    }
}
