package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Spec section 9, "Tags": a message about a player fills that player's tags. */
class MessageTagLiveTest {

    private static final Pattern FILLED = Pattern.compile(
            "Vanished T1Alex ping=\\d+ coloured=\\d+ tps=\\d+\\.\\d health=20\\.0/20\\.0 use=\\d+ see=\\d+");

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(new LiveServer.Setup(List.of("T1Alex")).messages(Map.of(
                "  vanished: '<prefix> <green>You are now vanished.'",
                "  vanished: 'Vanished <player> ping=<plain_ping> coloured=<ping> tps=<plain_tps> health=<health>/<max_health>"
                        + " use=<use_level> see=<see_level>'")));
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    @Test
    void theVanishedMessageFillsEveryBuiltInTag() {
        try (TestClient alex = TestClient.connect("T1Alex", server.port())) {
            alex.command("vanish");
            Await.until("Alex is told they vanished", () -> alex.received("Vanished T1Alex"));
            Assertions.assertTrue(alex.firstChatMatching(FILLED).length() > 0,
                    "No filled message; chat holds the line starting " + alex.firstChatMatching(Pattern.compile("Vanished.*")));
        }
    }
}
