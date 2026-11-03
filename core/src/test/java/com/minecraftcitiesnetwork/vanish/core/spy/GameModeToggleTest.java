package com.minecraftcitiesnetwork.vanish.core.spy;

import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class GameModeToggleTest {

    @Test
    void anyModeSwitchesToSpectatorAndIsRemembered() {
        Assertions.assertEquals(Optional.of(new GameModeToggle.Switch("SPECTATOR", "CREATIVE")),
                GameModeToggle.next("CREATIVE", null));
    }

    @Test
    void spectatorSwitchesBackToTheRememberedMode() {
        Assertions.assertEquals(Optional.of(new GameModeToggle.Switch("CREATIVE", null)),
                GameModeToggle.next("SPECTATOR", "CREATIVE"));
    }

    @Test
    void spectatorWithNothingRememberedDoesNothing() {
        Assertions.assertEquals(Optional.empty(), GameModeToggle.next("SPECTATOR", null));
    }
}
