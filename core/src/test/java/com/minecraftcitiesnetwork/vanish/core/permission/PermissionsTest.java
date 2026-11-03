package com.minecraftcitiesnetwork.vanish.core.permission;

import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PermissionsTest {

    @Test
    void levelNodesCoverUseSeeAndSetlevelUpToTheMaximum() {
        Assertions.assertEquals(List.of(
                "vanish.use.level1", "vanish.use.level2",
                "vanish.see.level1", "vanish.see.level2",
                "vanish.command.setlevel.1", "vanish.command.setlevel.2"), Permissions.levelNodes(2));
    }
}
