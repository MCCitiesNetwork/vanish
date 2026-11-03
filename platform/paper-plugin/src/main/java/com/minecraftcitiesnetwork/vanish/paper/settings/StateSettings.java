package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record StateSettings(
        @Setting("auto-vanish-on-join") boolean autoVanishOnJoin,
        @Setting("check-permission-on-login") boolean checkPermissionOnLogin,
        @Setting("check-permission-on-quit") boolean checkPermissionOnQuit,
        @Setting("check-permission-on-world-change") boolean checkPermissionOnWorldChange,
        @Setting("reappear-on-quit") boolean reappearOnQuit,
        @Setting("reappear-on-world-change") boolean reappearOnWorldChange
) {
}
