package com.minecraftcitiesnetwork.vanish.core.broadcast;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class BroadcastRuleTest {

    @Test
    void everyoneGetsTheNormalMessageByDefault() {
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, false, false, false, false, false));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, false, false, false, false, true));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, false, false, false, true, false));
    }

    @Test
    void staffGetTheirOwnMessageWhenConfigured() {
        Assertions.assertEquals(BroadcastMessage.STAFF, BroadcastRule.decide(false, false, true, false, false, true));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, false, true, false, false, false));
    }

    @Test
    void playersOnlyLeavesStaffOut() {
        Assertions.assertEquals(BroadcastMessage.NONE, BroadcastRule.decide(true, false, false, false, false, true));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(true, false, false, false, false, false));
    }

    @Test
    void staffOnlyLeavesOrdinaryPlayersAndTheSubjectOut() {
        Assertions.assertEquals(BroadcastMessage.NONE, BroadcastRule.decide(false, true, false, false, false, false));
        Assertions.assertEquals(BroadcastMessage.NONE, BroadcastRule.decide(false, true, false, false, true, false));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, true, false, false, false, true));
    }

    @Test
    void silentSkipsOrdinaryPlayersAndTheSubjectButNotStaff() {
        Assertions.assertEquals(BroadcastMessage.NONE, BroadcastRule.decide(false, false, false, true, false, false));
        Assertions.assertEquals(BroadcastMessage.NONE, BroadcastRule.decide(false, false, false, true, true, false));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, false, false, true, false, true));
    }

    @Test
    void ordinaryPlayersAreReachedUnlessTheChangeIsSilentOrForStaffOnly() {
        Assertions.assertTrue(BroadcastRule.reachesOrdinaryPlayers(false, false));
        Assertions.assertFalse(BroadcastRule.reachesOrdinaryPlayers(true, false));
        Assertions.assertFalse(BroadcastRule.reachesOrdinaryPlayers(false, true));
    }
}
