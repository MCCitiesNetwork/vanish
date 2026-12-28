package com.minecraftcitiesnetwork.vanish.paper.module;

import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityPolicy;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Three online players for the tests of what adapters share: two who see vanished players, and one who does not. */
final class Viewers {

    static final UUID STAFF = UUID.fromString("00000000-0000-0000-0000-000000000001");
    static final UUID SEER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private Viewers() {
    }

    /** A checker for the three players, all online, over the given vanish state. */
    static @NotNull VisibilityChecker checker(@NotNull VanishedPlayers vanished) {
        Sessions sessions = new Sessions();
        sessions.put(STAFF, session(true));
        sessions.put(SEER, session(true));
        sessions.put(PLAYER, session(false));
        return new VisibilityChecker(vanished, sessions, () -> new VisibilityPolicy(false, true));
    }

    private static @NotNull Session session(boolean holdsSee) {
        return new Session(new PlayerAccess(true, 1, new ViewerAccess(holdsSee, 1)), false);
    }
}
