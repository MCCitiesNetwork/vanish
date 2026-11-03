package com.minecraftcitiesnetwork.vanish.paper.message;

import org.jetbrains.annotations.NotNull;

/** The values the built-in tags show for one player. */
public record SubjectStats(@NotNull String name, int ping, double tps, double health, double maxHealth, int useLevel,
                           int seeLevel) {
}
