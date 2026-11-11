package com.minecraftcitiesnetwork.vanish.core.packet;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class WithheldTeamEntriesTest {

    private static final UUID PAT = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SAM = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Set<String> ALEX_HIDDEN = Set.of("alex");

    @Test
    void aHiddenNameIsWithheldFromAnAdd() {
        WithheldTeamEntries withheld = new WithheldTeamEntries();
        Assertions.assertEquals(List.of("Lee"), withheld.added(PAT, "Vanished", List.of("Alex", "Lee"), ALEX_HIDDEN));
        Assertions.assertFalse(withheld.isEmpty());
    }

    @Test
    void theRemovalOfAWithheldEntryIsWithheldOnceThePlayerIsVisibleAgain() {
        WithheldTeamEntries withheld = new WithheldTeamEntries();
        withheld.added(PAT, "Vanished", List.of("Alex"), ALEX_HIDDEN);
        Assertions.assertEquals(List.of(), withheld.removed(PAT, "Vanished", List.of("Alex"), Set.of()));
        Assertions.assertTrue(withheld.isEmpty());
        Assertions.assertEquals(List.of("Alex"), withheld.removed(PAT, "Vanished", List.of("Alex"), Set.of()));
    }

    @Test
    void onlyTheViewerItWasWithheldFromIsAffected() {
        WithheldTeamEntries withheld = new WithheldTeamEntries();
        withheld.added(PAT, "Vanished", List.of("Alex"), ALEX_HIDDEN);
        Assertions.assertEquals(List.of("Alex"), withheld.removed(SAM, "Vanished", List.of("Alex"), Set.of()));
    }

    @Test
    void anAddThatArrivesReplacesTheWithheldEntry() {
        WithheldTeamEntries withheld = new WithheldTeamEntries();
        withheld.added(PAT, "Vanished", List.of("Alex"), ALEX_HIDDEN);
        Assertions.assertEquals(List.of("Alex"), withheld.added(PAT, "Red", List.of("Alex"), Set.of()));
        Assertions.assertTrue(withheld.isEmpty());
        Assertions.assertEquals(List.of("Alex"), withheld.removed(PAT, "Red", List.of("Alex"), Set.of()));
    }

    @Test
    void aRemovalFromAnotherTeamIsNotWithheld() {
        WithheldTeamEntries withheld = new WithheldTeamEntries();
        withheld.added(PAT, "Vanished", List.of("Alex"), ALEX_HIDDEN);
        Assertions.assertEquals(List.of("Alex"), withheld.removed(PAT, "Red", List.of("Alex"), Set.of()));
    }

    @Test
    void aHiddenNameIsStillWithheldFromARemoval() {
        WithheldTeamEntries withheld = new WithheldTeamEntries();
        Assertions.assertEquals(List.of("Lee"), withheld.removed(PAT, "Red", List.of("Alex", "Lee"), ALEX_HIDDEN));
    }

    @Test
    void removingTheTeamOrForgettingTheViewerClearsItsEntries() {
        WithheldTeamEntries withheld = new WithheldTeamEntries();
        withheld.added(PAT, "Vanished", List.of("Alex"), ALEX_HIDDEN);
        withheld.teamRemoved(PAT, "Vanished");
        Assertions.assertTrue(withheld.isEmpty());
        withheld.added(PAT, "Vanished", List.of("Alex"), ALEX_HIDDEN);
        withheld.forgetViewer(PAT);
        Assertions.assertTrue(withheld.isEmpty());
    }
}
