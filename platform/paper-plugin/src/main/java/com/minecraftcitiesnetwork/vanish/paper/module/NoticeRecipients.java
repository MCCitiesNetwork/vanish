package com.minecraftcitiesnetwork.vanish.paper.module;

import com.minecraftcitiesnetwork.vanish.core.broadcast.BroadcastRule;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import java.util.UUID;
import java.util.function.Predicate;
import org.jetbrains.annotations.NotNull;

/**
 * Who gets a partner plugin's own "has left" or "has joined" notice, such as Friends' or Families',
 * when a player vanishes or reappears: those who get Vanish's fake leave or join line and could not
 * see the player while vanished. To anyone who could, the player never left.
 */
public final class NoticeRecipients {

    private NoticeRecipients() {
    }

    /**
     * @param fakeLine  whether Vanish's fake line for this change is turned on
     * @param silent    whether the change was made silently
     * @param staffOnly whether only staff get the fake line
     */
    public static @NotNull Predicate<UUID> of(boolean fakeLine, boolean silent, boolean staffOnly, @NotNull UUID subject,
                                       @NotNull VisibilityChecker checker) {
        if (!fakeLine || !BroadcastRule.reachesOrdinaryPlayers(silent, staffOnly)) {
            return viewer -> false;
        }
        return viewer -> !checker.wouldSee(viewer, subject);
    }
}
