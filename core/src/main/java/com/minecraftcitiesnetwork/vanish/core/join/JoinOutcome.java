package com.minecraftcitiesnetwork.vanish.core.join;

/**
 * @param vanished     whether the player joins vanished
 * @param save         whether the new state differs from the saved one and must be written
 * @param autoVanished whether auto-vanish vanished them, so {@code PlayerAutoVanishOnJoinEvent} fires
 * @param storageError whether to tell them their state could not be read
 */
public record JoinOutcome(boolean vanished, boolean save, boolean autoVanished, boolean storageError) {
}
