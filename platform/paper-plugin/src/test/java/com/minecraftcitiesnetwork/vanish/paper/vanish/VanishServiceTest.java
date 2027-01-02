package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityPolicy;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VanishServiceTest {

    static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    static final UUID STAFF = UUID.fromString("00000000-0000-0000-0000-00000000000c");
    static final UUID DANA = UUID.fromString("00000000-0000-0000-0000-00000000000d");

    private final VanishedPlayers vanished = new VanishedPlayers();
    private final Sessions sessions = new Sessions();
    private final VisibilityRegistry registry = new VisibilityRegistry();
    private final FakeStateStore store = new FakeStateStore();
    private final RecordingSteps steps = new RecordingSteps(this.registry);
    private VanishService service;

    static Session session(boolean holdsSee) {
        return new Session(new PlayerAccess(true, 1, new ViewerAccess(holdsSee, holdsSee ? 1 : 0)), false);
    }

    @BeforeEach
    void startServer() {
        for (UUID player : List.of(ALEX, BOB, STAFF)) {
            this.vanished.markOnline(player);
        }
        this.steps.addOnline(ALEX, "Alex");
        this.steps.addOnline(BOB, "Bob");
        this.steps.addOnline(STAFF, "Staff");
        this.sessions.put(ALEX, session(false));
        this.sessions.put(BOB, session(false));
        this.sessions.put(STAFF, session(true));
        VisibilityChecker checker = new VisibilityChecker(this.vanished, this.sessions, () -> new VisibilityPolicy(false, true));
        this.service = new VanishService(this.vanished, this.registry, checker, this.store, this.steps, () -> false,
                Runnable::run, Logger.getLogger(VanishServiceTest.class.getName()));
    }

    private boolean anyCallStartsWith(String prefix) {
        return this.steps.calls.stream().anyMatch(call -> call.startsWith(prefix));
    }

    @Test
    void vanishingHidesThePlayerFromViewersWhoCannotSeeThemOnly() {
        Assertions.assertEquals(new VanishChange.Changed(), this.service.vanish(ALEX, null, false).join());
        Assertions.assertTrue(this.vanished.isVanished(ALEX));
        Assertions.assertTrue(this.registry.isHidden(BOB, ALEX));
        Assertions.assertFalse(this.registry.isHidden(STAFF, ALEX));
        Assertions.assertFalse(anyCallStartsWith("hide Staff"));
        Assertions.assertEquals(Boolean.TRUE, this.store.saved.get(ALEX));
    }

    @Test
    void theRegistryHoldsEachPairBeforeThePlayerIsHidden() {
        this.service.vanish(ALEX, null, false).join();
        Assertions.assertTrue(this.steps.calls.contains("hide Bob Alex registered"));
        Assertions.assertFalse(this.steps.calls.stream().anyMatch(call -> call.startsWith("hide ") && call.endsWith("unregistered")));
    }

    @Test
    void anAlreadyVanishedPlayerIsLeftAlone() {
        this.vanished.setVanished(ALEX, true);
        Assertions.assertEquals(new VanishChange.AlreadyInState(), this.service.vanish(ALEX, null, false).join());
        Assertions.assertEquals(List.of(), this.steps.calls);
    }

    @Test
    void aCancelledHideEventChangesNothing() {
        this.steps.cancelHide = true;
        Assertions.assertEquals(new VanishChange.Cancelled(), this.service.vanish(ALEX, null, false).join());
        Assertions.assertFalse(this.vanished.isVanished(ALEX));
        Assertions.assertEquals(List.of("hideEvent Alex"), this.steps.calls);
        Assertions.assertTrue(this.store.saved.isEmpty());
    }

    @Test
    void aCancelledStateChangeEventChangesNothing() {
        this.steps.cancelStateChange = true;
        Assertions.assertEquals(new VanishChange.Cancelled(), this.service.vanish(ALEX, null, false).join());
        Assertions.assertFalse(this.vanished.isVanished(ALEX));
        Assertions.assertFalse(anyCallStartsWith("hide "));
    }

    @Test
    void theStateChangeEventNamesWhoeverMadeTheChange() {
        this.service.vanish(ALEX, "Bob", false).join();
        Assertions.assertTrue(this.steps.calls.contains("stateChange Alex true Bob"));
        Assertions.assertTrue(this.steps.calls.contains("notifyVanished Alex Bob false"));
    }

    @Test
    void aListenerCanMakeTheVanishSilent() {
        this.steps.silentOverride = true;
        this.service.vanish(ALEX, null, false).join();
        Assertions.assertTrue(this.steps.calls.contains("notifyVanished Alex null true"));
        Assertions.assertEquals("postHide Alex true", this.steps.calls.getLast());
    }

    @Test
    void aFailedSaveMakesThePlayerVisibleAgain() {
        this.store.failWrites = true;
        Assertions.assertEquals(new VanishChange.StorageFailed(), this.service.vanish(ALEX, null, false).join());
        Assertions.assertFalse(this.vanished.isVanished(ALEX));
        Assertions.assertFalse(this.registry.isHidden(BOB, ALEX));
        Assertions.assertTrue(this.steps.calls.contains("show Bob Alex unregistered"));
        Assertions.assertTrue(this.steps.calls.contains("reappearEffects Alex"));
        Assertions.assertEquals("notifyStorageError Alex", this.steps.calls.getLast());
    }

    @Test
    void reappearingShowsThePlayerAndSaves() {
        this.service.vanish(ALEX, null, false).join();
        this.steps.calls.clear();
        Assertions.assertEquals(new VanishChange.Changed(), this.service.reappear(ALEX, null, false).join());
        Assertions.assertFalse(this.vanished.isVanished(ALEX));
        Assertions.assertFalse(this.registry.isHidden(BOB, ALEX));
        Assertions.assertTrue(this.steps.calls.contains("show Bob Alex unregistered"));
        Assertions.assertTrue(this.steps.calls.contains("stateChange Alex false null"));
        Assertions.assertEquals(Boolean.FALSE, this.store.saved.get(ALEX));
        Assertions.assertEquals("postShow Alex false", this.steps.calls.getLast());
    }

    @Test
    void aPlayerWhoReappearsOnLeavingKeepsTheMarkerForPluginsThatHandleTheQuitLater() {
        this.service.vanish(ALEX, null, false).join();
        this.steps.calls.clear();
        Assertions.assertEquals(new VanishChange.Changed(), this.service.reappearOnQuit(ALEX).join());
        Assertions.assertFalse(this.vanished.isVanished(ALEX));
        Assertions.assertEquals(Boolean.FALSE, this.store.saved.get(ALEX));
        Assertions.assertFalse(this.steps.calls.contains("metadata Alex false"));
    }

    @Test
    void aCancelledShowEventKeepsThePlayerVanished() {
        this.service.vanish(ALEX, null, false).join();
        this.steps.cancelShow = true;
        Assertions.assertEquals(new VanishChange.Cancelled(), this.service.reappear(ALEX, null, false).join());
        Assertions.assertTrue(this.vanished.isVanished(ALEX));
        Assertions.assertTrue(this.registry.isHidden(BOB, ALEX));
    }

    @Test
    void aFailedSaveOnReappearLeavesThePlayerVisible() {
        this.service.vanish(ALEX, null, false).join();
        this.store.failWrites = true;
        Assertions.assertEquals(new VanishChange.StorageFailed(), this.service.reappear(ALEX, null, false).join());
        Assertions.assertFalse(this.vanished.isVanished(ALEX));
        Assertions.assertTrue(this.steps.calls.contains("notifyStorageError Alex"));
    }

    @Test
    void reappearingAVisiblePlayerIsLeftAlone() {
        Assertions.assertEquals(new VanishChange.AlreadyInState(), this.service.reappear(ALEX, null, false).join());
    }

    @Test
    void anOfflinePlayerOnlyHasTheirStateChanged() {
        UUID offline = UUID.fromString("00000000-0000-0000-0000-0000000000ff");
        Assertions.assertEquals(new VanishChange.Changed(), this.service.setOffline(offline, "Casey", true, "Console").join());
        Assertions.assertTrue(this.vanished.isVanished(offline));
        Assertions.assertEquals(Boolean.TRUE, this.store.saved.get(offline));
        Assertions.assertEquals(List.of("stateChange Casey true Console"), this.steps.calls);
    }

    @Test
    void aFailedOfflineSaveRevertsTheState() {
        UUID offline = UUID.fromString("00000000-0000-0000-0000-0000000000ff");
        this.store.failWrites = true;
        Assertions.assertEquals(new VanishChange.StorageFailed(), this.service.setOffline(offline, "Casey", true, null).join());
        Assertions.assertFalse(this.vanished.isVanished(offline));
    }

    @Test
    void aJoiningPlayerIsHiddenFromVanishedPlayersTheyCannotSee() {
        this.service.vanish(ALEX, null, false).join();
        this.steps.addOnline(DANA, "Dana");
        this.sessions.put(DANA, session(false));
        this.vanished.markOnline(DANA);
        this.service.applyJoin(DANA);
        Assertions.assertTrue(this.registry.isHidden(DANA, ALEX));
        Assertions.assertTrue(this.steps.calls.contains("hide Dana Alex registered"));
    }

    @Test
    void aJoiningVanishedPlayerIsHiddenFromViewersWhoCannotSeeThem() {
        this.steps.addOnline(DANA, "Dana");
        this.sessions.put(DANA, session(false));
        this.vanished.markOnline(DANA);
        this.vanished.setVanished(DANA, true);
        this.service.applyJoin(DANA);
        Assertions.assertTrue(this.registry.isHidden(BOB, DANA));
        Assertions.assertFalse(this.registry.isHidden(STAFF, DANA));
        Assertions.assertTrue(this.steps.calls.contains("metadata Dana true"));
    }

    @Test
    void recheckingShowsAPlayerToAViewerWhoGainedSee() {
        this.service.vanish(ALEX, null, false).join();
        this.sessions.put(BOB, session(true));
        this.service.recheckAll();
        Assertions.assertFalse(this.registry.isHidden(BOB, ALEX));
        Assertions.assertTrue(this.steps.calls.contains("show Bob Alex unregistered"));
    }

    @Test
    void recheckingHidesAPlayerFromAViewerWhoLostSee() {
        this.service.vanish(ALEX, null, false).join();
        this.sessions.put(STAFF, session(false));
        this.service.recheckTarget(ALEX);
        Assertions.assertTrue(this.registry.isHidden(STAFF, ALEX));
    }

    @Test
    void shutdownShowsEveryHiddenPair() {
        this.service.vanish(ALEX, null, false).join();
        this.steps.calls.clear();
        this.service.revealAllForShutdown();
        Assertions.assertTrue(anyCallStartsWith("show Bob Alex"));
        Assertions.assertTrue(this.steps.calls.contains("removeTransientEffects Alex"));
        Assertions.assertTrue(this.registry.nobodyHidden());
    }
}
