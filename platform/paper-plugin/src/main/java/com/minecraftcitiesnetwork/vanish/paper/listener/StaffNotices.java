package com.minecraftcitiesnetwork.vanish.paper.listener;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageTags;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Tells everyone who can see a vanished player about them, with the tags for that player. */
final class StaffNotices {

    private StaffNotices() {
    }

    static void send(@NotNull Player subject, @NotNull String key, @NotNull VisibilityChecker checker,
                     @NotNull MessageContainer messages, @NotNull MessageTags tags) {
        for (Player viewer : subject.getServer().getOnlinePlayers()) {
            if (!viewer.equals(subject) && checker.canSee(viewer.getUniqueId(), subject.getUniqueId())) {
                viewer.sendMessage(messages.messageFor(key, tags.forSubject(subject)));
            }
        }
    }
}
