package com.minecraftcitiesnetwork.vanish.paper.settings;

import com.minecraftcitiesnetwork.vanish.core.suggestion.BufferWhitelist;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record CompatibilitySettings(
        @Setting("tab-complete-whitelist") @Required @NotNull List<String> tabCompleteWhitelist
) {
    public CompatibilitySettings {
        tabCompleteWhitelist = List.copyOf(tabCompleteWhitelist);
        // Compiled here so a bad regex fails the load, not every suggestion afterwards.
        BufferWhitelist.of(tabCompleteWhitelist);
    }

    public @NotNull BufferWhitelist whitelist() {
        return BufferWhitelist.of(this.tabCompleteWhitelist);
    }
}
