package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.PlayerSource;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

/** {@code /vanish pickups}: whether the player picks up items while vanished. */
public record PickupsCommand(@NotNull VanishPlugin plugin) {

    public void register(@NotNull PaperCommandManager<Source> manager, Command.@NotNull Builder<Source> root) {
        manager.command(root.literal("pickups").permission(Permissions.COMMAND_PICKUPS)
                .senderType(PlayerSource.class)
                .handler(context -> run(context.sender().source())));
    }

    private void run(@NotNull Player player) {
        UUID id = player.getUniqueId();
        Optional<Session> session = this.plugin.sessions().get(id);
        if (session.isEmpty()) {
            return;
        }
        boolean next = !session.get().itemPickups();
        this.plugin.sessions().update(id, current -> current.withItemPickups(next));
        this.plugin.stateStore().saveItemPickups(id, next, this.plugin.vanishedPlayers().isVanished(id))
                .whenCompleteAsync((ignored, failure) -> {
                    if (failure != null) {
                        this.plugin.getLogger().log(Level.SEVERE, "Could not save " + player.getName() + "'s pickup setting.", failure);
                        this.plugin.sessions().update(id, current -> current.withItemPickups(!next));
                        player.sendMessage(this.plugin.messages().messageFor(MessageKeys.COMMON_STORAGE_ERROR));
                        return;
                    }
                    player.sendMessage(this.plugin.messages().messageFor(next ? MessageKeys.PICKUPS_ENABLED : MessageKeys.PICKUPS_DISABLED));
                }, this.plugin.mainThreadExecutor());
    }
}
