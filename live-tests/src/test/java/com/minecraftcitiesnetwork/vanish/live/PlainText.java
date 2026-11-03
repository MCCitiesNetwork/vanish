package com.minecraftcitiesnetwork.vanish.live;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import org.jetbrains.annotations.NotNull;

/**
 * Flattens a chat component to text. Text components give their content; translatable ones (vanilla's
 * join and leave lines) give their key, so a test can check for {@code multiplayer.player.joined}.
 */
final class PlainText {

    private PlainText() {
    }

    static @NotNull String of(@NotNull Component component) {
        StringBuilder text = new StringBuilder();
        append(component, text);
        return text.toString();
    }

    private static void append(@NotNull Component component, @NotNull StringBuilder text) {
        if (component instanceof TextComponent textComponent) {
            text.append(textComponent.content());
        } else if (component instanceof TranslatableComponent translatable) {
            text.append(translatable.key());
            for (TranslationArgument argument : translatable.arguments()) {
                text.append(' ');
                append(argument.asComponent(), text);
            }
        }
        for (Component child : component.children()) {
            append(child, text);
        }
    }
}
