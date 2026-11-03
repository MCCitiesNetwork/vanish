package com.minecraftcitiesnetwork.vanish.core.visibility;

/** The server-wide settings that decide how visibility is worked out. */
public record VisibilityPolicy(boolean layersEnabled, boolean seePermissionEnabled) {
}
