package com.minecraftcitiesnetwork.vanish.core.chat;

import org.jetbrains.annotations.NotNull;

/** The {@code require-chat-suffix} setting: off, deny, or a suffix a vanished player must type. */
public sealed interface ChatSuffixRule {

    record Off() implements ChatSuffixRule {
    }

    record Deny() implements ChatSuffixRule {
    }

    record RequireSuffix(@NotNull String suffix) implements ChatSuffixRule {
    }

    static @NotNull ChatSuffixRule fromSetting(@NotNull String setting) {
        String trimmed = setting.strip();
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("off")) {
            return new Off();
        }
        if (trimmed.equalsIgnoreCase("deny")) {
            return new Deny();
        }
        return new RequireSuffix(trimmed);
    }

    /** @param plainMessage the message as plain text */
    default @NotNull ChatDecision decide(@NotNull String plainMessage) {
        return switch (this) {
            case Off _ -> new ChatDecision.Send(plainMessage);
            case Deny _ -> new ChatDecision.Denied();
            case RequireSuffix require -> {
                String suffix = require.suffix();
                if (!plainMessage.endsWith(suffix)) {
                    yield new ChatDecision.MissingSuffix(suffix);
                }
                String trimmed = plainMessage.substring(0, plainMessage.length() - suffix.length());
                // Only the suffix: nothing to send, so treat it as a message still missing its suffix.
                yield trimmed.isBlank() ? new ChatDecision.MissingSuffix(suffix) : new ChatDecision.Send(trimmed);
            }
        };
    }
}
