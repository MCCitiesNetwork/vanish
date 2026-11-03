package com.minecraftcitiesnetwork.vanish.paper.reload;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.message.MessagesLoader;
import com.minecraftcitiesnetwork.vanish.paper.settings.SettingsLoader;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.spongepowered.configurate.ConfigurationNode;

class ReloadServiceTest {

    private static final Logger LOGGER = Logger.getLogger(ReloadServiceTest.class.getName());
    private static final long FIVE_MILLIS = 5_000_000L;

    @TempDir
    Path dataFolder;

    private final AtomicReference<VanishSettings> settings = new AtomicReference<>();
    private final MessageContainer messages = new MessageContainer();
    private final AtomicBoolean applied = new AtomicBoolean();
    private final AtomicLong clock = new AtomicLong();

    private ReloadService service(ReloadService.Loader<VanishSettings> settingsLoader,
                                  ReloadService.Loader<ConfigurationNode> messagesLoader) {
        return new ReloadService(settingsLoader, messagesLoader, this.settings, this.messages,
                () -> this.applied.set(true), Runnable::run, Runnable::run, LOGGER, () -> this.clock.getAndAdd(FIVE_MILLIS));
    }

    @Test
    void aSuccessfulReloadSwapsEverythingAndReportsTheTime() throws IOException {
        VanishSettings fresh = SettingsLoader.load(this.dataFolder, LOGGER);
        ConfigurationNode freshMessages = MessagesLoader.read(this.dataFolder, LOGGER);

        ReloadResult result = service(() -> fresh, () -> freshMessages).reload().join();

        Assertions.assertEquals(new ReloadResult.Reloaded(5), result);
        Assertions.assertSame(fresh, this.settings.get());
        Assertions.assertNotEquals(MessageKeys.COMMON_NO_PERMISSION,
                this.messages.miniMessageFormattedFor(MessageKeys.COMMON_NO_PERMISSION));
        Assertions.assertTrue(this.applied.get());
    }

    @Test
    void aFailedReloadKeepsTheOldSettingsAndMessages() throws IOException {
        VanishSettings old = SettingsLoader.load(this.dataFolder, LOGGER);
        this.settings.set(old);
        this.messages.setMessage(MessageKeys.COMMON_NO_PERMISSION, "old wording");

        ReloadResult result = service(() -> {
            throw new IOException("settings.yml has an invalid value");
        }, () -> MessagesLoader.read(this.dataFolder, LOGGER)).reload().join();

        Assertions.assertEquals(new ReloadResult.Failed(), result);
        Assertions.assertSame(old, this.settings.get());
        Assertions.assertEquals("old wording", this.messages.miniMessageFormattedFor(MessageKeys.COMMON_NO_PERMISSION));
        Assertions.assertFalse(this.applied.get());
    }
}
