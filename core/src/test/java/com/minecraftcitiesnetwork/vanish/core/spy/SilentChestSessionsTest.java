package com.minecraftcitiesnetwork.vanish.core.spy;

import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SilentChestSessionsTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final SilentChestState STATE = new SilentChestState("SURVIVAL", true, false, new Position("world", 0, 64, 0));

    @Test
    void aSessionIsStartedReadAndEnded() {
        SilentChestSessions sessions = new SilentChestSessions();
        sessions.start(ALEX, STATE);
        Assertions.assertTrue(sessions.isActive(ALEX));
        Assertions.assertEquals(Optional.of("SURVIVAL"), sessions.gameModeOf(ALEX));
        Assertions.assertEquals(Set.of(ALEX), sessions.active());
        Assertions.assertEquals(Optional.of(STATE), sessions.end(ALEX));
        Assertions.assertTrue(sessions.end(ALEX).isEmpty());
        Assertions.assertTrue(sessions.gameModeOf(ALEX).isEmpty());
    }

    @Test
    void movingMoreThanHalfABlockEndsTheSession() {
        Position origin = new Position("world", 0, 64, 0);
        Assertions.assertFalse(SilentChestSessions.movedTooFar(origin, new Position("world", 0.5, 64, 0)));
        Assertions.assertTrue(SilentChestSessions.movedTooFar(origin, new Position("world", 0.51, 64, 0)));
        Assertions.assertTrue(SilentChestSessions.movedTooFar(origin, new Position("world_nether", 0, 64, 0)));
    }
}
