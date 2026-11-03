package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.command.CommandListRule;
import com.minecraftcitiesnetwork.vanish.core.command.CommandTemplateMatcher;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.command.VanishCommands;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.CommandRestrictionSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.jetbrains.annotations.NotNull;

/** The vanished command list, and custom replies when someone targets a vanished player in a command. */
public final class CommandListener implements Listener {

    private static final Set<String> OWN_LABELS = Set.of(VanishCommands.ROOT, VanishCommands.ROOT_ALIAS, VanishCommands.LIST_SHORTCUT);

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final VisibilityChecker checker;
    private final MessageContainer messages;
    private final Server server;

    public CommandListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                           @NotNull VisibilityChecker checker, @NotNull MessageContainer messages, @NotNull Server server) {
        this.settings = settings;
        this.vanished = vanished;
        this.checker = checker;
        this.messages = messages;
        this.server = server;
    }

    @EventHandler(ignoreCancelled = true)
    public void onRestrictedCommand(@NotNull PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        CommandRestrictionSettings commands = this.settings.get().restrictions().commands();
        if (this.vanished.isVanished(player.getUniqueId()) && !player.hasPermission(Permissions.COMMANDS_BYPASS)
                && CommandListRule.isBlocked(event.getMessage(), commands.list(), commands.useAsWhitelist(), OWN_LABELS)) {
            event.setCancelled(true);
            player.sendMessage(this.messages.messageFor(MessageKeys.RESTRICTION_COMMAND_ACCESS_DENIED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommandTargetingVanished(@NotNull PlayerCommandPreprocessEvent event) {
        Player sender = event.getPlayer();
        for (Map.Entry<String, String> template : this.settings.get().invisibility().customCommandMessages().entrySet()) {
            Optional<String> name = CommandTemplateMatcher.target(template.getKey(), event.getMessage());
            if (name.isEmpty()) {
                continue;
            }
            Player target = this.server.getPlayerExact(name.get());
            if (target != null && this.vanished.isVanished(target.getUniqueId())
                    && !this.checker.canSee(sender.getUniqueId(), target.getUniqueId())) {
                event.setCancelled(true);
                // The reply comes from settings.yml, so names go in as plain values, never as markup.
                sender.sendMessage(MiniMessage.miniMessage().deserialize(template.getValue(),
                        MessageContainer.value("player", sender.getName()), MessageContainer.value("vanished", name.get())));
            }
            return;
        }
    }
}
