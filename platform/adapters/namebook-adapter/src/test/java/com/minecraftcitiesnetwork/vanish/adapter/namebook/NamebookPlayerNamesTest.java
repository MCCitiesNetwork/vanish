package com.minecraftcitiesnetwork.vanish.adapter.namebook;

import com.minecraftcitiesnetwork.namebook.api.Namebook;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class NamebookPlayerNamesTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");

    /** Knows one player, as Namebook's database would. */
    private static final class FakeNamebook implements Namebook {

        int lookups;

        @Override
        public CompletableFuture<Optional<String>> nameOf(UUID player) {
            this.lookups++;
            return CompletableFuture.completedFuture(ALEX.equals(player) ? Optional.of("Alex") : Optional.empty());
        }

        @Override
        public CompletableFuture<Optional<UUID>> uuidOf(String name) {
            this.lookups++;
            return CompletableFuture.completedFuture("alex".equalsIgnoreCase(name) ? Optional.of(ALEX) : Optional.empty());
        }

        @Override
        public CompletableFuture<Map<UUID, Optional<String>>> namesOf(Collection<UUID> players) {
            this.lookups++;
            Map<UUID, Optional<String>> names = new LinkedHashMap<>();
            for (UUID player : players) {
                names.put(player, ALEX.equals(player) ? Optional.of("Alex") : Optional.empty());
            }
            return CompletableFuture.completedFuture(names);
        }

        @Override
        public CompletableFuture<Map<String, Optional<UUID>>> uuidsOf(Collection<String> names) {
            throw new UnsupportedOperationException();
        }
    }

    @Test
    void lookupsGoToNamebook() {
        NamebookPlayerNames names = new NamebookPlayerNames(new FakeNamebook());
        Assertions.assertEquals(Optional.of("Alex"), names.nameOf(ALEX).join());
        Assertions.assertEquals(Optional.of(ALEX), names.uuidOf("ALEX").join());
        Assertions.assertEquals(Optional.of("Alex"), names.namesOf(List.of(ALEX)).join().get(ALEX));
    }

    @Test
    void aBlankNameIsUnknownWithoutAskingNamebook() {
        FakeNamebook namebook = new FakeNamebook();
        Assertions.assertEquals(Optional.empty(), new NamebookPlayerNames(namebook).uuidOf(" ").join());
        Assertions.assertEquals(0, namebook.lookups);
    }
}
