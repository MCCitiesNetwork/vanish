package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record LayerSettings(
        @Setting("enabled") boolean enabled,
        @Setting("see-permission-enabled") boolean seePermissionEnabled,
        @Setting("max-level") int maxLevel,
        @Setting("strict-setlevel-permissions") boolean strictSetlevelPermissions,
        @Setting("hide-invisible-in-commands") boolean hideInvisibleInCommands
) {
    private static final int DEFAULT_MAX_LEVEL = 100;

    public LayerSettings {
        // An absent primitive key deserialises to 0, so 0 or less means "use the default".
        if (maxLevel <= 0) {
            maxLevel = DEFAULT_MAX_LEVEL;
        }
    }
}
