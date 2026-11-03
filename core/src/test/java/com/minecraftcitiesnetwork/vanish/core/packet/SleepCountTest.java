package com.minecraftcitiesnetwork.vanish.core.packet;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SleepCountTest {

    @Test
    void hiddenSleepingIgnoredPlayersLeaveBothNumbers() {
        // One real sleeper and one vanished, sleeping-ignored player: vanilla shows 2/2.
        Assertions.assertEquals(new SleepCount(1, 1), SleepCount.adjust(2, 2, 1, true));
    }

    @Test
    void hiddenAwakePlayersLeaveOnlyTheNeededNumber() {
        Assertions.assertEquals(new SleepCount(1, 1), SleepCount.adjust(1, 2, 1, false));
    }

    @Test
    void numbersNeverDropBelowTheirFloor() {
        Assertions.assertEquals(new SleepCount(0, 1), SleepCount.adjust(1, 1, 3, true));
    }

    @Test
    void nobodyHiddenChangesNothing() {
        Assertions.assertEquals(new SleepCount(2, 3), SleepCount.adjust(2, 3, 0, true));
    }
}
