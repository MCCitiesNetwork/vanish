package com.minecraftcitiesnetwork.vanish.core.visibility;

import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import java.util.UUID;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/** Whether one player sees another, from vanish state and session levels. Safe from any thread. */
public final class VisibilityChecker {

    private final VanishedPlayers vanished;
    private final Sessions sessions;
    private final Supplier<VisibilityPolicy> policy;

    public VisibilityChecker(@NotNull VanishedPlayers vanished, @NotNull Sessions sessions,
                             @NotNull Supplier<VisibilityPolicy> policy) {
        this.vanished = vanished;
        this.sessions = sessions;
        this.policy = policy;
    }

    public boolean canSee(@NotNull UUID viewer, @NotNull UUID target) {
        if (viewer.equals(target) || !this.vanished.isVanished(target)) {
            return true;
        }
        return wouldSee(viewer, target);
    }

    /**
     * Whether the viewer would see the target if the target were vanished. Used to tell staff apart from
     * ordinary players when the target is visible, as at reappear.
     */
    public boolean wouldSee(@NotNull UUID viewer, @NotNull UUID target) {
        if (viewer.equals(target)) {
            return true;
        }
        Session viewerSession = this.sessions.get(viewer);
        if (viewerSession == null) {
            // An offline or not-yet-joined viewer's permissions are unknown, so they see nothing hidden.
            return false;
        }
        Session targetSession = this.sessions.get(target);
        int targetUseLevel = targetSession == null ? 0 : targetSession.access().useLevel();
        return VisibilityRules.canSee(this.policy.get(), viewerSession.access().viewer(), targetUseLevel);
    }
}
