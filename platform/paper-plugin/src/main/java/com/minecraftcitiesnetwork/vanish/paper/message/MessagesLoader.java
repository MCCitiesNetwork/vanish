package com.minecraftcitiesnetwork.vanish.paper.message;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.paper.config.ConfigFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;

/** Loads messages.yml into the plugin's one {@link MessageContainer}. Blocking file IO. */
public final class MessagesLoader {

    public static final String FILE_NAME = "messages.yml";

    private MessagesLoader() {
    }

    /** Reads messages.yml with missing keys filled from the bundled file, without touching any container. */
    public static @NotNull ConfigurationNode read(@NotNull Path dataFolder, @NotNull Logger logger) throws IOException {
        ConfigFiles.LoadedFile file = ConfigFiles.load(dataFolder, FILE_NAME, logger);
        // The operator's node receives the merge, so their wording wins and the bundled file only
        // fills keys they lack. The merged node is never saved back to their file.
        file.operator().mergeFrom(file.bundled());
        return file.operator();
    }

    public static void load(@NotNull Path dataFolder, @NotNull Logger logger, @NotNull MessageContainer messages)
            throws IOException {
        messages.load(read(dataFolder, logger));
    }
}
