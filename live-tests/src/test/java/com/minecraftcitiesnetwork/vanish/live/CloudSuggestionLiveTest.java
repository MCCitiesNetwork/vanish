package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Test T1: a hidden name is never suggested, whichever way a plugin suggests names. The companion's
 * commands suggest every online name unfiltered, through Cloud's Brigadier manager, Cloud's legacy
 * manager with asynchronous completions, and a plain Bukkit command.
 */
class CloudSuggestionLiveTest {

    private static final String ALEX = "T1Alex";
    private static final String LEE = "T1Lee";

    /** One way of asking for names, and what a suggestion for a player looks like in it. */
    private record Form(String typed, Function<String, String> shown, boolean tooltip) {

        static Form of(String typed) {
            return new Form(typed, name -> name, false);
        }
    }

    private static final List<Form> FORMS = List.of(
            Form.of("/vtcloud player T1"),
            Form.of("/vtcloud offline T1"),
            Form.of("/vtcloud selector T1"),
            Form.of("/vtcloud custom T1"),
            new Form("/vtcloud team team:T1", name -> "team:" + name, false),
            new Form("/vtcloud tooltip ", name -> "Wave at " + name, true),
            Form.of("/vtcloudasync player T1"),
            Form.of("/vtcloudasync custom T1"),
            Form.of("/vtbukkit T1"));

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        // Nobody sees vanished players, ops included, and ops bypass vanilla's own suggestion filter.
        server = LiveServer.start(List.of(ALEX, "T1Op"), Map.of("  see-permission-enabled: true", "  see-permission-enabled: false"));
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    @Test
    void noFormOffersAVanishedNameToAnOpOrANonOp() {
        try (TestClient alex = TestClient.connect(ALEX, server.port());
             TestClient op = TestClient.connect("T1Op", server.port());
             TestClient sam = TestClient.connect("T1Sam", server.port());
             TestClient lee = TestClient.connect(LEE, server.port())) {
            Await.until("Sam sees Lee, the control", () -> sam.sees(lee));
            for (TestClient viewer : List.of(op, sam)) {
                for (Form form : FORMS) {
                    Await.until(viewer.name() + " is offered Alex by " + form.typed() + " before the vanish",
                            () -> offered(viewer, form).contains(form.shown().apply(ALEX)));
                }
            }
            alex.command("vanish");
            Await.until("the op sees nothing of Alex", () -> op.seesNothingOf(alex));
            Await.until("Sam sees nothing of Alex", () -> sam.seesNothingOf(alex));

            List<String> leaks = new ArrayList<>();
            for (TestClient viewer : List.of(op, sam)) {
                for (Form form : FORMS) {
                    List<String> offered = offered(viewer, form);
                    Assertions.assertTrue(offered.contains(form.shown().apply(LEE)),
                            "the control is missing from " + form.typed() + " for " + viewer.name() + ", so it proves nothing: " + offered);
                    if (offered.contains(form.shown().apply(ALEX))) {
                        leaks.add(viewer.name() + " via " + form.typed() + ": " + offered);
                    }
                }
            }
            Assertions.assertEquals(List.of(), leaks, "a vanished name was suggested");
        }
    }

    private static List<String> offered(TestClient viewer, Form form) {
        return form.tooltip() ? viewer.suggestionTooltips(form.typed()) : viewer.suggestions(form.typed());
    }
}
