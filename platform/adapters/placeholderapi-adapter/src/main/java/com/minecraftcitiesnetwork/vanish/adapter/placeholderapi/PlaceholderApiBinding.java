package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.jetbrains.annotations.NotNull;

/** The only class that names PlaceholderAPI types. */
final class PlaceholderApiBinding {

    private static final String OWNER = "placeholderapi-adapter";

    private PlaceholderApiBinding() {
    }

    /** @return an action that undoes everything registered here */
    static @NotNull Runnable register(@NotNull VanishPlugin plugin) {
        VanishExpansion expansion = new VanishExpansion(plugin);
        expansion.register();
        plugin.messageTags().register(OWNER, subject -> TagResolver.resolver("papi", (arguments, context) -> {
            String name = arguments.popOr("<papi> needs a placeholder name, such as <papi:player_name>").value();
            String value = PlaceholderAPI.setPlaceholders(subject, "%" + name + "%");
            // A placeholder's value may be chosen by a player, so it is never parsed as MiniMessage.
            return Tag.selfClosingInserting(LegacyComponentSerializer.legacySection().deserialize(value));
        }));
        return () -> {
            plugin.messageTags().unregister(OWNER);
            expansion.unregister();
        };
    }
}
