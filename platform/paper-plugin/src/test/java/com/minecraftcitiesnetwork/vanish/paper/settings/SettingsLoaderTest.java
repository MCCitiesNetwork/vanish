package com.minecraftcitiesnetwork.vanish.paper.settings;

import com.minecraftcitiesnetwork.vanish.core.chat.ChatSuffixRule;
import com.minecraftcitiesnetwork.vanish.paper.config.ConfigFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsLoaderTest {

    private static final Logger LOGGER = Logger.getLogger(SettingsLoaderTest.class.getName());

    private static void writeBundledWith(Path dataFolder, String from, String to) throws IOException {
        String text = ConfigFiles.bundledText(SettingsLoader.FILE_NAME);
        Assertions.assertTrue(text.contains(from), "the bundled settings.yml no longer contains: " + from);
        Files.writeString(dataFolder.resolve(SettingsLoader.FILE_NAME), text.replace(from, to), StandardCharsets.UTF_8);
    }

    @Test
    void theBundledSettingsParse(@TempDir Path dataFolder) throws IOException {
        VanishSettings settings = SettingsLoader.load(dataFolder, LOGGER);
        Assertions.assertEquals(100, settings.layers().maxLevel());
        Assertions.assertTrue(settings.state().checkPermissionOnLogin());
        Assertions.assertEquals(BroadcastAudience.EVERYONE, settings.messages().broadcast().audienceType());
        Assertions.assertInstanceOf(ChatSuffixRule.Off.class, settings.invisibility().chatSuffixRule());
        Assertions.assertEquals("KEEP", settings.gameplay().gamemode().onVanish().forWorld("world"));
        Assertions.assertFalse(settings.debug());
    }

    @Test
    void aMaxLevelOfZeroUsesTheDefault(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "max-level: 100", "max-level: 0");
        Assertions.assertEquals(100, SettingsLoader.load(dataFolder, LOGGER).layers().maxLevel());
    }

    @Test
    void aNegativeGracePeriodIsClampedToZero(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "post-reappear-damage-grace-seconds: 0", "post-reappear-damage-grace-seconds: -5");
        Assertions.assertEquals(0, SettingsLoader.load(dataFolder, LOGGER).invisibility().postReappearDamageGraceSeconds());
    }

    @Test
    void aPerWorldGameModeOverridesTheDefault(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "on-vanish: { default: KEEP, worlds: {} }",
                "on-vanish: { default: KEEP, worlds: { creative_world: creative } }");
        GameModeRule rule = SettingsLoader.load(dataFolder, LOGGER).gameplay().gamemode().onVanish();
        Assertions.assertEquals("CREATIVE", rule.forWorld("creative_world"));
        Assertions.assertEquals("KEEP", rule.forWorld("world"));
    }

    @Test
    void anUnknownGameModeFailsTheLoad(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "on-vanish: { default: KEEP, worlds: {} }", "on-vanish: { default: FLYING, worlds: {} }");
        Assertions.assertThrows(IOException.class, () -> SettingsLoader.load(dataFolder, LOGGER));
    }

    @Test
    void anUnknownAudienceFailsTheLoad(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "audience: everyone", "audience: everybody");
        Assertions.assertThrows(IOException.class, () -> SettingsLoader.load(dataFolder, LOGGER));
    }

    @Test
    void aMissingRequiredListFailsTheLoad(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "  vanish-commands: []\n", "");
        Assertions.assertThrows(IOException.class, () -> SettingsLoader.load(dataFolder, LOGGER));
    }

    @Test
    void anInvalidWhitelistRegexFailsTheLoad(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "  tab-complete-whitelist: []", "  tab-complete-whitelist: [\"/plot (\"]");
        Assertions.assertThrows(IOException.class, () -> SettingsLoader.load(dataFolder, LOGGER));
    }
}
