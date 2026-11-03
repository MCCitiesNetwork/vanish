package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Spec section 8.1 and test T1's op case: an op who cannot see a vanished player is not offered their name. */
class SuggestionLiveTest {

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        // Nobody sees vanished players, ops included; ops still bypass vanilla's own suggestion filter.
        server = LiveServer.start(List.of("S1Alex", "S1Op"), Map.of("  see-permission-enabled: true", "  see-permission-enabled: false"));
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    @Test
    void anOpIsNotOfferedAVanishedPlayersName() {
        try (TestClient alex = TestClient.connect("S1Alex", server.port());
             TestClient op = TestClient.connect("S1Op", server.port());
             TestClient lee = TestClient.connect("S1Lee", server.port())) {
            Await.until("the op is offered Alex before the vanish", () -> op.suggestions("/msg S1").contains("S1Alex"));
            alex.command("vanish");
            Await.until("the op sees nothing of Alex", () -> op.seesNothingOf(alex));
            List<String> offered = op.suggestions("/msg S1");
            Assertions.assertTrue(offered.contains("S1Lee"), "the control name is missing, so the test proves nothing: " + offered);
            Assertions.assertFalse(offered.contains("S1Alex"), "a vanished name was suggested: " + offered);
        }
    }
}
