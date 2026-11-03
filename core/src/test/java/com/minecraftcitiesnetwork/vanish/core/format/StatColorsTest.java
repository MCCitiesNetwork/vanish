package com.minecraftcitiesnetwork.vanish.core.format;

import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class StatColorsTest {

    @Test
    void pingColoursFollowTheSpecThresholds() {
        Assertions.assertEquals("dark_green", StatColors.pingColor(79));
        Assertions.assertEquals("green", StatColors.pingColor(80));
        Assertions.assertEquals("green", StatColors.pingColor(149));
        Assertions.assertEquals("gold", StatColors.pingColor(150));
        Assertions.assertEquals("red", StatColors.pingColor(300));
        Assertions.assertEquals("dark_red", StatColors.pingColor(600));
    }

    @Test
    void pingIsCappedAndNeverNegative() {
        Assertions.assertEquals(999_999, StatColors.cappedPing(5_000_000));
        Assertions.assertEquals(0, StatColors.cappedPing(-1));
    }

    @Test
    void tpsColoursFollowTheSpecThresholds() {
        Assertions.assertEquals("dark_green", StatColors.tpsColor(19.5));
        Assertions.assertEquals("green", StatColors.tpsColor(19));
        Assertions.assertEquals("gold", StatColors.tpsColor(15));
        Assertions.assertEquals("red", StatColors.tpsColor(12));
        Assertions.assertEquals("dark_red", StatColors.tpsColor(8));
    }

    @Test
    void tpsIsShownToOneDecimalAndCappedAtTwenty() {
        Assertions.assertEquals("20.0", StatColors.formatTps(20.04));
        Assertions.assertEquals("18.3", StatColors.formatTps(18.27));
    }

    @Test
    void healthIsRedOnlyBelowOne() {
        Assertions.assertEquals(Optional.of("red"), StatColors.healthColor(0.5));
        Assertions.assertEquals(Optional.empty(), StatColors.healthColor(1));
        Assertions.assertEquals("19.5", StatColors.formatHealth(19.5));
    }
}
