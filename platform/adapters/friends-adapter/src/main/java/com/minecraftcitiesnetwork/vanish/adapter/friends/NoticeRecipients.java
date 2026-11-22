package com.minecraftcitiesnetwork.vanish.adapter.friends;

import com.minecraftcitiesnetwork.vanish.core.broadcast.BroadcastRule;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import java.util.UUID;
import java.util.function.Predicate;
import org.jetbrains.annotations.NotNull;

/**
 * Which friends get Friends' "is now offline" or "is now online" notice when a player vanishes or
 * reappears: those who get Vanish's fake leave or join line and could not see the player while
 * vanished. To a friend who could, the player never left.
 */
final class NoticeRecipients {

    private NoticeRecipients() {
    }

    /**
     * @param fakeLine  whether Vanish's fake line for this change is turned on
     * @param staffOnly whether only staff get the fake line
     * @param silent    whether the change was made silently
     */
    static @NotNull Predicate<UUID> of(boolean fakeLine, boolean staffOnly, boolean silent, @NotNull UUID subject,
                                       @NotNull VisibilityChecker checker) {
        if (!fakeLine || !BroadcastRule.reachesOrdinaryPlayers(silent, staffOnly)) {
            return viewer -> false;
        }
        return viewer -> !checker.wouldSee(viewer, subject);
    }
}
