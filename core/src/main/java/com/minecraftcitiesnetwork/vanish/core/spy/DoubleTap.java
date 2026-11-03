package com.minecraftcitiesnetwork.vanish.core.spy;

/** Two sneak releases close together switch a vanished player's game mode. */
public final class DoubleTap {

    public static final long WINDOW_MILLIS = 350;

    private DoubleTap() {
    }

    /** @param previousReleaseMillis the last release, or 0 if none */
    public static boolean isDoubleTap(long previousReleaseMillis, long nowMillis) {
        return previousReleaseMillis > 0 && nowMillis - previousReleaseMillis <= WINDOW_MILLIS;
    }
}
