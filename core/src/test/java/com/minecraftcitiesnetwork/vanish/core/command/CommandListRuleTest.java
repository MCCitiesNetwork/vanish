package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class CommandListRuleTest {

    private static final Set<String> OWN = Set.of("vanish", "v", "vlist");

    @Test
    void anEmptyListBlocksNothing() {
        Assertions.assertFalse(CommandListRule.isBlocked("/home", List.of(), false, OWN));
        Assertions.assertFalse(CommandListRule.isBlocked("/home", List.of(), true, OWN));
    }

    @Test
    void aBlacklistBlocksListedCommands() {
        Assertions.assertTrue(CommandListRule.isBlocked("/home bed", List.of("home"), false, OWN));
        Assertions.assertFalse(CommandListRule.isBlocked("/spawn", List.of("home"), false, OWN));
    }

    @Test
    void aWhitelistAllowsOnlyListedCommands() {
        Assertions.assertFalse(CommandListRule.isBlocked("/home", List.of("home"), true, OWN));
        Assertions.assertTrue(CommandListRule.isBlocked("/spawn", List.of("home"), true, OWN));
    }

    @Test
    void aWhitelistAlwaysAllowsThePluginsOwnCommands() {
        Assertions.assertFalse(CommandListRule.isBlocked("/v", List.of("home"), true, OWN));
    }

    @Test
    void theNamespaceAndCaseAreIgnored() {
        Assertions.assertTrue(CommandListRule.isBlocked("/Essentials:HOME", List.of("home"), false, OWN));
        Assertions.assertTrue(CommandListRule.isBlocked("/home", List.of("HOME"), false, OWN));
    }

    @Test
    void anAliasNotOnTheListIsNotResolved() {
        Assertions.assertFalse(CommandListRule.isBlocked("/h", List.of("home"), false, OWN));
    }
}
