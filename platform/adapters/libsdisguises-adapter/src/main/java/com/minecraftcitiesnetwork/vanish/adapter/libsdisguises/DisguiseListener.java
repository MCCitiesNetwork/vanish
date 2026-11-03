package com.minecraftcitiesnetwork.vanish.adapter.libsdisguises;

import com.minecraftcitiesnetwork.vanish.api.event.PlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import me.libraryaddict.disguise.DisguiseAPI;
import me.libraryaddict.disguise.events.DisguiseEvent;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** A disguise would show a vanished player to everyone, so a player is either disguised or vanished. */
final class DisguiseListener implements Listener {

    private final VanishPlugin plugin;

    DisguiseListener(@NotNull VanishPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDisguise(@NotNull DisguiseEvent event) {
        if (!(event.getEntity() instanceof Player player) || !this.plugin.vanishedPlayers().isVanished(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        CommandSender told = event.getCommandSender() != null ? event.getCommandSender() : player;
        told.sendMessage(this.plugin.messages().messageFor(MessageKeys.INTEGRATION_DISGUISE_DENIED_VANISHED,
                this.plugin.messageTags().forSubject(player)));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHide(@NotNull PlayerHideEvent event) {
        Player player = event.getPlayer();
        if (!DisguiseAPI.isDisguised(player)) {
            return;
        }
        event.setCancelled(true);
        player.sendMessage(this.plugin.messages().messageFor(MessageKeys.INTEGRATION_VANISH_DENIED_DISGUISED,
                this.plugin.messageTags().forSubject(player)));
    }
}
