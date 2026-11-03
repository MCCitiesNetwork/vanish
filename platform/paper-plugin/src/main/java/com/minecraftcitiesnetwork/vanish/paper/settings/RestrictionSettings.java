package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record RestrictionSettings(
        @Setting("prevent-hitting-entities") boolean preventHittingEntities,
        @Setting("prevent-dropping-items") boolean preventDroppingItems,
        @Setting("prevent-block-breaking") boolean preventBlockBreaking,
        @Setting("prevent-block-placing") boolean preventBlockPlacing,
        @Setting("prevent-interact") boolean preventInteract,
        @Setting("prevent-own-inventory") boolean preventOwnInventory,
        @Setting("prevent-other-inventory") boolean preventOtherInventory,
        @Setting("prevent-creative-grab") boolean preventCreativeGrab,
        @Setting("prevent-spectator-teleport") boolean preventSpectatorTeleport,
        @Setting("commands") @Required @NotNull CommandRestrictionSettings commands
) {
}
