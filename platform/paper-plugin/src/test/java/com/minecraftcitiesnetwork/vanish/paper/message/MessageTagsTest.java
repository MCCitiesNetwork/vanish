package com.minecraftcitiesnetwork.vanish.paper.message;

import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class MessageTagsTest {

    private static final SubjectStats STATS = new SubjectStats("Alex", 120, 19.97, 0.5, 20, 3, 4);

    private static Component render(String text) {
        return MiniMessage.miniMessage().deserialize(text, MessageTags.builtIn(STATS));
    }

    @Test
    void everyBuiltInTagIsFilled() {
        Assertions.assertEquals("Alex 120 20.0 0.5 20.0 3 4", PlainTextComponentSerializer.plainText()
                .serialize(render("<player> <plain_ping> <plain_tps> <health> <max_health> <use_level> <see_level>")));
    }

    @Test
    void pingAndTpsAreColoured() {
        Assertions.assertEquals(NamedTextColor.GREEN, findColour(render("<ping>"), "120"));
        Assertions.assertEquals(NamedTextColor.DARK_GREEN, findColour(render("<tps>"), "20.0"));
    }

    @Test
    void healthBelowOneIsRed() {
        Assertions.assertEquals(NamedTextColor.RED, findColour(render("<health>"), "0.5"));
    }

    @Test
    void providersCanBeRegisteredAndRemoved() {
        MessageTags tags = new MessageTags(new Sessions(), () -> 20,
                Logger.getLogger(MessageTagsTest.class.getName()));
        tags.register("vault-adapter", player -> TagResolver.empty());
        Assertions.assertEquals(1, tags.providerCount());
        tags.unregister("vault-adapter");
        Assertions.assertEquals(0, tags.providerCount());
    }

    @Test
    void aModuleTagThatThrowsWhileParsingShowsNothingAndIsLoggedOnce() {
        Logger logger = Logger.getLogger(MessageTagsTest.class.getName());
        TagResolver broken = TagResolver.resolver("broken", (arguments, context) -> {
            throw new IllegalStateException("the partner plugin failed");
        });
        Set<String> failed = ConcurrentHashMap.newKeySet();
        TagResolver guarded = MessageTags.guarded("broken-adapter", broken, logger, failed);
        String text = PlainTextComponentSerializer.plainText()
                .serialize(MiniMessage.miniMessage().deserialize("before <broken> after", guarded));
        // Unguarded, MiniMessage would show the raw "<broken>" and log nothing.
        Assertions.assertEquals("before  after", text);
        Assertions.assertEquals(Set.of("broken-adapter"), failed);
    }

    private static NamedTextColor findColour(Component component, String text) {
        if (component instanceof TextComponent textComponent && textComponent.content().equals(text)) {
            return (NamedTextColor) component.color();
        }
        for (Component child : component.children()) {
            NamedTextColor found = findColour(child, text);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
