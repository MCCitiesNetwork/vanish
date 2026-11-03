package com.minecraftcitiesnetwork.vanish.paper.command;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** The order of {@code /vanish list}: online players first, then names ignoring case. */
public final class ListOrder {

    private static final Comparator<ListEntry> ORDER = Comparator.comparing((ListEntry entry) -> !entry.online())
            .thenComparing(ListEntry::name, String.CASE_INSENSITIVE_ORDER);

    private ListOrder() {
    }

    public static @NotNull List<ListEntry> sorted(@NotNull Collection<ListEntry> entries) {
        return entries.stream().sorted(ORDER).toList();
    }
}
