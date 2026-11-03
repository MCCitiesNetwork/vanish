package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.cloudburstmc.math.vector.Vector3d;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.GameMode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Test M1: each adapter with its partner plugin installed. DiscordSRV runs without a bot token and
 * disables itself, so what it would send to Discord cannot be seen here; its adapter must unhook.
 */
class PartnerLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(2);
    private static final String VANISHED = "Vanished as ";

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(new LiveServer.Setup(List.of("M3Alex", "M4Alex", "M4Bob", "M5Alex", "M6Alex", "M7Alex"))
                .plugins("vanish.live.essentials", "vanish.live.libsdisguises", "vanish.live.openinv",
                        "vanish.live.discordsrv", "vanish.live.luckperms", "vanish.live.vault")
                .messages(Map.of("  vanished: '<prefix> <green>You are now vanished.'",
                        "  vanished: '" + VANISHED + "<vault_prefix><player>'")));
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
    void everyAdapterHooksIntoItsPlugin() {
        for (String partner : List.of("Essentials", "LibsDisguises", "OpenInv", "DiscordSRV", "Vault")) {
            server.awaitLog("Hooked into " + partner + ".", Duration.ofSeconds(5));
        }
    }

    @Test
    void anAdapterUnhooksWhenItsPluginIsDisabled() {
        // Without a bot token, DiscordSRV disables itself just after start-up.
        server.awaitLog("DiscordSRV was disabled; discordsrv-adapter unhooked.", Duration.ofSeconds(10));
    }

    /**
     * Essentials announces AFK changes unless the player is hidden in Essentials; that check ignores
     * Bukkit's visibility, so only the adapter's hidden flag keeps a vanished player quiet.
     */
    @Test
    void essentialsDoesNotAnnounceAVanishedPlayerGoingAfk() {
        try (TestClient alex = join("M3Alex"); TestClient sam = join("M3Sam"); TestClient lee = join("M3Lee")) {
            Await.until("Sam sees Alex", () -> sam.sees(alex));
            alex.command("vanish");
            Await.until("Alex is vanished", () -> alex.received(VANISHED));
            Await.pause(SETTLE);

            server.console("afk M3Lee");
            Await.until("Sam hears that Lee, the control, is AFK", () -> sam.received("M3Lee is now AFK"));
            // Essentials logs nothing for an announcement it holds back, so there is nothing to wait for.
            sam.clearChat();
            server.console("afk M3Alex");
            Await.pause(SETTLE);
            Assertions.assertFalse(sam.received("M3Alex is now AFK"), "Essentials announced a vanished player");
        }
    }

    /** Running /vanish takes an AFK player out of AFK, which Essentials would announce just before the vanish. */
    @Test
    void anAfkPlayerWhoVanishesIsNotAnnouncedLeavingAfk() {
        try (TestClient alex = join("M7Alex"); TestClient sam = join("M7Sam")) {
            Await.until("Sam sees Alex", () -> sam.sees(alex));
            server.console("afk M7Alex");
            Await.until("Sam hears Alex is AFK", () -> sam.received("M7Alex is now AFK"));
            sam.clearChat();
            alex.command("vanish");
            Await.until("Alex is vanished", () -> alex.received(VANISHED));
            Await.pause(SETTLE);
            Assertions.assertFalse(sam.received("M7Alex is no longer AFK"), "Essentials announced Alex leaving AFK while vanishing");
        }
    }

    @Test
    void aVanishedPlayerCannotBeDisguisedAndADisguisedOneCannotVanish() {
        try (TestClient alex = join("M4Alex"); TestClient bob = join("M4Bob")) {
            alex.command("vanish");
            Await.until("Alex is vanished", () -> alex.received(VANISHED));
            server.console("disguiseplayer M4Alex pig");
            server.awaitLog("Reappear before disguising.", Await.TIMEOUT);

            server.console("disguiseplayer M4Bob cow");
            Await.pause(SETTLE);
            bob.command("vanish");
            Await.until("Bob is told to undisguise", () -> bob.received("Undisguise before vanishing."));
            Assertions.assertFalse(bob.received(VANISHED), "a disguised player vanished");
        }
    }

    @Test
    void openInvOpensAVanishedPlayersChestSilently() {
        try (TestClient alex = join("M6Alex"); TestClient pat = join("M6Pat")) {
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
            // OpenInv, not Vanish's own silent chest, opened it: Vanish's would have made Alex a spectator.
            Assertions.assertEquals(GameMode.SURVIVAL, alex.ownGameMode(), "Vanish's own silent chest ran alongside OpenInv");
            alex.closeScreen();
        }
    }

    @Test
    void theVaultPrefixTagShowsTheLuckPermsPrefix() {
        try (TestClient alex = join("M5Alex")) {
            Await.pause(SETTLE);
            server.console("lp user M5Alex meta setprefix 100 \"&c[Admin] \"");
            server.awaitLog("M5Alex", Await.TIMEOUT);
            Await.pause(SETTLE);
            alex.command("vanish");
            Await.until("Alex's message carries the prefix", () -> alex.received(VANISHED + "[Admin] M5Alex"));
        }
    }
}
