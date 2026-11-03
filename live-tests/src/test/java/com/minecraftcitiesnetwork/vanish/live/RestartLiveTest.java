package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Test S1: vanish state survives a restart. */
class RestartLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(2);

    private static LiveServer server;
    private static final List<String> PROBLEMS = new ArrayList<>();

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of("R2Alex"), Map.of());
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        PROBLEMS.addAll(server.vanishProblems());
        server.close();
        Assertions.assertEquals(List.of(), PROBLEMS, "Vanish logged warnings or errors");
    }

    @Test
    void aVanishedPlayerIsStillVanishedAfterARestart() throws IOException, InterruptedException {
        try (TestClient alex = TestClient.connect("R2Alex", server.port())) {
            alex.command("vanish");
            Await.until("Alex is vanished", () -> alex.received("You are now vanished."));
        }
        PROBLEMS.addAll(server.vanishProblems());
        server = server.restart();

        try (TestClient sam = TestClient.connect("R2Sam", server.port());
             TestClient lee = TestClient.connect("R2Lee", server.port());
             TestClient alex = TestClient.connect("R2Alex", server.port())) {
            Await.until("Alex is reminded they are vanished", () -> alex.received("You are still vanished."));
            Await.until("Sam sees Lee, the control", () -> sam.sees(lee));
            Await.pause(SETTLE);
            Assertions.assertTrue(sam.seesNothingOf(alex), "Sam saw Alex after the restart");
        }
    }
}
