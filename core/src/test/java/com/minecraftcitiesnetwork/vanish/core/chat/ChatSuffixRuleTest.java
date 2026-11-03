package com.minecraftcitiesnetwork.vanish.core.chat;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ChatSuffixRuleTest {

    @Test
    void offAndBlankSettingsAllowEverything() {
        Assertions.assertInstanceOf(ChatSuffixRule.Off.class, ChatSuffixRule.fromSetting("off"));
        Assertions.assertInstanceOf(ChatSuffixRule.Off.class, ChatSuffixRule.fromSetting("OFF"));
        Assertions.assertInstanceOf(ChatSuffixRule.Off.class, ChatSuffixRule.fromSetting(""));
    }

    @Test
    void denyBlocksEveryMessage() {
        ChatSuffixRule rule = ChatSuffixRule.fromSetting("deny");
        Assertions.assertInstanceOf(ChatDecision.Denied.class, rule.decide("hello"));
    }

    @Test
    void anyOtherSettingIsTheSuffix() {
        Assertions.assertEquals(new ChatSuffixRule.RequireSuffix("/"), ChatSuffixRule.fromSetting("/"));
    }

    @Test
    void aMessageWithoutTheSuffixIsHeldBack() {
        ChatSuffixRule rule = ChatSuffixRule.fromSetting("/");
        Assertions.assertEquals(new ChatDecision.MissingSuffix("/"), rule.decide("hello"));
    }

    @Test
    void aMessageWithTheSuffixIsSentWithoutIt() {
        ChatSuffixRule rule = ChatSuffixRule.fromSetting("/");
        Assertions.assertEquals(new ChatDecision.Send("hello"), rule.decide("hello/"));
    }

    @Test
    void aSuffixLongerThanOneCharacterIsTrimmedWhole() {
        ChatSuffixRule rule = ChatSuffixRule.fromSetting("!!");
        Assertions.assertEquals(new ChatDecision.Send("hello"), rule.decide("hello!!"));
    }

    @Test
    void aMessageThatIsOnlyTheSuffixIsHeldBack() {
        ChatSuffixRule rule = ChatSuffixRule.fromSetting("/");
        Assertions.assertEquals(new ChatDecision.MissingSuffix("/"), rule.decide("/"));
    }

    @Test
    void offSendsTheMessageUnchanged() {
        Assertions.assertEquals(new ChatDecision.Send("hello/"), ChatSuffixRule.fromSetting("off").decide("hello/"));
    }
}
