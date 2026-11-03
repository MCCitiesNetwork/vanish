package com.minecraftcitiesnetwork.vanish.core.join;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class JoinDecisionTest {

    private static JoinOutcome decide(PendingState pending, boolean mayVanish, boolean holdsJoinVanished,
                                      boolean checkPermission, boolean autoVanish) {
        return JoinDecision.decide(new JoinFacts(pending, mayVanish, holdsJoinVanished, checkPermission, autoVanish));
    }

    @Test
    void aSavedVanishIsRestored() {
        Assertions.assertEquals(new JoinOutcome(true, false, false, false),
                decide(new PendingState.Loaded(true, false), true, false, true, false));
    }

    @Test
    void aSavedVisibleStateStaysVisible() {
        Assertions.assertEquals(new JoinOutcome(false, false, false, false),
                decide(new PendingState.Loaded(false, false), true, false, true, false));
    }

    @Test
    void aFailedReadVanishesStaffAndTellsThem() {
        Assertions.assertEquals(new JoinOutcome(true, false, false, true),
                decide(new PendingState.Failed(), true, false, true, false));
    }

    @Test
    void aFailedReadLeavesOrdinaryPlayersVisible() {
        Assertions.assertEquals(new JoinOutcome(false, false, false, false),
                decide(new PendingState.Failed(), false, false, true, false));
    }

    @Test
    void aMissingReadIsTreatedAsAFailedOne() {
        Assertions.assertEquals(new JoinOutcome(true, false, false, true), decide(null, true, false, true, false));
    }

    @Test
    void aPlayerWhoLostPermissionIsMadeVisibleAndSaved() {
        Assertions.assertEquals(new JoinOutcome(false, true, false, false),
                decide(new PendingState.Loaded(true, false), false, false, true, false));
    }

    @Test
    void withoutThePermissionCheckTheSavedVanishStands() {
        Assertions.assertEquals(new JoinOutcome(true, false, false, false),
                decide(new PendingState.Loaded(true, false), false, false, false, false));
    }

    @Test
    void autoVanishVanishesAndSaves() {
        Assertions.assertEquals(new JoinOutcome(true, true, true, false),
                decide(new PendingState.Loaded(false, false), true, true, true, true));
    }

    @Test
    void autoVanishNeedsThePermission() {
        Assertions.assertEquals(new JoinOutcome(false, false, false, false),
                decide(new PendingState.Loaded(false, false), true, false, true, true));
    }

    @Test
    void autoVanishCanVanishAgainAfterThePermissionCheckClears() {
        Assertions.assertEquals(new JoinOutcome(true, false, true, false),
                decide(new PendingState.Loaded(true, false), false, true, true, true));
    }

    @Test
    void nothingIsSavedAfterAFailedRead() {
        Assertions.assertEquals(new JoinOutcome(true, false, true, false),
                decide(new PendingState.Failed(), false, true, true, true));
    }
}
