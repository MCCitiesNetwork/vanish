package com.minecraftcitiesnetwork.vanish.paper.command;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ListOrderTest {

    private static ListEntry entry(String name, boolean online) {
        return new ListEntry(UUID.nameUUIDFromBytes(name.getBytes()), name, online, online ? null : Instant.EPOCH);
    }

    @Test
    void onlinePlayersComeFirstThenNamesIgnoringCase() {
        List<ListEntry> sorted = ListOrder.sorted(List.of(entry("zed", false), entry("Bea", true), entry("amy", false), entry("Cat", true)));
        Assertions.assertEquals(List.of("Bea", "Cat", "amy", "zed"), sorted.stream().map(ListEntry::name).toList());
    }
}
