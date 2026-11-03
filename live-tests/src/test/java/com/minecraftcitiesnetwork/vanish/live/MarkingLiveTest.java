package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.GameMode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Test L3: with mark-as-spectators on, staff see a vanished player as a spectator in the tab list. */
class MarkingLiveTest {

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of("M1Alex", "M1Sam"), Map.of("  mark-as-spectators: false", "  mark-as-spectators: true"));
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    @Test
    void staffSeeAVanishedPlayerAsASpectatorUntilTheyReappear() {
        try (TestClient alex = TestClient.connect("M1Alex", server.port());
             TestClient sam = TestClient.connect("M1Sam", server.port())) {
            Await.until("Sam knows Alex's mode", () -> sam.gameModeOf(alex) == GameMode.SURVIVAL);
            Await.until("Sam sees Alex", () -> sam.sees(alex));
            alex.command("vanish");
            Await.until("Sam sees Alex as a spectator", () -> sam.gameModeOf(alex) == GameMode.SPECTATOR);
            Assertions.assertEquals(GameMode.SURVIVAL, alex.ownGameMode(), "Alex's own mode was changed");
            Assertions.assertTrue(sam.sees(alex), "staff stopped seeing the vanished player: tab="
                    + sam.seesInTab(alex) + ", entity=" + sam.seesEntity(alex));
            alex.command("vanish");
            Await.until("Sam sees Alex in survival again", () -> sam.gameModeOf(alex) == GameMode.SURVIVAL);
        }
    }
}
