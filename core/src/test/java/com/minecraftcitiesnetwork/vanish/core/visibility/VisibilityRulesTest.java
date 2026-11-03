package com.minecraftcitiesnetwork.vanish.core.visibility;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VisibilityRulesTest {

    private static final VisibilityPolicy LAYERS_OFF = new VisibilityPolicy(false, true);
    private static final VisibilityPolicy LAYERS_OFF_NO_SEE = new VisibilityPolicy(false, false);
    private static final VisibilityPolicy LAYERS_ON = new VisibilityPolicy(true, true);

    @Test
    void withLayersOffAViewerHoldingSeeSeesTheTarget() {
        Assertions.assertTrue(VisibilityRules.canSee(LAYERS_OFF, new ViewerAccess(true, 0), 0));
    }

    @Test
    void withLayersOffAViewerWithoutSeeDoesNot() {
        Assertions.assertFalse(VisibilityRules.canSee(LAYERS_OFF, new ViewerAccess(false, 0), 0));
    }

    @Test
    void withTheSeePermissionDisabledNobodySeesVanishedPlayers() {
        Assertions.assertFalse(VisibilityRules.canSee(LAYERS_OFF_NO_SEE, new ViewerAccess(true, 0), 0));
    }

    @Test
    void withLayersOnAnEqualLevelSeesTheTarget() {
        Assertions.assertTrue(VisibilityRules.canSee(LAYERS_ON, new ViewerAccess(true, 5), 5));
    }

    @Test
    void withLayersOnALowerLevelDoesNot() {
        Assertions.assertFalse(VisibilityRules.canSee(LAYERS_ON, new ViewerAccess(true, 4), 5));
    }

    @Test
    void aSeeLevelOfZeroNeverSees() {
        Assertions.assertFalse(VisibilityRules.canSee(LAYERS_ON, new ViewerAccess(false, 0), 0));
    }

    @Test
    void aTargetUseLevelOfZeroCountsAsOne() {
        Assertions.assertTrue(VisibilityRules.canSee(LAYERS_ON, new ViewerAccess(true, 1), 0));
    }
}
