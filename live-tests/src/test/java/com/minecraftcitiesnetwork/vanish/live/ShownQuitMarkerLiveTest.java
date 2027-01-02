package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A leave that Vanish announces carries no "vanished" marker, so other plugins announce it too. */
class ShownQuitMarkerLiveTest {

    private static final Duration LOGGED = Duration.ofSeconds(20);

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of(), Map.of(
                "  reappear-on-quit: false", "  reappear-on-quit: true"));
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    /** The player is not an op, because ops bypass reappear-on-quit. */
    @Test
    void anAnnouncedLeaveIsNotMarkedVanished() {
        try (TestClient alex = TestClient.connect("Q2Alex", server.port())) {
            server.awaitLog("Q2Alex joined the game", LOGGED);
            server.console("vanish on Q2Alex");
            server.awaitLog("Q2Alex is now vanished", LOGGED);
        }
        server.awaitLog("marker quit Q2Alex false", LOGGED);
        server.awaitLog("marker after Q2Alex false", LOGGED);
    }
}
