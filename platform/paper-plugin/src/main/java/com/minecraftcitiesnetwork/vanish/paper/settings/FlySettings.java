package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record FlySettings(
        @Setting("enable") boolean enable,
        @Setting("disable-on-reappear") boolean disableOnReappear
) {
}
