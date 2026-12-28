package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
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
 * Test M4: the HomelandSecurity adapter with HomelandSecurity installed. It needs Docker, for
 * HomelandSecurity's database, and the HomelandSecurity jar in {@code live-tests/partners/}; without
 * the jar the class is skipped. Bob is an op, who sees vanished players, and is the control. Sam is
 * an officer through LuckPerms and nothing more, so Sam does not see them.
 */
@EnabledIfSystemProperty(named = HomelandSecurityLiveTest.HOMELAND_SECURITY_JAR_PROPERTY, matches = ".+",
        disabledReason = "No HomelandSecurity jar: put the one its build makes in live-tests/partners/")
class HomelandSecurityLiveTest {

    static final String HOMELAND_SECURITY_JAR_PROPERTY = "vanish.live.homelandsecurity";

    private static final Duration SETTLE = Duration.ofSeconds(2);
    private static final String WANTED_ONLINE = "Wanted player online";

    private static MariaDBContainer database;
    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        database = new MariaDBContainer("mariadb:10.11")
                .withDatabaseName("homeland_security").withUsername("homeland").withPassword("homeland");
        database.start();
        server = LiveServer.start(new LiveServer.Setup(List.of("H1Alex", "H1Bob", "H2Alex", "H2Bob"))
                .plugins(HOMELAND_SECURITY_JAR_PROPERTY, "vanish.live.worldedit", "vanish.live.worldguard", "vanish.live.luckperms")
                .files(Map.of("HomelandSecurity/config.yml", String.join("\n",
                        "mysql:", "  enabled: true", "  host: \"" + database.getHost() + "\"",
                        "  port: " + database.getFirstMappedPort(), "  database: \"homeland_security\"",
                        "  user: \"homeland\"", "  password: \"homeland\"", "  useSSL: false", ""))));
        server.awaitLog("Other plugins can now load HomelandSecurityApi.", Duration.ofMinutes(1));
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

    @Test
    void theAdapterHooksIntoHomelandSecurity() {
        server.awaitLog("Hooked into HomelandSecurity.", Duration.ofSeconds(5));
    }

    /** Without the adapter every officer is told that the vanished player came online. */
    @Test
    void aWantedPlayerWhoJoinsVanishedIsAnnouncedOnlyToOfficersWhoCanSeeThem() {
        try (TestClient bob = join("H1Bob"); TestClient sam = join("H1Sam")) {
            Await.pause(SETTLE);
            server.console("lp user H1Sam permission set homelandsecurity.officer true");
            try (TestClient alex = join("H1Alex")) {
                bob.command("hs admin wanted H1Alex add 3 45 1200 Robbery");
                Await.until("Alex is wanted", () -> bob.received("wanted level went from 0 to 3"));
            }
            Await.pause(SETTLE);
            sam.clearChat();
            try (TestClient alex = join("H1Alex")) {
                // Control: Sam is an officer, and is told of a visible wanted player.
                Await.until("Sam is told that Alex came online", () -> sam.received(WANTED_ONLINE));
                alex.command("vanish");
                Await.until("Sam sees nothing of Alex", () -> sam.seesNothingOf(alex));
            }
            Await.pause(SETTLE);
            sam.clearChat();
            bob.clearChat();
            try (TestClient alex = join("H1Alex")) {
                Await.until("Bob is told that Alex came online", () -> bob.received(WANTED_ONLINE));
                Await.pause(SETTLE);
                Assertions.assertTrue(sam.seesNothingOf(alex), "Alex did not join vanished");
                Assertions.assertFalse(sam.received(WANTED_ONLINE), "HomelandSecurity announced a vanished player");
            }
        }
    }

    /** Without the adapter /consent tells anyone that the vanished player is online. */
    @Test
    void aCommandAnswersAboutAVanishedPlayerAsAboutAnOfflineOne() {
        try (TestClient alex = join("H2Alex"); TestClient bob = join("H2Bob"); TestClient sam = join("H2Sam")) {
            sam.command("consent H2Alex");
            Await.until("Sam's /consent finds Alex", () -> sam.received("H2Alex has consent"));

            alex.command("vanish");
            Await.until("Sam sees nothing of Alex", () -> sam.seesNothingOf(alex));
            sam.clearChat();
            sam.command("consent H2Alex");
            Await.until("Sam is told that Alex is not online", () -> sam.received("H2Alex isn't online to check."));
            Assertions.assertFalse(sam.received("H2Alex has consent"), "/consent found a vanished player");
            bob.command("consent H2Alex");
            Await.until("Bob's /consent finds Alex", () -> bob.received("H2Alex has consent"));
        }
    }
}
