package com.minecraftcitiesnetwork.vanish.core.compat;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PacketEventsVersionTest {

    @Test
    void theMinimumIsSupported() {
        Assertions.assertTrue(PacketEventsVersion.isSupported("2.14.0"));
    }

    @Test
    void aBuildSuffixIsIgnored() {
        Assertions.assertTrue(PacketEventsVersion.isSupported("2.14.1+abc1234-SNAPSHOT"));
    }

    @Test
    void anOlderPatchReleaseIsRejected() {
        Assertions.assertFalse(PacketEventsVersion.isSupported("2.13.9"));
    }

    @Test
    void versionsCompareAsNumbersNotText() {
        Assertions.assertFalse(PacketEventsVersion.isSupported("2.9.0"));
        Assertions.assertTrue(PacketEventsVersion.isSupported("10.0.0"));
    }

    @Test
    void aMissingPatchNumberCountsAsZero() {
        Assertions.assertTrue(PacketEventsVersion.isSupported("3.0"));
    }

    @Test
    void textThatIsNotAVersionIsRejected() {
        Assertions.assertFalse(PacketEventsVersion.isSupported("missing"));
    }
}
