package com.minecraftcitiesnetwork.vanish.core.spy;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class DoubleTapTest {

    @Test
    void twoReleasesWithin350MillisecondsAreADoubleTap() {
        Assertions.assertTrue(DoubleTap.isDoubleTap(1_000, 1_350));
        Assertions.assertFalse(DoubleTap.isDoubleTap(1_000, 1_351));
    }

    @Test
    void aFirstReleaseIsNever() {
        Assertions.assertFalse(DoubleTap.isDoubleTap(0, 100));
    }
}
