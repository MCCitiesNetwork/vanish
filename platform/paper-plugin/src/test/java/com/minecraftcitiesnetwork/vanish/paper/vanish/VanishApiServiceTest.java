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
import com.minecraftcitiesnetwork.vanish.paper.names.ServerCachePlayerNames;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VanishApiServiceTest {

    private static final UUID ALEX = VanishServiceTest.ALEX;
    private static final UUID BOB = VanishServiceTest.BOB;
    private static final UUID CASEY = UUID.fromString("00000000-0000-0000-0000-0000000000ff");

    private final VanishedPlayers vanished = new VanishedPlayers();
    private final Sessions sessions = new Sessions();
    private final VisibilityRegistry registry = new VisibilityRegistry();
    private final FakeStateStore store = new FakeStateStore();
    private final RecordingSteps steps = new RecordingSteps(this.registry);
    private final AtomicBoolean onMainThread = new AtomicBoolean(true);
    private final AtomicBoolean layers = new AtomicBoolean(false);
    private VanishApiService api;

    @BeforeEach
    void startServer() {
        this.steps.addOnline(ALEX, "Alex");
        this.steps.addOnline(BOB, "Bob");
        this.vanished.markOnline(ALEX);
        this.vanished.markOnline(BOB);
        this.sessions.put(ALEX, VanishServiceTest.session(false));
        this.sessions.put(BOB, VanishServiceTest.session(false));
        VisibilityChecker checker = new VisibilityChecker(this.vanished, this.sessions,
                () -> new VisibilityPolicy(this.layers.get(), true));
        VanishService service = new VanishService(this.vanished, this.registry, checker, this.store, this.steps,
                () -> false, Runnable::run, Logger.getLogger(VanishApiServiceTest.class.getName()));
        ServerCachePlayerNames names = new ServerCachePlayerNames(name -> Optional.empty(),
                id -> id.equals(CASEY) ? Optional.of("Casey") : Optional.empty());
        this.api = new VanishApiService(this.vanished, checker, this.sessions, service, Set.of(ALEX, BOB)::contains,
                () -> names, Runnable::run, this.onMainThread::get);
    }

    @Test
    void vanishingAnOnlinePlayerRunsTheFullSequence() {
        Assertions.assertEquals(new VanishChange.Changed(), this.api.vanish(ALEX, false).join());
        Assertions.assertTrue(this.api.isVanished(ALEX));
        Assertions.assertEquals(Set.of(ALEX), this.api.onlineVanishedPlayers());
        Assertions.assertFalse(this.api.canSee(BOB, ALEX));
    }

    @Test
    void vanishingAnOfflinePlayerOnlyChangesTheirStateUnderTheirName() {
        Assertions.assertEquals(new VanishChange.Changed(), this.api.vanish(CASEY, false).join());
        Assertions.assertEquals(Set.of(CASEY), this.api.vanishedPlayers());
        Assertions.assertTrue(this.steps.calls.contains("stateChange Casey true null"));
    }

    @Test
    void reappearingThroughTheApiShowsThePlayer() {
        this.api.vanish(ALEX, false).join();
        Assertions.assertEquals(new VanishChange.Changed(), this.api.reappear(ALEX, true).join());
        Assertions.assertTrue(this.api.canSee(BOB, ALEX));
    }

    @Test
    void anOfflineViewerCannotSeeAVanishedPlayer() {
        this.api.vanish(ALEX, false).join();
        Assertions.assertFalse(this.api.canSee(CASEY, ALEX));
    }

    @Test
    void levelsAreKnownOnlyForOnlinePlayers() {
        Assertions.assertEquals(OptionalInt.of(1), this.api.useLevel(ALEX));
        Assertions.assertEquals(OptionalInt.of(0), this.api.seeLevel(ALEX));
        Assertions.assertEquals(OptionalInt.empty(), this.api.useLevel(CASEY));
    }

    @Test
    void settingAUseLevelRechecksWhoCanSeeThePlayer() {
        this.layers.set(true);
        this.sessions.update(BOB, session -> new Session(new PlayerAccess(true, 1, new ViewerAccess(true, 3)), false));
        this.api.vanish(ALEX, false).join();
        Assertions.assertTrue(this.api.canSee(BOB, ALEX));
        this.api.setUseLevel(ALEX, 4);
        Assertions.assertFalse(this.api.canSee(BOB, ALEX));
        Assertions.assertTrue(this.registry.isHidden(BOB, ALEX));
    }

    @Test
    void settingAUseLevelIsRefusedOffTheMainThreadForOfflinePlayersAndBelowOne() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.api.setUseLevel(ALEX, 0));
        Assertions.assertThrows(IllegalStateException.class, () -> this.api.setUseLevel(CASEY, 2));
        this.onMainThread.set(false);
        Assertions.assertThrows(IllegalStateException.class, () -> this.api.setUseLevel(ALEX, 2));
    }
}
