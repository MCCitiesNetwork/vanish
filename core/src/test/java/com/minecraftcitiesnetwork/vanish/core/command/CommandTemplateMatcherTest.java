package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class CommandTemplateMatcherTest {

    @Test
    void theWordInTheTargetPositionIsReturned() {
        Assertions.assertEquals(Optional.of("Steve"), CommandTemplateMatcher.target("/msg <vanished>", "/msg Steve hello"));
    }

    @Test
    void aNamespaceOnTheCommandIsIgnored() {
        Assertions.assertEquals(Optional.of("Steve"), CommandTemplateMatcher.target("/msg <vanished>", "/essentials:msg Steve hi"));
    }

    @Test
    void matchingIgnoresCase() {
        Assertions.assertEquals(Optional.of("Steve"), CommandTemplateMatcher.target("/msg <vanished>", "/MSG Steve"));
    }

    @Test
    void aCommandWithNoArgumentsDoesNotMatch() {
        Assertions.assertEquals(Optional.empty(), CommandTemplateMatcher.target("/msg <vanished>", "/msg"));
    }

    @Test
    void aLongerCommandNameDoesNotMatch() {
        Assertions.assertEquals(Optional.empty(), CommandTemplateMatcher.target("/msg <vanished>", "/msgs Steve"));
    }

    @Test
    void aMultiWordTemplateMatchesEveryWordBeforeTheTarget() {
        Assertions.assertEquals(Optional.of("Steve"), CommandTemplateMatcher.target("/mail send <vanished>", "/mail send Steve hi"));
        Assertions.assertEquals(Optional.empty(), CommandTemplateMatcher.target("/mail send <vanished>", "/mail read Steve"));
    }

    @Test
    void aTemplateWithoutTheTargetNeverMatches() {
        Assertions.assertEquals(Optional.empty(), CommandTemplateMatcher.target("/msg", "/msg Steve"));
    }
}
