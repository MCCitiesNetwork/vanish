package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.List;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/** Matches a typed command against a {@code custom-command-messages} template such as {@code /msg <vanished>}. */
public final class CommandTemplateMatcher {

    private static final String TARGET = "<vanished>";

    private CommandTemplateMatcher() {
    }

    /** The word in the template's {@code <vanished>} position, if every word before it matches. */
    public static @NotNull Optional<String> target(@NotNull String template, @NotNull String commandLine) {
        List<String> templateWords = CommandLines.words(template);
        List<String> typedWords = CommandLines.words(commandLine);
        int targetIndex = templateWords.indexOf(TARGET);
        if (targetIndex < 1 || typedWords.size() <= targetIndex) {
            return Optional.empty();
        }
        for (int index = 0; index < targetIndex; index++) {
            String expected = templateWords.get(index);
            String typed = typedWords.get(index);
            if (index == 0) {
                expected = CommandLines.stripNamespace(expected);
                typed = CommandLines.stripNamespace(typed);
            }
            if (!expected.equalsIgnoreCase(typed)) {
                return Optional.empty();
            }
        }
        return Optional.of(typedWords.get(targetIndex));
    }
}
