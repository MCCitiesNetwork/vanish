package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.cloudburstmc.math.vector.Vector3d;
import org.geysermc.mcprotocollib.protocol.data.game.entity.Effect;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.GameMode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Spec section 7, "Spy tools", and test L2. */
class SpyLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(2);

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of("N1Alex", "D1Alex", "C1Alex", "C1Sam"), Map.of());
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
    void vanishingGivesNightVisionAndReappearingTakesItAway() {
        try (TestClient alex = join("N1Alex")) {
            alex.command("vanish");
            Await.until("Alex has night vision", () -> alex.hasEffect(Effect.NIGHT_VISION));
            alex.command("vanish");
            Await.until("Alex's night vision is gone", () -> !alex.hasEffect(Effect.NIGHT_VISION));
        }
    }

    @Test
    void doubleTappingSneakSwitchesToSpectatorAndBack() {
        try (TestClient alex = join("D1Alex")) {
            alex.command("vanish");
            Await.until("Alex is vanished", () -> alex.received("You are now vanished."));
            alex.doubleTapSneak();
            Await.until("Alex is a spectator", () -> alex.ownGameMode() == GameMode.SPECTATOR);
            alex.doubleTapSneak();
            Await.until("Alex is back in survival", () -> alex.ownGameMode() == GameMode.SURVIVAL);
        }
    }

    @Test
    void aVanishedPlayerOpensAChestWithoutTheLidOpeningForOthers() {
        try (TestClient alex = join("C1Alex"); TestClient sam = join("C1Sam"); TestClient pat = join("C1Pat")) {
            Vector3d at = alex.position();
            int x = (int) Math.floor(at.getX());
            int y = (int) Math.floor(at.getY());
            int z = (int) Math.floor(at.getZ());
            server.console("setblock " + (x + 1) + " " + y + " " + z + " minecraft:chest");
            server.console("setblock " + (x - 1) + " " + y + " " + z + " minecraft:chest");
            Await.pause(SETTLE);

            // Control: a visible player opening a chest moves its lid for everyone nearby.
            alex.useBlock(x + 1, y, z);
            Await.until("Pat sees the control chest open", () -> pat.sawBlockEvent(x + 1, y, z));
            alex.closeScreen();
            Await.pause(SETTLE);

            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            alex.useBlock(x - 1, y, z);
            Await.until("Alex's chest screen opens", alex::hasOpenScreen);
            Await.pause(SETTLE);
            Assertions.assertFalse(pat.sawBlockEvent(x - 1, y, z), "the lid opened for an ordinary player");
            Assertions.assertFalse(sam.sawBlockEvent(x - 1, y, z), "the lid opened for staff");
            Assertions.assertEquals(GameMode.SURVIVAL, sam.gameModeOf(alex), "staff saw the silent chest's spectator mode");

            alex.closeScreen();
            Await.until("Alex is back in survival", () -> alex.ownGameMode() == GameMode.SURVIVAL);
        }
    }
}
