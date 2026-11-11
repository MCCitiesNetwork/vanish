package com.minecraftcitiesnetwork.vanish.core.state;

import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SessionsTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Session SESSION = new Session(new PlayerAccess(true, 1, new ViewerAccess(true, 1)), false);

    @Test
    void aSessionCanBeStoredUpdatedAndRemoved() {
        Sessions sessions = new Sessions();
        sessions.put(ALEX, SESSION);
        sessions.update(ALEX, session -> session.withUseLevel(4).withItemPickups(true));
        Session updated = sessions.get(ALEX).orElseThrow();
        Assertions.assertNotNull(updated);
        Assertions.assertEquals(4, updated.access().useLevel());
        Assertions.assertTrue(updated.itemPickups());
        sessions.remove(ALEX);
        Assertions.assertTrue(sessions.get(ALEX).isEmpty());
    }

    @Test
    void updatingAMissingSessionDoesNothing() {
        Sessions sessions = new Sessions();
        sessions.update(ALEX, session -> session.withUseLevel(4));
        Assertions.assertTrue(sessions.get(ALEX).isEmpty());
    }
}
