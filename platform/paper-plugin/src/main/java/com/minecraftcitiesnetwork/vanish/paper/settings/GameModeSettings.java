package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record GameModeSettings(
        @Setting("require-permission") boolean requirePermission,
        @Setting("reapply-on-join") boolean reapplyOnJoin,
        @Setting("reapply-on-world-change") boolean reapplyOnWorldChange,
        @Setting("always-apply-on-join-vanished") boolean alwaysApplyOnJoinVanished,
        @Setting("on-vanish") @Required @NotNull GameModeRule onVanish,
        @Setting("on-reappear") @Required @NotNull GameModeRule onReappear
) {
}
