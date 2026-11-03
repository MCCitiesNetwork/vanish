package com.minecraftcitiesnetwork.vanish.paper.settings;

import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record CommandRestrictionSettings(
        @Setting("list") @Required @NotNull List<String> list,
        @Setting("use-as-whitelist") boolean useAsWhitelist
) {
    public CommandRestrictionSettings {
        list = List.copyOf(list);
    }
}
