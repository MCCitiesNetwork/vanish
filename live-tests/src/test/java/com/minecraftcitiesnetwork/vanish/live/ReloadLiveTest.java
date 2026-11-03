package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Test R1: a reload is all or nothing, and never shows a vanished player. */
class ReloadLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(2);
    private static final String RELOAD_FAILED = "Reload failed; the previous settings and messages stay in use.";
    private static final String NEW_TEXT = "Vanished with the reloaded text.";

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of("R1Alex"), Map.of());
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        // The one failure this test causes on purpose.
        List<String> problems = server.vanishProblems().stream().filter(line -> !line.contains(RELOAD_FAILED)).toList();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    @Test
    void aBadReloadKeepsEverythingAndAGoodOneKeepsVanishedPlayersHidden() throws IOException {
        Path settings = LiveServer.vanishFolder().resolve("settings.yml");
        Path messages = LiveServer.vanishFolder().resolve("messages.yml");
        String goodSettings = Files.readString(settings, StandardCharsets.UTF_8);
        String oldLine = "  vanished: '<prefix> <green>You are now vanished.'";
        String newMessages = Files.readString(messages, StandardCharsets.UTF_8).replace(oldLine, "  vanished: '" + NEW_TEXT + "'");
        Assertions.assertTrue(newMessages.contains(NEW_TEXT), "messages.yml has no line " + oldLine);

        try (TestClient alex = TestClient.connect("R1Alex", server.port());
             TestClient sam = TestClient.connect("R1Sam", server.port())) {
            Await.until("Sam sees Alex", () -> sam.sees(alex));
            alex.command("vanish");
            Await.until("Sam no longer sees Alex", () -> sam.seesNothingOf(alex));

            // New messages, but settings.yml cannot be read: nothing may change.
            Files.writeString(messages, newMessages, StandardCharsets.UTF_8);
            Files.writeString(settings, goodSettings + "\nlayers: [this is not closed\n", StandardCharsets.UTF_8);
            server.console("vanish reload");
            server.awaitLog(RELOAD_FAILED, Await.TIMEOUT);
            alex.clearChat();
            alex.command("vanish");
            alex.command("vanish");
            Await.until("Alex vanished again", () -> alex.received("You are now vanished."));
            Assertions.assertFalse(alex.received(NEW_TEXT), "a failed reload changed the messages");

            // Both files good: the reload succeeds and Alex stays hidden through it.
            Await.until("Sam no longer sees Alex", () -> sam.seesNothingOf(alex));
            Files.writeString(settings, goodSettings, StandardCharsets.UTF_8);
            server.console("vanish reload");
            server.awaitLog("Reloaded in", Await.TIMEOUT);
            Await.pause(SETTLE);
            Assertions.assertTrue(sam.seesNothingOf(alex), "a reload showed Alex to Sam");
            alex.clearChat();
            alex.command("vanish");
            alex.command("vanish");
            Await.until("Alex sees the reloaded text", () -> alex.received(NEW_TEXT));
        }
    }
}
