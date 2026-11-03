package com.minecraftcitiesnetwork.vanish.adapter.openinv;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SilentContainerLedgerTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void turnsOnOnlyWhatWasOffAndTurnsOffOnlyWhatItTurnedOn() {
        SilentContainerLedger ledger = new SilentContainerLedger();
        Assertions.assertTrue(ledger.turnOn(ALEX, false));
        Assertions.assertTrue(ledger.turnOff(ALEX));
        Assertions.assertFalse(ledger.turnOff(ALEX), "already turned off");
    }

    @Test
    void aStatusThePlayerAlreadyHadIsLeftAlone() {
        SilentContainerLedger ledger = new SilentContainerLedger();
        Assertions.assertFalse(ledger.turnOn(ALEX, true));
        Assertions.assertFalse(ledger.turnOff(ALEX));
    }

    @Test
    void turningOnTwiceIsRememberedOnce() {
        SilentContainerLedger ledger = new SilentContainerLedger();
        Assertions.assertTrue(ledger.turnOn(ALEX, false));
        // Now on because the ledger turned it on; that must not count as the player's own choice.
        Assertions.assertFalse(ledger.turnOn(ALEX, true));
        Assertions.assertTrue(ledger.turnOff(ALEX));
    }

    @Test
    void everyStatusStillHeldCanBeReleasedAtShutdown() {
        SilentContainerLedger ledger = new SilentContainerLedger();
        ledger.turnOn(ALEX, false);
        Assertions.assertEquals(Set.of(ALEX), ledger.releaseAll());
        Assertions.assertEquals(Set.of(), ledger.releaseAll());
    }
}
