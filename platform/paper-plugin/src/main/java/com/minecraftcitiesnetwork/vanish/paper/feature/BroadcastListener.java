package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.broadcast.BroadcastMessage;
import com.minecraftcitiesnetwork.vanish.core.broadcast.BroadcastRule;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageTags;
import com.minecraftcitiesnetwork.vanish.paper.settings.BroadcastAudience;
import com.minecraftcitiesnetwork.vanish.paper.settings.BroadcastSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** Fake leave and join lines when a player vanishes or reappears. */
public final class BroadcastListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VisibilityChecker checker;
    private final MessageContainer messages;
    private final MessageTags tags;

    public BroadcastListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VisibilityChecker checker,
                             @NotNull MessageContainer messages, @NotNull MessageTags tags) {
        this.settings = settings;
        this.checker = checker;
        this.messages = messages;
        this.tags = tags;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVanish(@NotNull PostPlayerHideEvent event) {
        if (this.settings.get().messages().broadcast().fakeQuitOnVanish()) {
            broadcast(event.getPlayer(), event.isSilent(), MessageKeys.BROADCAST_VANISH, MessageKeys.BROADCAST_VANISH_STAFF);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        if (this.settings.get().messages().broadcast().fakeJoinOnReappear()) {
            broadcast(event.getPlayer(), event.isSilent(), MessageKeys.BROADCAST_REAPPEAR, MessageKeys.BROADCAST_REAPPEAR_STAFF);
        }
    }

    private void broadcast(@NotNull Player subject, boolean silent, @NotNull String normalKey, @NotNull String staffKey) {
        BroadcastSettings broadcast = this.settings.get().messages().broadcast();
        BroadcastAudience audience = broadcast.audienceType();
        TagResolver subjectTags = this.tags.forSubject(subject);
        for (Player viewer : subject.getServer().getOnlinePlayers()) {
            boolean isSubject = viewer.equals(subject);
            BroadcastMessage message = BroadcastRule.decide(audience == BroadcastAudience.PLAYERS_ONLY,
                    audience == BroadcastAudience.STAFF_ONLY, broadcast.staffSeparateMessage(), silent, isSubject,
                    !isSubject && this.checker.wouldSee(viewer.getUniqueId(), subject.getUniqueId()));
            String key = switch (message) {
                case NORMAL -> normalKey;
                case STAFF -> staffKey;
                case NONE -> null;
            };
            if (key != null) {
                viewer.sendMessage(this.messages.messageFor(key, subjectTags));
            }
        }
    }
}
