package com.minecraftcitiesnetwork.vanish.paper.config;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.NodeStyle;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

/**
 * Loads an operator-editable file. The bundled copy is written only when the operator has none, and
 * the operator's file is never saved back: re-saving through Configurate would strip their comments.
 */
public final class ConfigFiles {

    private static final String DEFAULTS_FOLDER = "defaults";

    private ConfigFiles() {
    }

    public static @NotNull LoadedFile load(@NotNull Path dataFolder, @NotNull String name, @NotNull Logger logger)
            throws IOException {
        String bundledText = bundledText(name);
        Path defaults = dataFolder.resolve(DEFAULTS_FOLDER);
        Files.createDirectories(defaults);
        // Rewritten every start so `diff defaults/<name> <name>` shows what a new version added.
        Files.writeString(defaults.resolve(name), bundledText, StandardCharsets.UTF_8);
        Path file = dataFolder.resolve(name);
        if (Files.notExists(file)) {
            Files.writeString(file, bundledText, StandardCharsets.UTF_8);
        }
        ConfigurationNode operator = YamlConfigurationLoader.builder()
                .path(file)
                .nodeStyle(NodeStyle.BLOCK)
                .build()
                .load();
        ConfigurationNode bundled = YamlConfigurationLoader.builder()
                .source(() -> new BufferedReader(new StringReader(bundledText)))
                .nodeStyle(NodeStyle.BLOCK)
                .build()
                .load();
        List<String> missing = MissingKeys.find(bundled, operator);
        if (!missing.isEmpty()) {
            logger.warning(name + " lacks keys this version added: " + String.join(", ", missing)
                    + ". Compare it with " + DEFAULTS_FOLDER + "/" + name + ".");
        }
        return new LoadedFile(operator, bundled);
    }

    public static @NotNull String bundledText(@NotNull String name) throws IOException {
        try (InputStream stream = ConfigFiles.class.getResourceAsStream("/" + name)) {
            if (stream == null) {
                throw new IOException(name + " is missing from the plugin jar");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** The operator's file as loaded, and the bundled default for comparison or merging. */
    public record LoadedFile(@NotNull ConfigurationNode operator, @NotNull ConfigurationNode bundled) {
    }
}
