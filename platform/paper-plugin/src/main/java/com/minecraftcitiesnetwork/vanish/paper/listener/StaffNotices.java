package com.minecraftcitiesnetwork.vanish.paper.listener;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Tells everyone who can see a vanished player about them, using a message with a {@code <player>} slot. */
final class StaffNotices {

    private StaffNotices() {
    }

    static void send(@NotNull Player subject, @NotNull String key, @NotNull VisibilityChecker checker,
                     @NotNull MessageContainer messages) {
        for (Player viewer : subject.getServer().getOnlinePlayers()) {
            if (!viewer.equals(subject) && checker.canSee(viewer.getUniqueId(), subject.getUniqueId())) {
                viewer.sendMessage(messages.messageFor(key, MessageContainer.value("player", subject.getName())));
            }
        }
    }
}
