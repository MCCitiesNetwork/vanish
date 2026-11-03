package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.geysermc.mcprotocollib.protocol.data.status.PlayerInfo;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Broadcasts and the server list, as ordinary players and the multiplayer screen see them. */
class FeatureLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(2);

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of("B1Alex", "B2Alex", "P1Alex"), Map.of());
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    private static TestClient join(String name) {
        return TestClient.connect(name, server.port());
    }

    @Test
    void vanishingAndReappearingAreAnnouncedAsLeavingAndJoining() {
        try (TestClient alex = join("B1Alex"); TestClient pat = join("B1Pat")) {
            alex.command("vanish");
            Await.until("Pat is told Alex left", () -> pat.received("B1Alex left the game"));
            alex.command("vanish");
            Await.until("Pat is told Alex joined", () -> pat.received("B1Alex joined the game"));
        }
    }

    @Test
    void aSilentVanishIsAnnouncedToNobody() {
        try (TestClient alex = join("B2Alex"); TestClient pat = join("B2Pat")) {
            alex.command("vanish on -s");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            Await.pause(SETTLE);
            Assertions.assertFalse(pat.received("B2Alex left the game"), "a silent vanish was announced");
            Assertions.assertFalse(alex.received("B2Alex left the game"), "a silent vanish was announced to the player");
        }
    }

    @Test
    void theServerListLeavesOutVanishedPlayers() {
        try (TestClient alex = join("P1Alex"); TestClient pat = join("P1Pat")) {
            int before = TestClient.ping(server.port()).getPlayerInfo().getOnlinePlayers();
            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            PlayerInfo after = TestClient.ping(server.port()).getPlayerInfo();
            Assertions.assertEquals(before - 1, after.getOnlinePlayers(), "the online count still includes Alex");
            Assertions.assertTrue(after.getPlayers().stream().noneMatch(profile -> profile.getId().equals(alex.id())),
                    "the hover list still names Alex");
        }
    }
}
