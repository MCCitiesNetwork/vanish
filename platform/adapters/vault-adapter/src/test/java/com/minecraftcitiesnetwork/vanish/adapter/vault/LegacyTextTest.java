package com.minecraftcitiesnetwork.vanish.adapter.vault;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class LegacyTextTest {

    @Test
    void legacyColourCodesBecomeComponents() {
        Component prefix = LegacyText.component("§c[Admin] ");
        Assertions.assertEquals("[Admin] ", PlainTextComponentSerializer.plainText().serialize(prefix));
        Assertions.assertEquals(NamedTextColor.RED, prefix.color() != null ? prefix.color() : prefix.children().getFirst().color());
    }

    @Test
    void ampersandCodesAreUnderstoodToo() {
        Assertions.assertEquals("[Mod]", PlainTextComponentSerializer.plainText().serialize(LegacyText.component("&9[Mod]")));
    }

    @Test
    void anAmpersandThatIsNotACodeStays() {
        Assertions.assertEquals("R & D", PlainTextComponentSerializer.plainText().serialize(LegacyText.component("R & D")));
    }

    @Test
    void aMissingValueIsEmpty() {
        Assertions.assertEquals(Component.empty(), LegacyText.component(null));
    }

    @Test
    void miniMessageInAValueIsNotParsed() {
        Assertions.assertEquals("<click:run_command:/op me>x", PlainTextComponentSerializer.plainText()
                .serialize(LegacyText.component("<click:run_command:/op me>x")));
    }
}
