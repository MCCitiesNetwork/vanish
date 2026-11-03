package com.minecraftcitiesnetwork.vanish.adapter.discordsrv;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class FakeAnnouncementTest {

    @Test
    void sentOnlyForANonSilentChangeWithTheBroadcastOn() {
        Assertions.assertTrue(FakeAnnouncement.shouldSend(false, true));
        Assertions.assertFalse(FakeAnnouncement.shouldSend(true, true));
        Assertions.assertFalse(FakeAnnouncement.shouldSend(false, false));
        Assertions.assertFalse(FakeAnnouncement.shouldSend(true, false));
    }
}
