package com.minecraftcitiesnetwork.vanish.core.suggestion;

import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SuggestionNameFilterTest {

    private static final Set<String> HIDDEN = Set.of("steve", "12345");

    @Test
    void anExactNameMatches() {
        Assertions.assertTrue(SuggestionNameFilter.mentionsHiddenName("Steve", HIDDEN));
    }

    @Test
    void matchingIgnoresCase() {
        Assertions.assertTrue(SuggestionNameFilter.mentionsHiddenName("sTeVe", HIDDEN));
    }

    @Test
    void aNameInsideLongerTextMatches() {
        Assertions.assertTrue(SuggestionNameFilter.mentionsHiddenName("team:Steve", HIDDEN));
    }

    @Test
    void aNameInATooltipSentenceMatches() {
        Assertions.assertTrue(SuggestionNameFilter.mentionsHiddenName("Steve (online)", HIDDEN));
    }

    @Test
    void partOfAWordDoesNotMatch() {
        Assertions.assertFalse(SuggestionNameFilter.mentionsHiddenName("Stevenson", HIDDEN));
    }

    @Test
    void anAllDigitNameMatches() {
        Assertions.assertTrue(SuggestionNameFilter.mentionsHiddenName("12345", HIDDEN));
    }

    @Test
    void nothingMatchesWhenNobodyIsHidden() {
        Assertions.assertFalse(SuggestionNameFilter.mentionsHiddenName("Steve", Set.of()));
    }

    @Test
    void emptyTextDoesNotMatch() {
        Assertions.assertFalse(SuggestionNameFilter.mentionsHiddenName("", HIDDEN));
    }
}
