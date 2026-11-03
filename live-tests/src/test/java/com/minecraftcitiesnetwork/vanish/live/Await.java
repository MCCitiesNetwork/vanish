package com.minecraftcitiesnetwork.vanish.live;

import java.time.Duration;
import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Assertions;

/** Polls a condition, because packets arrive on network threads after a command returns. */
final class Await {

    static final Duration TIMEOUT = Duration.ofSeconds(10);

    private Await() {
    }

    static void until(@NotNull String what, @NotNull BooleanSupplier condition) {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                Assertions.fail("Timed out after " + TIMEOUT.toSeconds() + "s waiting until " + what);
            }
            pause(Duration.ofMillis(50));
        }
    }

    /** Waits a fixed time, for checks that something does not happen. */
    static void pause(@NotNull Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            Assertions.fail("Interrupted");
        }
    }
}
