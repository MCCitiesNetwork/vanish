package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Spec section 8 and test L1. The companion sends each packet straight to a client, around Paper's own
 * visibility checks, as another plugin might. A visible player's copy must arrive; a vanished player's must not.
 */
class PacketLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(1);

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of("L1Alex", "L2Alex", "L3Alex", "L4Alex", "L5Alex", "L6Alex", "L7Alex"), Map.of());
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    /** Pat watches; Alex vanishes; Lee stays visible as the control. */
    private record Scene(TestClient alex, TestClient pat, TestClient lee) implements AutoCloseable {

        static Scene start(String prefix) {
            TestClient alex = TestClient.connect(prefix + "Alex", server.port());
            TestClient pat = TestClient.connect(prefix + "Pat", server.port());
            TestClient lee = TestClient.connect(prefix + "Lee", server.port());
            Await.until("Pat sees Lee", () -> pat.sees(lee));
            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            return new Scene(alex, pat, lee);
        }

        void leak(String kind, TestClient target) {
            server.console("vtest " + kind + " " + this.pat.name() + " " + target.name());
            server.awaitLog("vtest sent " + kind + " " + target.name(), Await.TIMEOUT);
            Await.pause(SETTLE);
        }

        @Override
        public void close() {
            this.alex.close();
            this.pat.close();
            this.lee.close();
        }
    }

    @Test
    void entityPacketsAboutAHiddenPlayerAreDropped() {
        try (Scene scene = Scene.start("L1")) {
            scene.leak("move", scene.lee());
            Await.until("the control move arrives", () -> scene.pat().movedEntity(scene.pat().entityIdOf(scene.lee())));
            scene.leak("move", scene.alex());
            String sent = server.lastLogged("vtest sent move L1Alex");
            int alexEntity = Integer.parseInt(sent.substring(sent.lastIndexOf(' ') + 1));
            Assertions.assertFalse(scene.pat().movedEntity(alexEntity), "a move for the vanished player arrived");
        }
    }

    @Test
    void tabEntriesForAHiddenPlayerAreDropped() {
        try (Scene scene = Scene.start("L2")) {
            scene.pat().forget(scene.lee().id());
            scene.leak("info", scene.lee());
            Await.until("the control entry arrives", () -> scene.pat().wasEverToldAbout(scene.lee().id()));
            scene.pat().forget(scene.alex().id());
            scene.leak("info", scene.alex());
            Assertions.assertFalse(scene.pat().wasEverToldAbout(scene.alex().id()), "a tab entry for the vanished player arrived");
        }
    }

    @Test
    void hiddenNamesAreRemovedFromTeamPackets() {
        try (Scene scene = Scene.start("L3")) {
            scene.leak("team", scene.lee());
            Await.until("the control team member arrives", () -> scene.pat().toldOfTeamMember("L3Lee"));
            scene.leak("team", scene.alex());
            Assertions.assertFalse(scene.pat().toldOfTeamMember("L3Alex"), "a team packet named the vanished player");
        }
    }

    @Test
    void playerSoundsNextToAHiddenPlayerAreDropped() {
        try (Scene scene = Scene.start("L4")) {
            int before = scene.pat().playerSounds();
            scene.leak("sound", scene.lee());
            Await.until("the control sound arrives", () -> scene.pat().playerSounds() == before + 1);
            scene.leak("sound", scene.alex());
            Assertions.assertEquals(before + 1, scene.pat().playerSounds(), "a sound next to the vanished player arrived");
        }
    }

    @Test
    void blockParticlesNextToAHiddenPlayerAreDropped() {
        try (Scene scene = Scene.start("L5")) {
            int before = scene.pat().particles();
            scene.leak("particle", scene.lee());
            Await.until("the control particle arrives", () -> scene.pat().particles() == before + 1);
            scene.leak("particle", scene.alex());
            Assertions.assertEquals(before + 1, scene.pat().particles(), "dust next to the vanished player arrived");
        }
    }

    @Test
    void hiddenNamesAreRemovedFromSuggestionPackets() {
        try (Scene scene = Scene.start("L6")) {
            scene.leak("suggest", scene.lee());
            Await.until("the control suggestion arrives", () -> scene.pat().wasEverSuggested("L6Lee"));
            scene.leak("suggest", scene.alex());
            Assertions.assertFalse(scene.pat().wasEverSuggested("L6Alex"), "a suggestion named the vanished player");
        }
    }

    @Test
    void theSleepMessageLeavesOutAHiddenPlayer() {
        try (Scene scene = Scene.start("L7")) {
            // Alex is hidden from Pat, in Pat's world, and sleeping-ignored by default: vanilla counts Alex asleep.
            server.console("vtest sleep " + scene.pat().name() + " - 2 2");
            Await.until("the adjusted count arrives", () -> scene.pat().received("sleep.players_sleeping 1 1"));
            Assertions.assertFalse(scene.pat().received("sleep.players_sleeping 2 2"), "the unadjusted count arrived");
        }
    }
}
