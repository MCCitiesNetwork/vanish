package com.minecraftcitiesnetwork.vanish.core.visibility;

import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class LayerLevelsTest {

    @Test
    void theHighestHeldLevelWins() {
        Set<Integer> held = Set.of(3, 7);
        Assertions.assertEquals(7, LayerLevels.highest(held::contains, false, 100));
    }

    @Test
    void theBarePermissionAloneCountsAsLevelOne() {
        Assertions.assertEquals(1, LayerLevels.highest(level -> false, true, 100));
    }

    @Test
    void holdingNothingIsLevelZero() {
        Assertions.assertEquals(0, LayerLevels.highest(level -> false, false, 100));
    }

    @Test
    void aLevelAboveTheMaximumIsIgnored() {
        Assertions.assertEquals(0, LayerLevels.highest(level -> level == 101, false, 100));
    }

    @Test
    void aLevelAtTheMaximumCounts() {
        Assertions.assertEquals(100, LayerLevels.highest(level -> level == 100, false, 100));
    }
}
