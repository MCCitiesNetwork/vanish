package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A hidden leave keeps the "vanished" marker while other plugins handle the quit. */
class QuitMarkerLiveTest {

    private static final Duration LOGGED = Duration.ofSeconds(20);

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of(), Map.of(
                "  reappear-on-quit: false", "  reappear-on-quit: true",
                "  reappear-on-quit-hide-message: false", "  reappear-on-quit-hide-message: true"));
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    /** The player is not an op, because ops bypass reappear-on-quit. */
    @Test
    void aHiddenLeaveIsStillMarkedVanishedForOtherPlugins() {
        try (TestClient alex = TestClient.connect("Q1Alex", server.port())) {
            server.awaitLog("Q1Alex joined the game", LOGGED);
            server.console("vanish on Q1Alex");
            server.awaitLog("Q1Alex is now vanished", LOGGED);
        }
        server.awaitLog("marker quit Q1Alex true", LOGGED);
        server.awaitLog("marker after Q1Alex false", LOGGED);
    }
}
