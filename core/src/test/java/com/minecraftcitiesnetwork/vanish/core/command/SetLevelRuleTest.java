package com.minecraftcitiesnetwork.vanish.core.command;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SetLevelRuleTest {

    @Test
    void aLevelInRangeIsAccepted() {
        Assertions.assertEquals(new SetLevelResult.Accepted(5), SetLevelRule.check(true, true, 5, 100, false, level -> false));
    }

    @Test
    void layersMustBeOn() {
        Assertions.assertEquals(new SetLevelResult.LayersDisabled(), SetLevelRule.check(false, true, 5, 100, false, level -> true));
    }

    @Test
    void thePlayerMustBeVanished() {
        Assertions.assertEquals(new SetLevelResult.NotVanished(), SetLevelRule.check(true, false, 5, 100, false, level -> true));
    }

    @Test
    void levelsOutsideOneToTheMaximumAreInvalid() {
        Assertions.assertEquals(new SetLevelResult.Invalid(100), SetLevelRule.check(true, true, 0, 100, false, level -> true));
        Assertions.assertEquals(new SetLevelResult.Invalid(100), SetLevelRule.check(true, true, 101, 100, false, level -> true));
        Assertions.assertEquals(new SetLevelResult.Accepted(100), SetLevelRule.check(true, true, 100, 100, false, level -> true));
    }

    @Test
    void strictModeNeedsThePermissionForThatLevel() {
        Assertions.assertEquals(new SetLevelResult.Denied(7), SetLevelRule.check(true, true, 7, 100, true, level -> level == 6));
        Assertions.assertEquals(new SetLevelResult.Accepted(6), SetLevelRule.check(true, true, 6, 100, true, level -> level == 6));
    }
}
