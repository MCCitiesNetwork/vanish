package com.minecraftcitiesnetwork.vanish.paper.message;

import java.util.function.Function;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The host interface modules add message tags through, such as {@code <vault_prefix>}. A provider is called
 * for the message's subject player and must not block.
 */
public interface MessageTagRegistry {

    void register(@NotNull String owner, @NotNull Function<Player, TagResolver> provider);

    void unregister(@NotNull String owner);
}
