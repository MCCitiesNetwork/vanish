package com.minecraftcitiesnetwork.vanish.adapter.essentials;

import java.util.Locale;
import org.jetbrains.annotations.NotNull;

/** Recognises a typed {@code /vanish} or {@code /v}, before the command runs. */
final class VanishCommandLine {

    // VanishCommands.ROOT and ROOT_ALIAS. Naming that class here would make the compiler load Cloud,
    // which only the plugin itself compiles against.
    private static final String ROOT = "vanish";
    private static final String ROOT_ALIAS = "v";
    private static final String NAMESPACE = "vanish:";

    private VanishCommandLine() {
    }

    static boolean isVanishCommand(@NotNull String message) {
        String label = message.split(" ", 2)[0].toLowerCase(Locale.ROOT);
        if (!label.startsWith("/")) {
            return false;
        }
        label = label.substring(1);
        if (label.contains(":")) {
            // Only Vanish's own namespace; /essentials:vanish is Essentials' command.
            if (!label.startsWith(NAMESPACE)) {
                return false;
            }
            label = label.substring(NAMESPACE.length());
        }
        return label.equals(ROOT) || label.equals(ROOT_ALIAS);
    }
}
