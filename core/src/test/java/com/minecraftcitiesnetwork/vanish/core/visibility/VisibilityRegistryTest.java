package com.minecraftcitiesnetwork.vanish.core.visibility;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VisibilityRegistryTest {

    private static final UUID VIEWER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TARGET = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Test
    void anEmptyRegistryHidesNobody() {
        Assertions.assertTrue(new VisibilityRegistry().nobodyHidden());
    }

    @Test
    void hidingRecordsThePairAndTheLowerCaseName() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        Assertions.assertTrue(registry.isHidden(VIEWER, TARGET));
        Assertions.assertEquals(Set.of(TARGET), registry.hiddenFrom(VIEWER));
        Assertions.assertEquals(Set.of("steve"), registry.hiddenNamesFor(VIEWER));
        Assertions.assertFalse(registry.nobodyHidden());
    }

    @Test
    void pairsHaveADirection() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        Assertions.assertFalse(registry.isHidden(TARGET, VIEWER));
    }

    @Test
    void showingRemovesThePair() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        registry.show(VIEWER, TARGET);
        Assertions.assertFalse(registry.isHidden(VIEWER, TARGET));
        Assertions.assertTrue(registry.nobodyHidden());
    }

    @Test
    void hidingTwiceIsUndoneByOneShow() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        registry.hide(VIEWER, TARGET, "Steve");
        registry.show(VIEWER, TARGET);
        Assertions.assertTrue(registry.nobodyHidden());
    }

    @Test
    void forgettingAPlayerRemovesThemAsViewerAndAsTarget() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        registry.hide(TARGET, OTHER, "Olive");
        registry.forgetPlayer(TARGET);
        Assertions.assertFalse(registry.isHidden(VIEWER, TARGET));
        Assertions.assertEquals(Set.of(), registry.hiddenFrom(TARGET));
        Assertions.assertTrue(registry.nobodyHidden());
    }

    @Test
    void theSnapshotListsEveryPairAndClearEmptiesIt() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        Assertions.assertEquals(Map.of(VIEWER, Set.of(TARGET)), registry.snapshot());
        registry.clear();
        Assertions.assertTrue(registry.nobodyHidden());
        Assertions.assertEquals(Map.of(), registry.snapshot());
    }

    @Test
    void anEntityResolvesToItsPlayerUntilUntracked() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.trackEntity(42, TARGET);
        Assertions.assertEquals(Optional.of(TARGET), registry.playerForEntity(42));
        registry.untrackEntity(42);
        Assertions.assertTrue(registry.playerForEntity(42).isEmpty());
    }
}
