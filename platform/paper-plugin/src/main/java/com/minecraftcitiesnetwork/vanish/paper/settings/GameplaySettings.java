package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record GameplaySettings(
        @Setting("fly") @Required @NotNull FlySettings fly,
        @Setting("gamemode") @Required @NotNull GameModeSettings gamemode
) {
}
