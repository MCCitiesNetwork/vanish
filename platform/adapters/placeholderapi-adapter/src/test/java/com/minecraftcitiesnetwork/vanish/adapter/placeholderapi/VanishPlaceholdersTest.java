package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VanishPlaceholdersTest {

    private record Facts(boolean vanished, OptionalInt useLevel, OptionalInt seeLevel, List<String> visibleVanishedNames,
                         int visibleOnlineCount, String yes, String no, String prefix, String suffix)
            implements PlaceholderFacts {
    }

    private static PlaceholderFacts facts(boolean vanished) {
        return new Facts(vanished, OptionalInt.of(3), OptionalInt.of(4), List.of("Alex", "Sam"), 7, "Yes", "No", "[V] ", "");
    }

    @Test
    void everyAliasOfIsVanishedAnswers() {
        for (String alias : List.of("isvanished", "isinvisible", "vanished", "invisible")) {
            Assertions.assertEquals(Optional.of("Yes"), VanishPlaceholders.resolve(alias, facts(true)), alias);
            Assertions.assertEquals(Optional.of("No"), VanishPlaceholders.resolve(alias, facts(false)), alias);
        }
    }

    @Test
    void thePrefixAndSuffixShowOnlyWhileVanished() {
        Assertions.assertEquals(Optional.of("[V] "), VanishPlaceholders.resolve("vanishprefix", facts(true)));
        Assertions.assertEquals(Optional.of(""), VanishPlaceholders.resolve("vanishprefix", facts(false)));
        Assertions.assertEquals(Optional.of(""), VanishPlaceholders.resolve("vanishsuffix", facts(true)));
    }

    @Test
    void listsCountsAndLevelsAnswer() {
        Assertions.assertEquals(Optional.of("Alex, Sam"), VanishPlaceholders.resolve("vanishedplayers", facts(false)));
        Assertions.assertEquals(Optional.of("7"), VanishPlaceholders.resolve("playercount", facts(false)));
        Assertions.assertEquals(Optional.of("3"), VanishPlaceholders.resolve("uselevel", facts(false)));
        Assertions.assertEquals(Optional.of("4"), VanishPlaceholders.resolve("seelevel", facts(false)));
    }

    @Test
    void levelsAreBlankForAnOfflinePlayer() {
        Facts offline = new Facts(false, OptionalInt.empty(), OptionalInt.empty(), List.of(), 0, "Yes", "No", "", "");
        Assertions.assertEquals(Optional.of(""), VanishPlaceholders.resolve("uselevel", offline));
    }

    @Test
    void anUnknownPlaceholderIsLeftToPlaceholderApi() {
        Assertions.assertTrue(VanishPlaceholders.resolve("nonsense", facts(true)).isEmpty());
    }

    @Test
    void namesIgnoreCase() {
        Assertions.assertEquals(Optional.of("Yes"), VanishPlaceholders.resolve("IsVanished", facts(true)));
    }
}
