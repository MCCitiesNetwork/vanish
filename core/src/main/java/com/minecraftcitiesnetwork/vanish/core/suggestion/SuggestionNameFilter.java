package com.minecraftcitiesnetwork.vanish.core.suggestion;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.jetbrains.annotations.NotNull;

/** Decides whether a suggestion would reveal a hidden player's name. */
public final class SuggestionNameFilter {

    // Everything that cannot appear in a player name separates words, so "team:Steve" holds the
    // word "Steve" while "Stevenson" does not.
    private static final Pattern SEPARATOR = Pattern.compile("[^A-Za-z0-9_]+");

    private SuggestionNameFilter() {
    }

    /** @param hiddenLowerCaseNames names hidden from the viewer, lower-cased with {@link Locale#ROOT} */
    public static boolean mentionsHiddenName(@NotNull String text, @NotNull Set<String> hiddenLowerCaseNames) {
        if (hiddenLowerCaseNames.isEmpty() || text.isEmpty()) {
            return false;
        }
        for (String word : SEPARATOR.split(text)) {
            if (!word.isEmpty() && hiddenLowerCaseNames.contains(word.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}
