package com.minecraftcitiesnetwork.vanish.adapter.vault;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.milkbowl.vault.chat.Chat;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The only class that names Vault types. */
final class VaultBinding {

    private static final String OWNER = "vault-adapter";

    private VaultBinding() {
    }

    /** @return an action that undoes the registration, or null if no Vault chat provider is installed */
    static @Nullable Runnable register(@NotNull VanishPlugin plugin) {
        RegisteredServiceProvider<Chat> registration = plugin.getServer().getServicesManager().getRegistration(Chat.class);
        if (registration == null) {
            plugin.getLogger().info("Vault has no chat provider; vault-adapter does nothing.");
            return null;
        }
        Chat chat = registration.getProvider();
        plugin.messageTags().register(OWNER, subject -> TagResolver.resolver(
                MessageContainer.markup("vault_group", LegacyText.component(chat.getPrimaryGroup(subject))),
                MessageContainer.markup("vault_prefix", LegacyText.component(chat.getPlayerPrefix(subject))),
                MessageContainer.markup("vault_suffix", LegacyText.component(chat.getPlayerSuffix(subject)))));
        return () -> plugin.messageTags().unregister(OWNER);
    }
}
