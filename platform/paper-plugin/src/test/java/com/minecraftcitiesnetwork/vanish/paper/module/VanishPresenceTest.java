package com.minecraftcitiesnetwork.vanish.paper.module;

import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VanishPresenceTest {

    private final VanishedPlayers vanished = new VanishedPlayers();
    private final VanishPresence presence = new VanishPresence(this.vanished, Viewers.checker(this.vanished));

    @Test
    void aVisiblePlayerIsNotHidden() {
        Assertions.assertFalse(this.presence.isHidden(Viewers.STAFF));
        Assertions.assertTrue(this.presence.canSee(Viewers.PLAYER, Viewers.STAFF));
    }

    @Test
    void aVanishedPlayerIsHiddenFromThoseWhoCannotSeeThem() {
        this.vanished.setVanished(Viewers.STAFF, true);
        Assertions.assertTrue(this.presence.isHidden(Viewers.STAFF));
        Assertions.assertFalse(this.presence.canSee(Viewers.PLAYER, Viewers.STAFF));
        Assertions.assertTrue(this.presence.canSee(Viewers.SEER, Viewers.STAFF));
        Assertions.assertTrue(this.presence.canSee(Viewers.STAFF, Viewers.PLAYER));
    }

    @Test
    void aPlayerWhoReappearsWhileQuittingStaysHiddenUntilTheQuitIsOver() {
        this.vanished.setVanished(Viewers.STAFF, true);
        this.vanished.markQuitting(Viewers.STAFF);
        // What reappear-on-quit does, before the partner handles the quit.
        this.vanished.setVanished(Viewers.STAFF, false);

        Assertions.assertTrue(this.presence.isHidden(Viewers.STAFF));
        Assertions.assertFalse(this.presence.canSee(Viewers.PLAYER, Viewers.STAFF));
        Assertions.assertTrue(this.presence.canSee(Viewers.SEER, Viewers.STAFF));

        this.vanished.forgetQuit(Viewers.STAFF);
        Assertions.assertFalse(this.presence.isHidden(Viewers.STAFF));
        Assertions.assertTrue(this.presence.canSee(Viewers.PLAYER, Viewers.STAFF));
    }
}
