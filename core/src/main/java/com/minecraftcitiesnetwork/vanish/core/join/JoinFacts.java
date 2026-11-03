package com.minecraftcitiesnetwork.vanish.core.join;

import org.jetbrains.annotations.Nullable;

/**
 * Everything the join decision needs.
 *
 * @param pending the state read during configuration, or null if none was read
 */
public record JoinFacts(@Nullable PendingState pending, boolean mayVanish, boolean holdsJoinVanished,
                        boolean checkPermissionOnLogin, boolean autoVanishOnJoin) {
}
