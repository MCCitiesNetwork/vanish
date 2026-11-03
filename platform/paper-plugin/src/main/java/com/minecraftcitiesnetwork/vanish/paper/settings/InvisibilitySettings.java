package com.minecraftcitiesnetwork.vanish.paper.settings;

import com.minecraftcitiesnetwork.vanish.core.chat.ChatSuffixRule;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record InvisibilitySettings(
        @Setting("disable-push") boolean disablePush,
        @Setting("set-sleeping-ignored") boolean setSleepingIgnored,
        @Setting("hide-advancements") boolean hideAdvancements,
        @Setting("disable-damage") boolean disableDamage,
        @Setting("post-reappear-damage-grace-seconds") long postReappearDamageGraceSeconds,
        @Setting("disable-hunger") boolean disableHunger,
        @Setting("disable-mob-target") boolean disableMobTarget,
        @Setting("allow-placing-on-vanished") boolean allowPlacingOnVanished,
        @Setting("disable-pressure-plates") boolean disablePressurePlates,
        @Setting("prevent-sculk-activation") boolean preventSculkActivation,
        @Setting("default-item-pickups") boolean defaultItemPickups,
        @Setting("open-chests-silently") boolean openChestsSilently,
        @Setting("night-vision") boolean nightVision,
        @Setting("switch-gamemode") boolean switchGamemode,
        @Setting("mark-as-spectators") boolean markAsSpectators,
        @Setting("require-chat-suffix") @Required @NotNull String requireChatSuffix,
        @Setting("vanish-commands") @Required @NotNull List<String> vanishCommands,
        @Setting("reappear-commands") @Required @NotNull List<String> reappearCommands,
        @Setting("custom-command-messages") @Required @NotNull Map<String, String> customCommandMessages
) {
    public InvisibilitySettings {
        postReappearDamageGraceSeconds = Math.max(0, postReappearDamageGraceSeconds);
        vanishCommands = List.copyOf(vanishCommands);
        reappearCommands = List.copyOf(reappearCommands);
        customCommandMessages = Map.copyOf(customCommandMessages);
    }

    public @NotNull ChatSuffixRule chatSuffixRule() {
        return ChatSuffixRule.fromSetting(this.requireChatSuffix);
    }
}
