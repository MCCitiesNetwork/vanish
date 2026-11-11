package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ToggleRepliesTest {

    @Test
    void theServiceAlreadyToldThePlayerAboutTheirOwnChange() {
        Assertions.assertTrue(ToggleReplies.self(new VanishChange.Changed(), true).isEmpty());
        Assertions.assertTrue(ToggleReplies.self(new VanishChange.StorageFailed(), true).isEmpty());
        Assertions.assertTrue(ToggleReplies.self(new VanishChange.Cancelled(), false).isEmpty());
    }

    @Test
    void aSelfChangeToTheCurrentStateSaysSo() {
        Assertions.assertEquals(Optional.of(MessageKeys.VANISH_ALREADY_VANISHED), ToggleReplies.self(new VanishChange.AlreadyInState(), true));
        Assertions.assertEquals(Optional.of(MessageKeys.VANISH_NOT_VANISHED), ToggleReplies.self(new VanishChange.AlreadyInState(), false));
    }

    @Test
    void theActorIsToldTheOutcomeForAnotherPlayer() {
        Assertions.assertEquals(Optional.of(MessageKeys.VANISH_OTHER_ON), ToggleReplies.actor(new VanishChange.Changed(), true));
        Assertions.assertEquals(Optional.of(MessageKeys.VANISH_OTHER_OFF), ToggleReplies.actor(new VanishChange.Changed(), false));
        Assertions.assertEquals(Optional.of(MessageKeys.VANISH_ALREADY_INVISIBLE), ToggleReplies.actor(new VanishChange.AlreadyInState(), true));
        Assertions.assertEquals(Optional.of(MessageKeys.VANISH_ALREADY_VISIBLE), ToggleReplies.actor(new VanishChange.AlreadyInState(), false));
        Assertions.assertEquals(Optional.of(MessageKeys.COMMON_STORAGE_ERROR), ToggleReplies.actor(new VanishChange.StorageFailed(), true));
        Assertions.assertTrue(ToggleReplies.actor(new VanishChange.Cancelled(), true).isEmpty());
    }
}
