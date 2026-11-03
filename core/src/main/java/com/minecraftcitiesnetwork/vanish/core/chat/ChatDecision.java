package com.minecraftcitiesnetwork.vanish.core.chat;

import org.jetbrains.annotations.NotNull;

/** What happens to a vanished player's chat message. */
public sealed interface ChatDecision {

    record Send(@NotNull String message) implements ChatDecision {
    }

    record Denied() implements ChatDecision {
    }

    record MissingSuffix(@NotNull String suffix) implements ChatDecision {
    }
}
