package com.minecraftcitiesnetwork.vanish.paper.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFilesTest {

    private static final Logger LOGGER = Logger.getLogger(ConfigFilesTest.class.getName());

    @Test
    void theBundledFileIsCopiedWhenTheOperatorHasNone(@TempDir Path dataFolder) throws IOException {
        ConfigFiles.load(dataFolder, "sample.yml", LOGGER);
        Assertions.assertEquals(ConfigFiles.bundledText("sample.yml"),
                Files.readString(dataFolder.resolve("sample.yml"), StandardCharsets.UTF_8));
    }

    @Test
    void theOperatorFileIsNeverOverwritten(@TempDir Path dataFolder) throws IOException {
        Files.writeString(dataFolder.resolve("sample.yml"), "# mine\ntop: 5\n", StandardCharsets.UTF_8);
        ConfigFiles.LoadedFile file = ConfigFiles.load(dataFolder, "sample.yml", LOGGER);
        Assertions.assertEquals("# mine\ntop: 5\n", Files.readString(dataFolder.resolve("sample.yml"), StandardCharsets.UTF_8));
        Assertions.assertEquals(5, file.operator().node("top").getInt());
    }

    @Test
    void theDefaultsCopyIsRewrittenOnEveryLoad(@TempDir Path dataFolder) throws IOException {
        Files.createDirectories(dataFolder.resolve("defaults"));
        Files.writeString(dataFolder.resolve("defaults").resolve("sample.yml"), "stale: true\n", StandardCharsets.UTF_8);
        ConfigFiles.load(dataFolder, "sample.yml", LOGGER);
        Assertions.assertEquals(ConfigFiles.bundledText("sample.yml"),
                Files.readString(dataFolder.resolve("defaults").resolve("sample.yml"), StandardCharsets.UTF_8));
    }

    @Test
    void theBundledNodeIsReturnedForMerging(@TempDir Path dataFolder) throws IOException {
        Files.writeString(dataFolder.resolve("sample.yml"), "top: 5\n", StandardCharsets.UTF_8);
        ConfigFiles.LoadedFile file = ConfigFiles.load(dataFolder, "sample.yml", LOGGER);
        Assertions.assertEquals("text", file.bundled().node("section", "nested", "deep").getString());
    }

    @Test
    void aFileMissingFromTheJarFailsTheLoad(@TempDir Path dataFolder) {
        Assertions.assertThrows(IOException.class, () -> ConfigFiles.load(dataFolder, "absent.yml", LOGGER));
    }
}
