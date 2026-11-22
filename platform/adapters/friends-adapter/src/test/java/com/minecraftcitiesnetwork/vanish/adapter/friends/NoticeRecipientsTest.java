package com.minecraftcitiesnetwork.vanish.adapter.friends;

import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityPolicy;
import com.minecraftcitiesnetwork.vanish.paper.settings.BroadcastAudience;
import java.util.UUID;
import java.util.function.Predicate;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NoticeRecipientsTest {

    private static final UUID STAFF = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SEER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private final Sessions sessions = new Sessions();
    private final VisibilityChecker checker = new VisibilityChecker(new VanishedPlayers(), this.sessions,
            () -> new VisibilityPolicy(false, true));

    private static Session session(boolean holdsSee) {
        return new Session(new PlayerAccess(true, 1, new ViewerAccess(holdsSee, 1)), false);
    }

    @BeforeEach
    void everyoneIsOnline() {
        this.sessions.put(STAFF, session(true));
        this.sessions.put(SEER, session(true));
        this.sessions.put(PLAYER, session(false));
    }

    private Predicate<UUID> recipients(boolean fakeLine, BroadcastAudience audience, boolean silent) {
        return NoticeRecipients.of(fakeLine, audience, silent, STAFF, this.checker);
    }

    @Test
    void friendsWhoCouldNotSeeThePlayerAreToldAndThoseWhoCouldAreNot() {
        Predicate<UUID> recipients = recipients(true, BroadcastAudience.EVERYONE, false);
        Assertions.assertTrue(recipients.test(PLAYER));
        Assertions.assertFalse(recipients.test(SEER));
    }

    @Test
    void nobodyIsToldWhenTheFakeLineIsOff() {
        Assertions.assertFalse(recipients(false, BroadcastAudience.EVERYONE, false).test(PLAYER));
    }

    @Test
    void nobodyIsToldOfASilentChange() {
        Assertions.assertFalse(recipients(true, BroadcastAudience.EVERYONE, true).test(PLAYER));
    }

    @Test
    void nobodyIsToldWhenOnlyStaffGetTheFakeLine() {
        Assertions.assertFalse(recipients(true, BroadcastAudience.STAFF_ONLY, false).test(PLAYER));
        Assertions.assertTrue(recipients(true, BroadcastAudience.PLAYERS_ONLY, false).test(PLAYER));
    }
}
