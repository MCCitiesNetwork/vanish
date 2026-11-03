package com.minecraftcitiesnetwork.vanish.paper;

import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.config.ConfigFiles;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

class PermissionsDeclaredTest {

    private static final int FEWEST_EXPECTED_NODES = 25;

    @Test
    void everyPermissionNodeIsDeclaredWithADescriptionAndDefault() throws IOException, IllegalAccessException {
        String text = ConfigFiles.bundledText("paper-plugin.yml");
        ConfigurationNode root = YamlConfigurationLoader.builder()
                .source(() -> new BufferedReader(new StringReader(text)))
                .build()
                .load();
        for (String node : nodes()) {
            ConfigurationNode declared = root.node("permissions", node);
            Assertions.assertFalse(declared.virtual(), node + " is checked but not declared in paper-plugin.yml");
            Assertions.assertNotNull(declared.node("description").getString(), node + " has no description");
            Assertions.assertNotNull(declared.node("default").getString(), node + " has no default");
        }
    }

    private static List<String> nodes() throws IllegalAccessException {
        List<String> nodes = new ArrayList<>();
        for (Field field : Permissions.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == String.class
                    && !field.getName().endsWith("_PREFIX")) {
                nodes.add((String) field.get(null));
            }
        }
        Assertions.assertTrue(nodes.size() >= FEWEST_EXPECTED_NODES, "reflection found " + nodes.size() + " nodes");
        return nodes;
    }
}
