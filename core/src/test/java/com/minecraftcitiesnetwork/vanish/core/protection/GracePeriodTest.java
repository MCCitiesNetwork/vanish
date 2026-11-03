package com.minecraftcitiesnetwork.vanish.core.protection;

import java.time.Instant;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class GracePeriodTest {

    private static final Instant REAPPEARED = Instant.parse("2026-11-03T10:00:00Z");

    @Test
    void theGraceLastsTheConfiguredSeconds() {
        Assertions.assertTrue(GracePeriod.active(REAPPEARED, REAPPEARED.plusSeconds(4), 5));
        Assertions.assertFalse(GracePeriod.active(REAPPEARED, REAPPEARED.plusSeconds(5), 5));
    }

    @Test
    void zeroSecondsMeansNoGrace() {
        Assertions.assertFalse(GracePeriod.active(REAPPEARED, REAPPEARED, 0));
    }
}
