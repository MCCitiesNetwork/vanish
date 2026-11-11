package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Spec section 11: V1, V2, J1, J2, and the commands, against a real server and real clients. */
class VanishLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(2);
    private static final List<String> STAFF = List.of("V1Alex", "V1Staff", "V2Alex", "V3Alex", "J1Alex", "J2Alex", "C1Staff", "C2Staff",
            "C3Alex", "C4Staff", "C5Staff");

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(STAFF, Map.of());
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
    void v1VanishingHidesThePlayerFromOrdinaryPlayersButNotFromStaff() {
        try (TestClient alex = join("V1Alex"); TestClient staff = join("V1Staff"); TestClient pat = join("V1Pat")) {
            Await.until("Pat sees Alex", () -> pat.sees(alex));
            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            Await.until("Alex is told", () -> alex.received("You are now vanished."));
            Await.pause(SETTLE);
            Assertions.assertTrue(staff.sees(alex), "staff must still see a vanished player");
        }
    }

    @Test
    void v1ReappearingShowsThePlayerAgain() {
        try (TestClient alex = join("V2Alex"); TestClient pat = join("V2Pat")) {
            Await.until("Pat sees Alex", () -> pat.sees(alex));
            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            alex.command("vanish");
            Await.until("Pat sees Alex again", () -> pat.sees(alex));
            Await.until("Alex is told", () -> alex.received("You are visible again."));
        }
    }

    /** A vanilla client crashed on removing Alex from the no-push team it was never told Alex had joined. */
    @Test
    void v1ReappearingSendsNoTeamRemovalAClientCannotApply() {
        try (TestClient alex = join("V3Alex"); TestClient pat = join("V3Pat")) {
            Await.until("Pat sees Alex", () -> pat.sees(alex));
            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            alex.command("vanish");
            Await.until("Pat sees Alex again", () -> pat.sees(alex));
            Await.until("Alex is told", () -> alex.received("You are visible again."));
            Await.pause(SETTLE);
            Assertions.assertEquals(List.of(), pat.impossibleTeamRemovals(), "a vanilla client crashes on these team removals");
        }
    }

    @Test
    void j1AVanishedPlayerWhoRejoinsIsNeverSentToOrdinaryPlayers() {
        try (TestClient pat = join("J1Pat")) {
            TestClient alex = join("J1Alex");
            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            alex.close();
            Await.pause(SETTLE);
            pat.forget(alex.id());
            pat.clearChat();
            try (TestClient rejoined = join("J1Alex")) {
                Await.pause(SETTLE);
                Assertions.assertFalse(pat.wasEverToldAbout(rejoined.id()), "Pat was sent a tab entry or entity for vanished Alex");
                Assertions.assertFalse(pat.received("multiplayer.player.joined J1Alex"), "Pat saw Alex's join message");
                Assertions.assertTrue(rejoined.received("You are still vanished."), "Alex is reminded on join");
            }
        }
    }

    @Test
    void j2AViewerWhoJoinsLaterIsNeverSentTheVanishedPlayer() {
        try (TestClient alex = join("J2Alex")) {
            alex.command("vanish");
            Await.until("Alex is told", () -> alex.received("You are now vanished."));
            try (TestClient pat = join("J2Pat")) {
                Await.pause(SETTLE);
                Assertions.assertFalse(pat.wasEverToldAbout(alex.id()), "a late viewer was sent the vanished player");
            }
        }
    }

    @Test
    void staffCanVanishAnotherPlayerAndAreTold() {
        try (TestClient staff = join("C1Staff"); TestClient pat = join("C1Pat"); TestClient lee = join("C1Lee")) {
            Await.until("Lee sees Pat", () -> lee.sees(pat));
            staff.command("vanish C1Pat");
            Await.until("staff is told", () -> staff.received("C1Pat is now vanished."));
            Await.until("Lee sees nothing of Pat", () -> lee.seesNothingOf(pat));
            Await.until("Pat is told who did it", () -> pat.received("C1Staff vanished you."));
        }
    }

    @Test
    void theSilentFlagParsesWithAndWithoutAPlayer() {
        try (TestClient staff = join("C2Staff"); TestClient pat = join("C2Pat")) {
            staff.command("vanish on -s");
            Await.until("staff vanishes silently", () -> staff.received("Silent: nobody else was told."));
            staff.command("vanish on C2Pat --silent");
            Await.until("Pat vanishes", () -> staff.received("C2Pat is now vanished."));
            Await.until("Pat is told it was silent", () -> pat.received("Silent: nobody else was told."));
        }
    }

    @Test
    void theConsoleCanVanishAnOfflinePlayerWhoThenJoinsVanished() {
        TestClient first = join("C3Alex");
        first.close();
        Await.pause(SETTLE);
        server.console("vanish on C3Alex");
        server.awaitLog("C3Alex is now vanished.", Await.TIMEOUT);
        try (TestClient pat = join("C3Pat"); TestClient alex = join("C3Alex")) {
            Await.pause(SETTLE);
            Assertions.assertFalse(pat.wasEverToldAbout(alex.id()), "the offline-vanished player was shown on join");
        }
    }

    @Test
    void ordinaryPlayersCannotVanish() {
        try (TestClient pat = join("C4Pat"); TestClient staff = join("C4Staff")) {
            Await.until("staff sees Pat", () -> staff.sees(pat));
            pat.command("vanish");
            Await.pause(SETTLE);
            Assertions.assertTrue(staff.sees(pat), "an ordinary player vanished");
            Assertions.assertFalse(pat.received("You are now vanished."));
        }
    }

    @Test
    void reloadAndListReply() {
        try (TestClient staff = join("C5Staff")) {
            staff.command("vanish reload");
            Await.until("reload replies", () -> staff.received("Reloaded in"));
            staff.command("vlist");
            Await.until("the list replies", () -> staff.received("Vanished players") || staff.received("Nobody is vanished."));
        }
    }
}
