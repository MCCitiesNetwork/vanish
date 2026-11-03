package com.minecraftcitiesnetwork.vanish.core.visibility;

import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VisibilityCheckerTest {

    private static final UUID VIEWER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TARGET = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private final VanishedPlayers vanished = new VanishedPlayers();
    private final Sessions sessions = new Sessions();
    private final AtomicReference<VisibilityPolicy> policy = new AtomicReference<>(new VisibilityPolicy(false, true));
    private final VisibilityChecker checker = new VisibilityChecker(this.vanished, this.sessions, this.policy::get);

    private static Session session(boolean holdsSee, int seeLevel, int useLevel) {
        return new Session(new PlayerAccess(true, useLevel, new ViewerAccess(holdsSee, seeLevel)), false);
    }

    @BeforeEach
    void vanishTheTarget() {
        this.vanished.setVanished(TARGET, true);
    }

    @Test
    void aPlayerAlwaysSeesThemselves() {
        Assertions.assertTrue(this.checker.canSee(TARGET, TARGET));
    }

    @Test
    void aVisibleTargetIsSeenEvenByAnUnknownViewer() {
        this.vanished.setVanished(TARGET, false);
        Assertions.assertTrue(this.checker.canSee(VIEWER, TARGET));
    }

    @Test
    void aVanishedTargetIsHiddenFromAViewerWithNoSession() {
        Assertions.assertFalse(this.checker.canSee(VIEWER, TARGET));
    }

    @Test
    void aViewerHoldingSeeSeesAVanishedTarget() {
        this.sessions.put(VIEWER, session(true, 1, 0));
        Assertions.assertTrue(this.checker.canSee(VIEWER, TARGET));
    }

    @Test
    void withLayersTheViewersSeeLevelMustReachTheTargetsUseLevel() {
        this.policy.set(new VisibilityPolicy(true, true));
        this.sessions.put(VIEWER, session(true, 3, 0));
        this.sessions.put(TARGET, session(false, 0, 3));
        Assertions.assertTrue(this.checker.canSee(VIEWER, TARGET));
        this.sessions.put(TARGET, session(false, 0, 4));
        Assertions.assertFalse(this.checker.canSee(VIEWER, TARGET));
    }

    @Test
    void anOfflineVanishedTargetCountsAsLevelOne() {
        this.policy.set(new VisibilityPolicy(true, true));
        this.sessions.put(VIEWER, session(true, 1, 0));
        Assertions.assertTrue(this.checker.canSee(VIEWER, TARGET));
    }

    @Test
    void wouldSeeAppliesTheRuleEvenWhenTheTargetIsVisible() {
        this.vanished.setVanished(TARGET, false);
        this.sessions.put(VIEWER, session(false, 0, 0));
        Assertions.assertFalse(this.checker.wouldSee(VIEWER, TARGET));
        this.sessions.put(VIEWER, session(true, 1, 0));
        Assertions.assertTrue(this.checker.wouldSee(VIEWER, TARGET));
        Assertions.assertTrue(this.checker.wouldSee(TARGET, TARGET));
    }
}
