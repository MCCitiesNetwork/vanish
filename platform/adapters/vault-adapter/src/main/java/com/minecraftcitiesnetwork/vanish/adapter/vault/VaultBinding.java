package com.minecraftcitiesnetwork.vanish.adapter.vault;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.milkbowl.vault.chat.Chat;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;

/** The only class that names Vault types. */
final class VaultBinding {

    private static final String OWNER = "vault-adapter";

    private VaultBinding() {
    }

    /**
     * The chat provider is looked up for every message, not once: a permissions plugin may register it
     * after Vanish enables, or be swapped while the server runs. Without one, the tags are empty.
     *
     * @return an action that undoes the registration
     */
    static @NotNull Runnable register(@NotNull VanishPlugin plugin) {
        plugin.messageTags().register(OWNER, subject -> {
            RegisteredServiceProvider<Chat> registration = plugin.getServer().getServicesManager().getRegistration(Chat.class);
            if (registration == null) {
                return TagResolver.resolver(
                        MessageContainer.value("vault_group", ""),
                        MessageContainer.value("vault_prefix", ""),
                        MessageContainer.value("vault_suffix", ""));
            }
            Chat chat = registration.getProvider();
            return TagResolver.resolver(
                    MessageContainer.markup("vault_group", LegacyText.component(chat.getPrimaryGroup(subject))),
                    MessageContainer.markup("vault_prefix", LegacyText.component(chat.getPlayerPrefix(subject))),
                    MessageContainer.markup("vault_suffix", LegacyText.component(chat.getPlayerSuffix(subject))));
        });
        return () -> plugin.messageTags().unregister(OWNER);
    }
}
