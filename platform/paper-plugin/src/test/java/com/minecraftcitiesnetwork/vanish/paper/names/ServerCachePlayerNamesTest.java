package com.minecraftcitiesnetwork.vanish.paper.names;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ServerCachePlayerNamesTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID UNKNOWN = UUID.fromString("00000000-0000-0000-0000-000000000009");

    private final PlayerNames names = new ServerCachePlayerNames(
            name -> name.equalsIgnoreCase("Alex") ? Optional.of(ALEX) : Optional.empty(),
            uuid -> uuid.equals(ALEX) ? Optional.of("Alex") : Optional.empty());

    @Test
    void aCachedNameResolvesToItsUuid() {
        Assertions.assertEquals(Optional.of(ALEX), this.names.uuidOf("alex").join());
    }

    @Test
    void anUncachedNameIsUnknown() {
        Assertions.assertEquals(Optional.empty(), this.names.uuidOf("Nobody").join());
    }

    @Test
    void aBlankNameIsUnknownWithoutAskingTheServer() {
        PlayerNames strict = new ServerCachePlayerNames(name -> {
            throw new IllegalArgumentException("Name cannot be empty");
        }, uuid -> Optional.empty());
        Assertions.assertEquals(Optional.empty(), strict.uuidOf("").join());
        Assertions.assertEquals(Optional.empty(), strict.uuidOf("  ").join());
    }

    @Test
    void aKnownUuidResolvesToItsName() {
        Assertions.assertEquals(Optional.of("Alex"), this.names.nameOf(ALEX).join());
    }

    @Test
    void aBulkLookupReturnsEveryRequestedUuidInOrder() {
        Map<UUID, Optional<String>> expected = new LinkedHashMap<>();
        expected.put(UNKNOWN, Optional.empty());
        expected.put(ALEX, Optional.of("Alex"));
        Map<UUID, Optional<String>> result = this.names.namesOf(List.of(UNKNOWN, ALEX)).join();
        Assertions.assertEquals(expected, result);
        Assertions.assertEquals(List.of(UNKNOWN, ALEX), List.copyOf(result.keySet()));
    }
}
