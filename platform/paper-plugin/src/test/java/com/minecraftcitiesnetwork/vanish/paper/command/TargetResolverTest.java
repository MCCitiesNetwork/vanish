package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.vanish.paper.names.ServerCachePlayerNames;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class TargetResolverTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID CASEY = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private final ServerCachePlayerNames names = new ServerCachePlayerNames(
            name -> name.equalsIgnoreCase("Casey") ? Optional.of(CASEY) : Optional.empty(),
            id -> id.equals(CASEY) ? Optional.of("Casey") : Optional.empty());
    private final TargetResolver resolver = new TargetResolver(
            name -> name.equalsIgnoreCase("Alex") ? Optional.of(new Target.Online(ALEX, "Alex")) : Optional.empty(),
            id -> id.equals(ALEX) ? Optional.of(new Target.Online(ALEX, "Alex")) : Optional.empty(),
            () -> this.names);

    @Test
    void anOnlinePlayerIsFoundByName() {
        Assertions.assertEquals(new Target.Online(ALEX, "Alex"), this.resolver.resolve("alex").join());
    }

    @Test
    void anOfflinePlayerIsFoundThroughTheNameLookup() {
        Assertions.assertEquals(new Target.Offline(CASEY, "Casey"), this.resolver.resolve("Casey").join());
    }

    @Test
    void aFullUuidFindsAnOfflinePlayerAndTheirName() {
        Assertions.assertEquals(new Target.Offline(CASEY, "Casey"), this.resolver.resolve(CASEY.toString()).join());
    }

    @Test
    void aFullUuidOfAnOnlinePlayerFindsThemOnline() {
        Assertions.assertEquals(new Target.Online(ALEX, "Alex"), this.resolver.resolve(ALEX.toString()).join());
    }

    @Test
    void blankInputIsUnknownWithoutALookup() {
        TargetResolver failingLookups = new TargetResolver(name -> Optional.empty(), id -> Optional.empty(), () -> {
            throw new AssertionError("a blank name must not be looked up");
        });
        Assertions.assertEquals(new Target.Unknown(""), failingLookups.resolve("").join());
        Assertions.assertEquals(new Target.Unknown(" "), failingLookups.resolve(" ").join());
    }

    @Test
    void anUnknownNameIsReported() {
        Assertions.assertEquals(new Target.Unknown("Nobody"), this.resolver.resolve("Nobody").join());
    }
}
