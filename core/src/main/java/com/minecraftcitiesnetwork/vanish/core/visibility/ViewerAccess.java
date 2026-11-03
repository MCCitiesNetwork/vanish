package com.minecraftcitiesnetwork.vanish.core.visibility;

/** What a viewer holds: the bare see permission, and their see level when layers are on. */
public record ViewerAccess(boolean holdsSee, int seeLevel) {
}
