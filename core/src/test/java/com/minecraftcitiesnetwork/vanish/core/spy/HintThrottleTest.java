package com.minecraftcitiesnetwork.vanish.core.spy;

import java.time.Instant;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class HintThrottleTest {

    private static final Instant SHOWN = Instant.parse("2026-11-03T10:00:00Z");

    @Test
    void theFirstHintIsShown() {
        Assertions.assertTrue(HintThrottle.shouldShow(null, SHOWN));
    }

    @Test
    void anotherHintWaitsFiveMinutes() {
        Assertions.assertFalse(HintThrottle.shouldShow(SHOWN, SHOWN.plusSeconds(299)));
        Assertions.assertTrue(HintThrottle.shouldShow(SHOWN, SHOWN.plusSeconds(300)));
    }
}
