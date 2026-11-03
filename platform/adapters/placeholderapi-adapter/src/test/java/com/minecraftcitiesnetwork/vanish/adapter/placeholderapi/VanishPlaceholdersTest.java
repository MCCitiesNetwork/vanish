package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VanishPlaceholdersTest {

    private record Facts(boolean vanished, Integer useLevel, Integer seeLevel, List<String> visibleVanishedNames,
                         int visibleOnlineCount, String yes, String no, String prefix, String suffix)
            implements PlaceholderFacts {
    }

    private static PlaceholderFacts facts(boolean vanished) {
        return new Facts(vanished, 3, 4, List.of("Alex", "Sam"), 7, "Yes", "No", "[V] ", "");
    }

    @Test
    void everyAliasOfIsVanishedAnswers() {
        for (String alias : List.of("isvanished", "isinvisible", "vanished", "invisible")) {
            Assertions.assertEquals("Yes", VanishPlaceholders.resolve(alias, facts(true)), alias);
            Assertions.assertEquals("No", VanishPlaceholders.resolve(alias, facts(false)), alias);
        }
    }

    @Test
    void thePrefixAndSuffixShowOnlyWhileVanished() {
        Assertions.assertEquals("[V] ", VanishPlaceholders.resolve("vanishprefix", facts(true)));
        Assertions.assertEquals("", VanishPlaceholders.resolve("vanishprefix", facts(false)));
        Assertions.assertEquals("", VanishPlaceholders.resolve("vanishsuffix", facts(true)));
    }

    @Test
    void listsCountsAndLevelsAnswer() {
        Assertions.assertEquals("Alex, Sam", VanishPlaceholders.resolve("vanishedplayers", facts(false)));
        Assertions.assertEquals("7", VanishPlaceholders.resolve("playercount", facts(false)));
        Assertions.assertEquals("3", VanishPlaceholders.resolve("uselevel", facts(false)));
        Assertions.assertEquals("4", VanishPlaceholders.resolve("seelevel", facts(false)));
    }

    @Test
    void levelsAreBlankForAnOfflinePlayer() {
        Facts offline = new Facts(false, null, null, List.of(), 0, "Yes", "No", "", "");
        Assertions.assertEquals("", VanishPlaceholders.resolve("uselevel", offline));
    }

    @Test
    void anUnknownPlaceholderIsLeftToPlaceholderApi() {
        Assertions.assertNull(VanishPlaceholders.resolve("nonsense", facts(true)));
    }

    @Test
    void namesIgnoreCase() {
        Assertions.assertEquals("Yes", VanishPlaceholders.resolve("IsVanished", facts(true)));
    }
}
