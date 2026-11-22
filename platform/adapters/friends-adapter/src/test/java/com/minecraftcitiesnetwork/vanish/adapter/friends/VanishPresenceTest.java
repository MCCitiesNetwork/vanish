package com.minecraftcitiesnetwork.vanish.adapter.friends;

import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityPolicy;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VanishPresenceTest {

    private static final UUID STAFF = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SEER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private final VanishedPlayers vanished = new VanishedPlayers();
    private final Sessions sessions = new Sessions();
    private final VisibilityChecker checker = new VisibilityChecker(this.vanished, this.sessions,
            () -> new VisibilityPolicy(false, true));
    private final VanishPresence presence = new VanishPresence(this.vanished, this.checker);

    private static Session session(boolean holdsSee) {
        return new Session(new PlayerAccess(true, 1, new ViewerAccess(holdsSee, 1)), false);
    }

    @BeforeEach
    void everyoneIsOnline() {
        this.sessions.put(STAFF, session(true));
        this.sessions.put(SEER, session(true));
        this.sessions.put(PLAYER, session(false));
    }

    @Test
    void aVisiblePlayerIsNotHidden() {
        Assertions.assertFalse(this.presence.isHidden(STAFF));
        Assertions.assertTrue(this.presence.canSee(PLAYER, STAFF));
    }

    @Test
    void aVanishedPlayerIsHiddenFromThoseWhoCannotSeeThem() {
        this.vanished.setVanished(STAFF, true);
        Assertions.assertTrue(this.presence.isHidden(STAFF));
        Assertions.assertFalse(this.presence.canSee(PLAYER, STAFF));
        Assertions.assertTrue(this.presence.canSee(SEER, STAFF));
        Assertions.assertTrue(this.presence.canSee(STAFF, PLAYER));
    }

    @Test
    void aPlayerWhoReappearsWhileQuittingStaysHiddenUntilTheyConnectAgain() {
        this.vanished.setVanished(STAFF, true);
        this.presence.leaving(STAFF);
        // What reappear-on-quit does, before Friends handles the quit.
        this.vanished.setVanished(STAFF, false);

        Assertions.assertTrue(this.presence.isLeaving(STAFF));
        Assertions.assertTrue(this.presence.isHidden(STAFF));
        Assertions.assertFalse(this.presence.canSee(PLAYER, STAFF));
        Assertions.assertTrue(this.presence.canSee(SEER, STAFF));

        this.presence.connecting(STAFF);
        Assertions.assertFalse(this.presence.isLeaving(STAFF));
        Assertions.assertFalse(this.presence.isHidden(STAFF));
        Assertions.assertTrue(this.presence.canSee(PLAYER, STAFF));
    }

    @Test
    void aVisiblePlayerWhoQuitsIsNotRemembered() {
        this.presence.leaving(PLAYER);
        Assertions.assertFalse(this.presence.isLeaving(PLAYER));
        Assertions.assertFalse(this.presence.isHidden(PLAYER));
    }
}
