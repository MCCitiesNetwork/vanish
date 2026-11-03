package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class StateChangeCommandTest {

    @Test
    void thePlayerSlotIsReplaced() {
        Assertions.assertEquals(Optional.of(new StateChangeCommand(false, "say Alex hid")), StateChangeCommand.parse("say <player> hid", "Alex"));
    }

    @Test
    void aPPrefixRunsAsThePlayer() {
        Assertions.assertEquals(Optional.of(new StateChangeCommand(true, "spawn")), StateChangeCommand.parse("[P] spawn", "Alex"));
    }

    @Test
    void aLeadingSpaceAndSlashAreStripped() {
        Assertions.assertEquals(Optional.of(new StateChangeCommand(false, "say hi")), StateChangeCommand.parse("  /say hi", "Alex"));
        Assertions.assertEquals(Optional.of(new StateChangeCommand(true, "spawn")), StateChangeCommand.parse("[P] /spawn", "Alex"));
    }

    @Test
    void anEmptyEntryIsInvalid() {
        Assertions.assertEquals(Optional.empty(), StateChangeCommand.parse("  ", "Alex"));
        Assertions.assertEquals(Optional.empty(), StateChangeCommand.parse("[P] /", "Alex"));
    }
}
