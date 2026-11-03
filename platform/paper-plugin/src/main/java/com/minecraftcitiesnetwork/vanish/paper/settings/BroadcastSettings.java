package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record BroadcastSettings(
        @Setting("fake-quit-on-vanish") boolean fakeQuitOnVanish,
        @Setting("fake-join-on-reappear") boolean fakeJoinOnReappear,
        @Setting("audience") @Required @NotNull String audience,
        @Setting("staff-separate-message") boolean staffSeparateMessage
) {
    public BroadcastSettings {
        // Parsed here so a typo fails the load instead of the first broadcast.
        BroadcastAudience.fromSetting(audience);
    }

    public @NotNull BroadcastAudience audienceType() {
        return BroadcastAudience.fromSetting(this.audience);
    }
}
