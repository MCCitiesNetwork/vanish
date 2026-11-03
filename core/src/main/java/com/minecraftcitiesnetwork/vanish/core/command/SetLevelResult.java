package com.minecraftcitiesnetwork.vanish.core.command;

/** The outcome of {@code /vanish setlevel}. */
public sealed interface SetLevelResult {

    record Accepted(int level) implements SetLevelResult {
    }

    record LayersDisabled() implements SetLevelResult {
    }

    record NotVanished() implements SetLevelResult {
    }

    record Invalid(int maxLevel) implements SetLevelResult {
    }

    record Denied(int level) implements SetLevelResult {
    }
}
