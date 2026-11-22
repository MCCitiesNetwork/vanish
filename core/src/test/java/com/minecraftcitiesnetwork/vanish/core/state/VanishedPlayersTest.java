package com.minecraftcitiesnetwork.vanish.core.state;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VanishedPlayersTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SAM = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Test
    void theSavedSetIsLoadedWhole() {
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(SAM, true);
        players.replaceAll(List.of(ALEX));
        Assertions.assertEquals(Set.of(ALEX), players.all());
    }

    @Test
    void vanishingAndReappearingUpdateTheSet() {
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(ALEX, true);
        Assertions.assertTrue(players.isVanished(ALEX));
        players.setVanished(ALEX, false);
        Assertions.assertFalse(players.isVanished(ALEX));
    }

    @Test
    void onlyOnlineVanishedPlayersAreCountedAsOnline() {
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(ALEX, true);
        players.setVanished(SAM, true);
        players.markOnline(ALEX);
        Assertions.assertEquals(Set.of(ALEX), players.onlineVanished());
        players.markOffline(ALEX);
        Assertions.assertEquals(Set.of(), players.onlineVanished());
    }

    @Test
    void returnedSetsCannotChangeTheState() {
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(ALEX, true);
        Assertions.assertThrows(UnsupportedOperationException.class, () -> players.all().add(SAM));
    }

    @Test
    void anyOnlineVanishedNeedsAPlayerWhoIsBoth() {
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(ALEX, true);
        Assertions.assertFalse(players.anyOnlineVanished());
        players.markOnline(SAM);
        Assertions.assertFalse(players.anyOnlineVanished());
        players.markOnline(ALEX);
        Assertions.assertTrue(players.anyOnlineVanished());
    }

    @Test
    void aPlayerWhoQuitsVanishedIsRememberedAfterTheyReappear() {
        UUID player = UUID.randomUUID();
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(player, true);
        players.markQuitting(player);
        players.setVanished(player, false);
        Assertions.assertTrue(players.quitWhileVanished(player));

        players.forgetQuit(player);
        Assertions.assertFalse(players.quitWhileVanished(player));
    }

    @Test
    void aVisiblePlayerWhoQuitsIsNotRemembered() {
        UUID player = UUID.randomUUID();
        VanishedPlayers players = new VanishedPlayers();
        players.markQuitting(player);
        Assertions.assertFalse(players.quitWhileVanished(player));
    }

    /** A second login can join before the first connection's quit is cleaned up. */
    @Test
    void joiningAgainForgetsTheQuit() {
        UUID player = UUID.randomUUID();
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(player, true);
        players.markQuitting(player);
        players.setVanished(player, false);

        players.markOnline(player);
        Assertions.assertFalse(players.quitWhileVanished(player));
    }
}
