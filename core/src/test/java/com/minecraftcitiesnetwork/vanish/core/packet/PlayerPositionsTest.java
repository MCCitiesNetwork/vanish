package com.minecraftcitiesnetwork.vanish.core.packet;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PlayerPositionsTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void aPositionIsStoredReplacedAndRemoved() {
        PlayerPositions positions = new PlayerPositions();
        positions.update(ALEX, new Position("world", 1, 2, 3));
        positions.update(ALEX, new Position("world", 4, 5, 6));
        Assertions.assertEquals(Optional.of(new Position("world", 4, 5, 6)), positions.of(ALEX));
        positions.remove(ALEX);
        Assertions.assertTrue(positions.of(ALEX).isEmpty());
    }

    @Test
    void distanceIsInfiniteAcrossWorlds() {
        Assertions.assertEquals(Double.POSITIVE_INFINITY,
                new Position("world", 0, 0, 0).distanceSquared(new Position("world_nether", 0, 0, 0)));
        Assertions.assertEquals(3, new Position("world", 0, 0, 0).distanceSquared(new Position("world", 1, 1, 1)));
    }
}
