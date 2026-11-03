package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/** Everything in settings.yml. Consumers read it through an {@code AtomicReference} at use time. */
@ConfigSerializable
public record VanishSettings(
        @Setting("state") @Required @NotNull StateSettings state,
        @Setting("layers") @Required @NotNull LayerSettings layers,
        @Setting("invisibility") @Required @NotNull InvisibilitySettings invisibility,
        @Setting("gameplay") @Required @NotNull GameplaySettings gameplay,
        @Setting("messages") @Required @NotNull MessageSettings messages,
        @Setting("restrictions") @Required @NotNull RestrictionSettings restrictions,
        @Setting("server-list") @Required @NotNull ServerListSettings serverList,
        @Setting("compatibility") @Required @NotNull CompatibilitySettings compatibility,
        @Setting("debug") boolean debug
) {
}
