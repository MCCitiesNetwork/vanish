package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.List;
import java.util.Locale;
import org.jetbrains.annotations.NotNull;

/** Splits a typed command line into words. */
public final class CommandLines {

    private CommandLines() {
    }

    /** The words of a command line, without its leading slash. */
    public static @NotNull List<String> words(@NotNull String commandLine) {
        String trimmed = commandLine.strip();
        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.isEmpty()) {
            return List.of();
        }
        return List.of(trimmed.split("\\s+"));
    }

    /** The command's name: the first word, without slash or {@code plugin:} namespace, in lower case. */
    public static @NotNull String label(@NotNull String commandLine) {
        List<String> words = words(commandLine);
        return words.isEmpty() ? "" : stripNamespace(words.getFirst()).toLowerCase(Locale.ROOT);
    }

    static @NotNull String stripNamespace(@NotNull String word) {
        int colon = word.indexOf(':');
        return colon < 0 ? word : word.substring(colon + 1);
    }
}
