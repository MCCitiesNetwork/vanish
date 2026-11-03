package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Spec sections 3 and 9: placeholderapi-adapter with PlaceholderAPI installed. */
class PlaceholderLiveTest {

    private static final Duration ANSWER = Duration.ofSeconds(5);

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(new LiveServer.Setup(List.of("P1Alex", "P2Alex"))
                .plugins("vanish.live.placeholderapi")
                .messages(Map.of("  vanished: '<prefix> <green>You are now vanished.'",
                        "  vanished: 'Vanished, papi says <papi:vanish_isvanished>'")));
        server.awaitLog("Hooked into PlaceholderAPI.", ANSWER);
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    @Test
    void vanishPlaceholdersFollowTheVanishState() {
        try (TestClient alex = TestClient.connect("P1Alex", server.port());
             TestClient sam = TestClient.connect("P1Sam", server.port())) {
            Await.until("Sam sees Alex", () -> sam.sees(alex));
            server.console("papi parse P1Alex before=%vanish_isvanished%");
            server.awaitLog("before=No", ANSWER);
            server.console("papi parse P1Sam countBefore=%vanish_playercount%");
            server.awaitLog("countBefore=2", ANSWER);

            alex.command("vanish");
            Await.until("Sam no longer sees Alex", () -> !sam.sees(alex));
            server.console("papi parse P1Alex after=%vanish_isvanished%");
            server.awaitLog("after=Yes", ANSWER);
            // Sam cannot see Alex, so Alex is not counted for Sam.
            server.console("papi parse P1Sam countAfter=%vanish_playercount%");
            server.awaitLog("countAfter=1", ANSWER);
        }
    }

    @Test
    void thePapiTagFillsVanishMessages() {
        try (TestClient alex = TestClient.connect("P2Alex", server.port())) {
            alex.command("vanish");
            Await.until("Alex's message shows PlaceholderAPI's answer", () -> alex.received("Vanished, papi says Yes"));
        }
    }
}
