package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/**
 * Test M3: the Families adapter with Families installed. It needs the Families release jar in
 * {@code live-tests/partners/}; without it the class is skipped. Ops see vanished players by
 * default, so an op partner (Bob) is the control in each test, and Sam is the ordinary one.
 *
 * <p>Reappear-on-quit is on for the whole class. Alex is an op in the first two tests, and ops hold
 * the permission that bypasses it, so there Alex stays vanished when they quit.
 */
@EnabledIfSystemProperty(named = FamiliesLiveTest.FAMILIES_JAR_PROPERTY, matches = ".+",
        disabledReason = "No Families jar: put the release's Families jar in live-tests/partners/")
class FamiliesLiveTest {

    static final String FAMILIES_JAR_PROPERTY = "vanish.live.families";

    private static final Duration SETTLE = Duration.ofSeconds(2);
    private static final String LEFT = "Your partner has left the server.";
    private static final String JOINED = "Your partner has joined the server.";
    private static final String ALREADY_MARRIED = "already married to";

    /** Marriages would otherwise outlive a run, because servers reuse their folder. */
    @TempDir
    private static Path database;
    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(new LiveServer.Setup(List.of("G1Alex", "G1Bob", "G2Alex", "G2Bob", "G3Bob"))
                .plugins(FAMILIES_JAR_PROPERTY)
                .settings(Map.of("  reappear-on-quit: false", "  reappear-on-quit: true"))
                .files(Map.of("Families/database.yml", String.join("\n",
                        "url: 'sqlite:" + database.resolve("families.db") + "'", "username: ''", "password: ''", ""))));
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

    /** Marries both to Alex, then checks it took: a player already married cannot be proposed to. */
    private static void marryBothTo(TestClient alex, TestClient bob, TestClient sam) {
        Await.pause(SETTLE);
        for (TestClient partner : List.of(bob, sam)) {
            server.console("family admin set marriage " + alex.name() + " " + partner.name());
            Await.pause(SETTLE);
            partner.command("marry " + alex.name());
            Await.until(partner.name() + " is married to " + alex.name(), () -> partner.received(ALREADY_MARRIED));
            partner.clearChat();
        }
    }

    @Test
    void theAdapterHooksIntoFamilies() {
        server.awaitLog("Hooked into Families.", Duration.ofSeconds(5));
    }

    /** Without the adapter Sam hears nothing when Alex vanishes, and /marry shows Alex is still here. */
    @Test
    void aVanishedPartnerLooksOfflineToAPartnerWhoCannotSeeThem() {
        try (TestClient alex = join("G1Alex"); TestClient bob = join("G1Bob"); TestClient sam = join("G1Sam")) {
            marryBothTo(alex, bob, sam);
            sam.command("marry G1Nobody");
            Await.until("Sam is told nobody has that name", () -> sam.received("argument.entity.notfound.player")
                    || sam.received("No player was found"));
            sam.clearChat();

            alex.command("vanish");
            Await.until("Sam is told that Alex left", () -> sam.received(LEFT));
            sam.clearChat();
            sam.command("marry G1Alex");
            Await.until("Sam is told nobody has Alex's name", () -> sam.received("argument.entity.notfound.player")
                    || sam.received("No player was found"));
            Assertions.assertFalse(sam.received(ALREADY_MARRIED), "/marry found a vanished player");
            // Control: Bob can see Alex, so to him Alex never left.
            bob.command("marry G1Alex");
            Await.until("Bob's /marry finds Alex", () -> bob.received(ALREADY_MARRIED));
            Assertions.assertFalse(bob.received(LEFT), "a partner who sees Alex was told they left");

            alex.command("vanish");
            Await.until("Sam is told that Alex is back", () -> sam.received(JOINED));
            Await.pause(SETTLE);
            Assertions.assertFalse(bob.received(JOINED), "a partner who saw Alex all along was told they joined");
        }
    }

    /** Without the adapter Families tells Sam about both the quit and the join. */
    @Test
    void aVanishedPlayersQuitAndJoinAreToldOnlyToPartnersWhoCanSeeThem() {
        try (TestClient bob = join("G2Bob"); TestClient sam = join("G2Sam")) {
            try (TestClient alex = join("G2Alex")) {
                marryBothTo(alex, bob, sam);
                alex.command("vanish");
                Await.pause(SETTLE);
                sam.clearChat();
            }
            Await.until("Bob is told that Alex quit", () -> bob.received(LEFT));
            Await.pause(SETTLE);
            Assertions.assertFalse(sam.received(LEFT), "Families announced a vanished player's quit");

            try (TestClient alex = join("G2Alex")) {
                Await.until("Bob is told that Alex joined", () -> bob.received(JOINED));
                Await.pause(SETTLE);
                Assertions.assertFalse(sam.received(JOINED), "Families announced a vanished player's join");
                Assertions.assertFalse(alex.received("None of your partners are online."), "Alex was told nobody is here");
            }
        }
    }

    /**
     * Reappear-on-quit makes Alex visible before Families handles the quit. Alex is not an op here
     * and is vanished from the console, because ops bypass reappear-on-quit.
     */
    @Test
    void aPlayerWhoReappearsOnQuitIsNotAnnouncedLeaving() {
        try (TestClient bob = join("G3Bob"); TestClient sam = join("G3Sam")) {
            try (TestClient alex = join("G3Alex")) {
                marryBothTo(alex, bob, sam);
                server.console("vanish on G3Alex");
                Await.until("Sam sees nothing of Alex", () -> sam.seesNothingOf(alex));
                Await.pause(SETTLE);
                sam.clearChat();
            }
            Await.until("Bob is told that Alex quit", () -> bob.received(LEFT));
            Await.pause(SETTLE);
            Assertions.assertFalse(sam.received(LEFT), "Families announced the quit of a player who had vanished");
            Assertions.assertFalse(sam.received(JOINED), "Families announced a player who had quit as back");
        }
    }
}
