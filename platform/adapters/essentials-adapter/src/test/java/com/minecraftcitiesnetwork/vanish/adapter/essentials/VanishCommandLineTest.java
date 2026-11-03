package com.minecraftcitiesnetwork.vanish.adapter.essentials;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VanishCommandLineTest {

    @Test
    void theVanishCommandAndItsAliasAreRecognised() {
        Assertions.assertTrue(VanishCommandLine.isVanishCommand("/vanish"));
        Assertions.assertTrue(VanishCommandLine.isVanishCommand("/v on"));
        Assertions.assertTrue(VanishCommandLine.isVanishCommand("/VANISH"));
        Assertions.assertTrue(VanishCommandLine.isVanishCommand("/vanish:vanish off"));
    }

    @Test
    void otherCommandsAreNot() {
        Assertions.assertFalse(VanishCommandLine.isVanishCommand("/vanishing"));
        Assertions.assertFalse(VanishCommandLine.isVanishCommand("/essentials:vanish"));
        Assertions.assertFalse(VanishCommandLine.isVanishCommand("/msg v hi"));
        Assertions.assertFalse(VanishCommandLine.isVanishCommand(""));
    }
}
