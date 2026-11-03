package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record ServerListSettings(
        @Setting("adjust-online-count") boolean adjustOnlineCount,
        @Setting("adjust-player-sample") boolean adjustPlayerSample
) {
}
