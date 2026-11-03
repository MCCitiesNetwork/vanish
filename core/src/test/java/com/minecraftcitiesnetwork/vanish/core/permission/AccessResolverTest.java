package com.minecraftcitiesnetwork.vanish.core.permission;

import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class AccessResolverTest {

    @Test
    void withLayersOffTheBarePermissionsDecide() {
        Set<String> held = Set.of(Permissions.COMMAND_TOGGLE, Permissions.SEE);
        Assertions.assertEquals(new PlayerAccess(true, 1, new ViewerAccess(true, 1)),
                AccessResolver.resolve(held::contains, false, 100));
    }

    @Test
    void withLayersOffHoldingNothingGivesNoAccess() {
        Assertions.assertEquals(new PlayerAccess(false, 0, new ViewerAccess(false, 0)),
                AccessResolver.resolve(node -> false, false, 100));
    }

    @Test
    void withLayersOnAUseLevelAloneLetsAPlayerVanish() {
        Set<String> held = Set.of("vanish.use.level5");
        PlayerAccess access = AccessResolver.resolve(held::contains, true, 100);
        Assertions.assertTrue(access.mayVanish());
        Assertions.assertEquals(5, access.useLevel());
    }

    @Test
    void withLayersOnASeeLevelSetsTheViewersLevel() {
        Set<String> held = Set.of("vanish.see.level7");
        Assertions.assertEquals(new ViewerAccess(false, 7), AccessResolver.resolve(held::contains, true, 100).viewer());
    }

    @Test
    void withLayersOnTheBareTogglePermissionIsUseLevelOne() {
        Set<String> held = Set.of(Permissions.COMMAND_TOGGLE);
        Assertions.assertEquals(1, AccessResolver.resolve(held::contains, true, 100).useLevel());
    }
}
