package com.minecraftcitiesnetwork.vanish.adapter.discordsrv;

/** When Discord hears a fake leave or join. */
final class FakeAnnouncement {

    private FakeAnnouncement() {
    }

    /** @param enabled {@code fake-quit-on-vanish} or {@code fake-join-on-reappear} */
    static boolean shouldSend(boolean silent, boolean enabled) {
        return enabled && !silent;
    }
}
