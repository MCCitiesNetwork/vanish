package com.minecraftcitiesnetwork.vanish.adapter.friends;

import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import java.util.UUID;
import java.util.function.Predicate;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class NoticeRecipientsTest {

    private final VisibilityChecker checker = Viewers.checker(new VanishedPlayers());

    private Predicate<UUID> recipients(boolean fakeLine, boolean staffOnly, boolean silent) {
        return NoticeRecipients.of(fakeLine, staffOnly, silent, Viewers.STAFF, this.checker);
    }

    @Test
    void friendsWhoCouldNotSeeThePlayerAreToldAndThoseWhoCouldAreNot() {
        Predicate<UUID> recipients = recipients(true, false, false);
        Assertions.assertTrue(recipients.test(Viewers.PLAYER));
        Assertions.assertFalse(recipients.test(Viewers.SEER));
    }

    @Test
    void nobodyIsToldWhenTheFakeLineIsOff() {
        Assertions.assertFalse(recipients(false, false, false).test(Viewers.PLAYER));
    }

    @Test
    void nobodyIsToldOfASilentChange() {
        Assertions.assertFalse(recipients(true, false, true).test(Viewers.PLAYER));
    }

    @Test
    void nobodyIsToldWhenOnlyStaffGetTheFakeLine() {
        Assertions.assertFalse(recipients(true, true, false).test(Viewers.PLAYER));
    }
}
