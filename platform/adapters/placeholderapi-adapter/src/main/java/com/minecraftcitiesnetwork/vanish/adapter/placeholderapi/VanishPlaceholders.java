package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import org.jetbrains.annotations.NotNull;

/** The answers to {@code %vanish_<name>%}. Empty means "not ours", which PlaceholderAPI leaves as typed. */
public final class VanishPlaceholders {

    private VanishPlaceholders() {
    }

    public static @NotNull Optional<String> resolve(@NotNull String name, @NotNull PlaceholderFacts facts) {
        return Optional.ofNullable(switch (name.toLowerCase(Locale.ROOT)) {
            case "isvanished", "isinvisible", "vanished", "invisible" -> facts.vanished() ? facts.yes() : facts.no();
            case "vanishprefix" -> facts.vanished() ? facts.prefix() : "";
            case "vanishsuffix" -> facts.vanished() ? facts.suffix() : "";
            case "vanishedplayers" -> String.join(", ", facts.visibleVanishedNames());
            case "playercount" -> Integer.toString(facts.visibleOnlineCount());
            case "uselevel" -> text(facts.useLevel());
            case "seelevel" -> text(facts.seeLevel());
            default -> null;
        });
    }

    private static @NotNull String text(@NotNull OptionalInt level) {
        return level.isPresent() ? Integer.toString(level.getAsInt()) : "";
    }
}
