package com.minecraftcitiesnetwork.vanish.paper.config;

import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

class MissingKeysTest {

    private static ConfigurationNode yaml(String text) throws ConfigurateException {
        return YamlConfigurationLoader.builder().buildAndLoadString(text);
    }

    @Test
    void identicalFilesHaveNoMissingKeys() throws ConfigurateException {
        String text = "a: 1\nb:\n  c: 2\n";
        Assertions.assertEquals(List.of(), MissingKeys.find(yaml(text), yaml(text)));
    }

    @Test
    void aMissingNestedKeyIsReportedByItsDottedPath() throws ConfigurateException {
        Assertions.assertEquals(List.of("b.d"), MissingKeys.find(yaml("a: 1\nb:\n  c: 2\n  d: 3\n"), yaml("a: 1\nb:\n  c: 2\n")));
    }

    @Test
    void aMissingSectionIsReportedOnceNotPerChild() throws ConfigurateException {
        Assertions.assertEquals(List.of("b"), MissingKeys.find(yaml("a: 1\nb:\n  c: 2\n  d: 3\n"), yaml("a: 1\n")));
    }

    @Test
    void extraKeysInTheOperatorFileAreNotReported() throws ConfigurateException {
        Assertions.assertEquals(List.of(), MissingKeys.find(yaml("a: 1\n"), yaml("a: 1\nmine: 2\n")));
    }
}
