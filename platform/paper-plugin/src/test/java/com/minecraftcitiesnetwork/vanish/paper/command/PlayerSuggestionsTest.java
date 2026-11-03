package com.minecraftcitiesnetwork.vanish.paper.command;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PlayerSuggestionsTest {

    private static final OnlineName ALEX = new OnlineName(UUID.fromString("00000000-0000-0000-0000-000000000001"), "Alex");
    private static final OnlineName BOB = new OnlineName(UUID.fromString("00000000-0000-0000-0000-000000000002"), "bob");

    @Test
    void onlinePlayersTheSenderCanSeeAreSuggestedInOrder() {
        Assertions.assertEquals(List.of("Alex", "bob"), PlayerSuggestions.names(List.of(BOB, ALEX), id -> true, List.of()));
    }

    @Test
    void playersTheSenderCannotSeeAreLeftOut() {
        Assertions.assertEquals(List.of("bob"), PlayerSuggestions.names(List.of(BOB, ALEX), id -> !id.equals(ALEX.id()), List.of()));
    }

    @Test
    void offlineVanishedNamesAreAddedWithoutDuplicates() {
        Assertions.assertEquals(List.of("Alex", "Casey"),
                PlayerSuggestions.names(List.of(ALEX), id -> true, List.of("Casey", "alex")));
    }
}
