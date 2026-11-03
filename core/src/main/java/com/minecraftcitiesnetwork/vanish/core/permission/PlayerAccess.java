package com.minecraftcitiesnetwork.vanish.core.permission;

import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import org.jetbrains.annotations.NotNull;

/**
 * What a player's permissions allow, worked out when their session starts.
 *
 * @param mayVanish whether they may vanish at all: the toggle permission, or a use level with layers on
 * @param useLevel  their use level: who may see them while vanished
 * @param viewer    what they may see
 */
public record PlayerAccess(boolean mayVanish, int useLevel, @NotNull ViewerAccess viewer) {
}
