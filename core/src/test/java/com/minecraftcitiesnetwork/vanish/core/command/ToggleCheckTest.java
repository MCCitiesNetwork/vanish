package com.minecraftcitiesnetwork.vanish.core.command;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ToggleCheckTest {

    @Test
    void anOrdinaryTargetCanBeToggled() {
        Assertions.assertInstanceOf(ToggleAccess.Allowed.class, ToggleCheck.check(false, false, false, false, true));
    }

    @Test
    void aProtectedTargetIsRefusedToOtherPlayers() {
        Assertions.assertInstanceOf(ToggleAccess.Protected.class, ToggleCheck.check(false, false, true, false, true));
    }

    @Test
    void theConsoleIgnoresProtection() {
        Assertions.assertInstanceOf(ToggleAccess.Allowed.class, ToggleCheck.check(true, false, true, true, false));
    }

    @Test
    void aPlayerCanAlwaysToggleThemselves() {
        Assertions.assertInstanceOf(ToggleAccess.Allowed.class, ToggleCheck.check(false, true, true, true, false));
    }

    @Test
    void aTargetTheSenderCannotSeeIsHiddenWhenConfigured() {
        Assertions.assertInstanceOf(ToggleAccess.Hidden.class, ToggleCheck.check(false, false, false, true, false));
        Assertions.assertInstanceOf(ToggleAccess.Allowed.class, ToggleCheck.check(false, false, false, false, false));
    }

    @Test
    void hidingWinsOverProtectionSoAHiddenTargetIsNotRevealed() {
        Assertions.assertInstanceOf(ToggleAccess.Hidden.class, ToggleCheck.check(false, false, true, true, false));
    }
}
