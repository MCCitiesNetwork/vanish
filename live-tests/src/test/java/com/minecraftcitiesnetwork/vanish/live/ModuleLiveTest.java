package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Spec section 3, "Modules", and test M1: every module installed, none of their plugins. */
class ModuleLiveTest {

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of("M1Alex"), Map.of());
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    @Test
    void eachModuleSaysItsPluginIsMissing() {
        for (String line : List.of("PlaceholderAPI is not installed; placeholderapi-adapter does nothing.",
                "Vault is not installed; vault-adapter does nothing.",
                "Namebook is not installed; namebook-adapter does nothing.")) {
            server.awaitLog(line, Duration.ofSeconds(5));
        }
    }

    @Test
    void vanishingStillWorksWithModulesInstalled() {
        try (TestClient alex = TestClient.connect("M1Alex", server.port());
             TestClient sam = TestClient.connect("M1Sam", server.port())) {
            Await.until("Sam sees Alex", () -> sam.sees(alex));
            alex.command("vanish");
            Await.until("Sam no longer sees Alex", () -> !sam.sees(alex));
        }
    }
}
