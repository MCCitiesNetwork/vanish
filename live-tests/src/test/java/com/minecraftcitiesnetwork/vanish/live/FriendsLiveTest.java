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
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * Test M2: the Friends adapter with Friends installed. Friends keeps its data in MariaDB, so this
 * class needs Docker, and a built Friends jar named with {@code -PfriendsJar}; without the jar it
 * is skipped. Ops see vanished players by default, so an op friend is the control in each test.
 */
@EnabledIfSystemProperty(named = FriendsLiveTest.FRIENDS_JAR_PROPERTY, matches = ".+",
        disabledReason = "No Friends jar: run liveTest with -PfriendsJar=<path to friends-paper jar>")
class FriendsLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(2);
    static final String FRIENDS_JAR_PROPERTY = "vanish.live.friends";

    private static MariaDBContainer database;
    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        database = new MariaDBContainer("mariadb:11.7")
                .withDatabaseName("friends").withUsername("friends").withPassword("friends");
        database.start();
        server = LiveServer.start(new LiveServer.Setup(List.of("F1Alex", "F1Bob", "F2Alex", "F2Bob", "F3Bob"))
                .plugins(FRIENDS_JAR_PROPERTY)
                .files(Map.of("Friends/database.yml", String.join("\n",
                        "url: \"mariadb://" + database.getHost() + ":" + database.getFirstMappedPort() + "/friends\"",
                        "username: \"friends\"", "password: \"friends\"", ""))));
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        database.stop();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    private static TestClient join(String name) {
        return TestClient.connect(name, server.port());
    }

    private static void befriend(TestClient asker, String askerName, TestClient accepter, String accepterName) {
        asker.command("friend add " + accepterName);
        Await.until(accepterName + " gets the request", () -> accepter.received(askerName + " sent you a friend request"));
        accepter.command("friend accept " + askerName);
        Await.until(askerName + " hears of the accept", () -> asker.received(accepterName + " accepted your friend request"));
    }

    @Test
    void theAdapterHooksIntoFriends() {
        server.awaitLog("Hooked into Friends.", Duration.ofSeconds(5));
    }

    /** Without the adapter Sam's list keeps Alex online, and Friends says nothing when Alex vanishes. */
    @Test
    void aVanishedFriendLooksOfflineToAFriendWhoCannotSeeThem() {
        try (TestClient alex = join("F1Alex"); TestClient bob = join("F1Bob"); TestClient sam = join("F1Sam")) {
            befriend(sam, "F1Sam", alex, "F1Alex");
            befriend(bob, "F1Bob", alex, "F1Alex");
            sam.command("friend list");
            Await.until("Sam's list has Alex online", () -> sam.received("F1Alex - online"));

            alex.command("vanish");
            Await.until("Sam is told that Alex left", () -> sam.received("F1Alex is now offline"));
            sam.clearChat();
            sam.command("friend list");
            Await.until("Sam's list has Alex offline", () -> sam.received("F1Alex - offline"));
            Assertions.assertFalse(sam.received("F1Alex - online"), "Friends showed a vanished player as online");
            // Control: Bob can see Alex, so to him Alex never left.
            bob.command("friend list");
            Await.until("Bob's list has Alex online", () -> bob.received("F1Alex - online"));
            Assertions.assertFalse(bob.received("F1Alex is now offline"), "a friend who sees Alex was told they left");

            alex.command("vanish");
            Await.until("Sam is told that Alex is back", () -> sam.received("F1Alex is now online"));
            sam.clearChat();
            sam.command("friend list");
            Await.until("Sam's list has Alex online again", () -> sam.received("F1Alex - online"));
        }
    }

    /** Without the adapter Friends tells Sam about both the quit and the join. */
    @Test
    void aVanishedPlayersQuitAndJoinAreToldOnlyToFriendsWhoCanSeeThem() {
        try (TestClient bob = join("F2Bob"); TestClient sam = join("F2Sam")) {
            try (TestClient alex = join("F2Alex")) {
                befriend(sam, "F2Sam", alex, "F2Alex");
                befriend(bob, "F2Bob", alex, "F2Alex");
                alex.command("vanish");
                Await.until("Sam is told that Alex left", () -> sam.received("F2Alex is now offline"));
                sam.clearChat();
            }
            // Control: Bob can see Alex, so he hears of the real quit.
            Await.until("Bob is told that Alex quit", () -> bob.received("F2Alex is now offline"));
            Await.pause(SETTLE);
            Assertions.assertFalse(sam.received("F2Alex is now offline"), "Friends announced a vanished player's quit");

            try (TestClient alex = join("F2Alex")) {
                Await.until("Bob is told that Alex joined", () -> bob.received("F2Alex is now online"));
                Await.pause(SETTLE);
                Assertions.assertFalse(sam.received("F2Alex is now online"), "Friends announced a vanished player's join");
                sam.command("friend list");
                Await.until("Sam's list has Alex offline", () -> sam.received("F2Alex - offline"));
                Assertions.assertFalse(sam.received("F2Alex - online"), "Friends showed a vanished player as online");
                // Alex is told how many friends are online; that message proves Friends handled the join.
                Assertions.assertTrue(alex.received("friends are online"), "Friends did not greet Alex");
            }
        }
    }

    /**
     * Reappear-on-quit makes Alex visible before Friends chooses who hears of the quit. Unless Vanish
     * remembers that Alex quit vanished, Friends tells Sam a second time that Alex left. Alex is not
     * an op and is vanished from the console: ops hold the permission that bypasses reappear-on-quit.
     */
    @Test
    void aPlayerWhoReappearsOnQuitIsNotAnnouncedLeavingAgain() throws IOException {
        Path settings = LiveServer.vanishFolder().resolve("settings.yml");
        String original = Files.readString(settings, StandardCharsets.UTF_8);
        String reappearing = original.replace("  reappear-on-quit: false", "  reappear-on-quit: true");
        Assertions.assertNotEquals(original, reappearing, "settings.yml has no reappear-on-quit line");
        Files.writeString(settings, reappearing, StandardCharsets.UTF_8);
        server.console("vanish reload");
        server.awaitLog("Reloaded in", Await.TIMEOUT);
        try (TestClient bob = join("F3Bob"); TestClient sam = join("F3Sam")) {
            try (TestClient alex = join("F3Alex")) {
                befriend(sam, "F3Sam", alex, "F3Alex");
                befriend(bob, "F3Bob", alex, "F3Alex");
                server.console("vanish on F3Alex");
                Await.until("Sam is told that Alex left", () -> sam.received("F3Alex is now offline"));
                sam.clearChat();
            }
            // Control: Bob could see Alex, so he hears of the real quit.
            Await.until("Bob is told that Alex quit", () -> bob.received("F3Alex is now offline"));
            Await.pause(SETTLE);
            Assertions.assertFalse(sam.received("F3Alex is now offline"), "Friends announced the quit of a player who had vanished");
        } finally {
            // The other tests in this class share the server and expect the default.
            Files.writeString(settings, original, StandardCharsets.UTF_8);
            server.console("vanish reload");
            Await.pause(SETTLE);
        }
    }
}
