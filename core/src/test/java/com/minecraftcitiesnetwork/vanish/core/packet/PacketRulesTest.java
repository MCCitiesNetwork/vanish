package com.minecraftcitiesnetwork.vanish.core.packet;

import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PacketRulesTest {

    @Test
    void aPointWithinTheRadiusIsNear() {
        Position sound = new Position("world", 10, 64, 10);
        Assertions.assertTrue(PacketRules.nearAny(sound, List.of(new Position("world", 11, 64, 10)), 2));
        Assertions.assertFalse(PacketRules.nearAny(sound, List.of(new Position("world", 12, 64, 10)), 2));
    }

    @Test
    void anotherWorldIsNeverNear() {
        Position sound = new Position("world", 10, 64, 10);
        Assertions.assertFalse(PacketRules.nearAny(sound, List.of(new Position("world_nether", 10, 64, 10)), 2));
    }
}
