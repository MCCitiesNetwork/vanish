package com.minecraftcitiesnetwork.vanish.core.suggestion;

import java.util.List;
import java.util.regex.PatternSyntaxException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class BufferWhitelistTest {

    @Test
    void aMatchingBufferIsWhitelisted() {
        Assertions.assertTrue(BufferWhitelist.of(List.of("/plot visit .*")).matches("/plot visit Al"));
    }

    @Test
    void theWholeBufferMustMatch() {
        Assertions.assertFalse(BufferWhitelist.of(List.of("/plot")).matches("/plot visit Al"));
    }

    @Test
    void anEmptyListMatchesNothing() {
        Assertions.assertFalse(BufferWhitelist.of(List.of()).matches("/msg "));
    }

    @Test
    void anInvalidRegexFailsWhenTheListIsBuilt() {
        Assertions.assertThrows(PatternSyntaxException.class, () -> BufferWhitelist.of(List.of("/plot (")));
    }
}
