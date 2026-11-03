package com.minecraftcitiesnetwork.vanish.paper.command;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.jetbrains.annotations.NotNull;

/** Names offered for a player argument: online players the sender can see, plus offline vanished players. */
public final class PlayerSuggestions {

    private PlayerSuggestions() {
    }

    public static @NotNull List<String> names(@NotNull Collection<OnlineName> online, @NotNull Predicate<UUID> senderCanSee,
                                             @NotNull Collection<String> offlineVanishedNames) {
        List<String> names = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (OnlineName player : online) {
            if (senderCanSee.test(player.id()) && seen.add(player.name().toLowerCase(Locale.ROOT))) {
                names.add(player.name());
            }
        }
        for (String name : offlineVanishedNames) {
            if (seen.add(name.toLowerCase(Locale.ROOT))) {
                names.add(name);
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return List.copyOf(names);
    }
}
