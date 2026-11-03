package com.minecraftcitiesnetwork.vanish.paper.settings;

import com.minecraftcitiesnetwork.vanish.paper.config.ConfigFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;

/** Loads settings.yml. Blocking file IO: call it off the main thread except during onEnable. */
public final class SettingsLoader {

    public static final String FILE_NAME = "settings.yml";

    private SettingsLoader() {
    }

    public static @NotNull VanishSettings load(@NotNull Path dataFolder, @NotNull Logger logger) throws IOException {
        ConfigFiles.LoadedFile file = ConfigFiles.load(dataFolder, FILE_NAME, logger);
        VanishSettings settings;
        try {
            settings = file.operator().get(VanishSettings.class);
        } catch (RuntimeException ex) {
            // A record's compact constructor rejects a bad value with IllegalArgumentException. Wrap it
            // so callers handle one exception type for every kind of broken file.
            throw new IOException(FILE_NAME + " has an invalid value: " + ex.getMessage(), ex);
        }
        if (settings == null) {
            throw new IOException(FILE_NAME + " is empty");
        }
        return settings;
    }
}
