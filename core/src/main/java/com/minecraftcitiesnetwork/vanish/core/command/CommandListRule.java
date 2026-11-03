package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/** The vanished command blacklist or whitelist. Only the first word is checked; aliases are not resolved. */
public final class CommandListRule {

    private CommandListRule() {
    }

    /** @param alwaysAllowed this plugin's own command labels, allowed in whitelist mode */
    public static boolean isBlocked(@NotNull String commandLine, @NotNull List<String> listed, boolean whitelist,
                                    @NotNull Set<String> alwaysAllowed) {
        if (listed.isEmpty()) {
            return false;
        }
        String label = CommandLines.label(commandLine);
        if (whitelist && containsIgnoringCase(alwaysAllowed, label)) {
            return false;
        }
        boolean onList = containsIgnoringCase(listed, label);
        return whitelist != onList;
    }

    private static boolean containsIgnoringCase(@NotNull Collection<String> values, @NotNull String label) {
        for (String value : values) {
            if (value.equalsIgnoreCase(label)) {
                return true;
            }
        }
        return false;
    }
}
