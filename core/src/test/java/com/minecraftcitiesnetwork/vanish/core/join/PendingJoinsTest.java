package com.minecraftcitiesnetwork.vanish.core.join;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PendingJoinsTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void takingAnEntryRemovesIt() {
        PendingJoins pending = new PendingJoins();
        pending.put(ALEX, new PendingState.Loaded(true, false));
        Assertions.assertEquals(Optional.of(new PendingState.Loaded(true, false)), pending.take(ALEX));
        Assertions.assertTrue(pending.take(ALEX).isEmpty());
    }

    @Test
    void aClosedConnectionsEntryIsDropped() {
        PendingJoins pending = new PendingJoins();
        pending.put(ALEX, new PendingState.Failed());
        pending.remove(ALEX);
        Assertions.assertTrue(pending.take(ALEX).isEmpty());
    }
}
