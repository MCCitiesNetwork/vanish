package com.minecraftcitiesnetwork.vanish.paper.reload;

/** The outcome of {@code /vanish reload}. */
public sealed interface ReloadResult {

    record Reloaded(long millis) implements ReloadResult {
    }

    /** A file failed to load; the previous settings and messages stay in use. */
    record Failed() implements ReloadResult {
    }
}
