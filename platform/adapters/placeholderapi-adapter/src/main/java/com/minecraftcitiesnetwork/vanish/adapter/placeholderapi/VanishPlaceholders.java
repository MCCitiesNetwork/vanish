package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import java.util.Locale;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The answers to {@code %vanish_<name>%}. Null means "not ours", which PlaceholderAPI leaves as typed. */
public final class VanishPlaceholders {

    private VanishPlaceholders() {
    }

    public static @Nullable String resolve(@NotNull String name, @NotNull PlaceholderFacts facts) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "isvanished", "isinvisible", "vanished", "invisible" -> facts.vanished() ? facts.yes() : facts.no();
            case "vanishprefix" -> facts.vanished() ? facts.prefix() : "";
            case "vanishsuffix" -> facts.vanished() ? facts.suffix() : "";
            case "vanishedplayers" -> String.join(", ", facts.visibleVanishedNames());
            case "playercount" -> Integer.toString(facts.visibleOnlineCount());
            case "uselevel" -> facts.useLevel() == null ? "" : facts.useLevel().toString();
            case "seelevel" -> facts.seeLevel() == null ? "" : facts.seeLevel().toString();
            default -> null;
        };
    }
}
