package com.minecraftcitiesnetwork.vanish.core.state;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class StateRulesTest {

    @Test
    void reappearOnQuitAppliesUnlessBypassed() {
        Assertions.assertTrue(StateRules.reappearOnQuit(true, true, false, false, true));
        Assertions.assertFalse(StateRules.reappearOnQuit(true, true, true, false, true));
    }

    @Test
    void checkPermissionOnQuitAppliesOnlyToPlayersWhoLostIt() {
        Assertions.assertTrue(StateRules.reappearOnQuit(true, false, false, true, false));
        Assertions.assertFalse(StateRules.reappearOnQuit(true, false, false, true, true));
    }

    @Test
    void aVisiblePlayerNeverReappearsOnQuit() {
        Assertions.assertFalse(StateRules.reappearOnQuit(false, true, false, true, false));
    }

    @Test
    void theQuitMessageIsHiddenForAVanishedPlayer() {
        Assertions.assertTrue(StateRules.hideQuitMessage(true, true, false, false));
        Assertions.assertFalse(StateRules.hideQuitMessage(true, false, false, false));
        Assertions.assertFalse(StateRules.hideQuitMessage(false, true, false, false));
    }

    @Test
    void aForcedReappearKeepsTheRealQuitMessageUnlessConfiguredOtherwise() {
        Assertions.assertFalse(StateRules.hideQuitMessage(true, true, true, false));
        Assertions.assertTrue(StateRules.hideQuitMessage(true, true, true, true));
    }

    @Test
    void worldChangeReappearsWhenConfiguredOrPermissionWasLost() {
        Assertions.assertTrue(StateRules.reappearOnWorldChange(true, true, false, true));
        Assertions.assertTrue(StateRules.reappearOnWorldChange(true, false, true, false));
        Assertions.assertFalse(StateRules.reappearOnWorldChange(true, false, true, true));
        Assertions.assertFalse(StateRules.reappearOnWorldChange(false, true, true, false));
    }
}
