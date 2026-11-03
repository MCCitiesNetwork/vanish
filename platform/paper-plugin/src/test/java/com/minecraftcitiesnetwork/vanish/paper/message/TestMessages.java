package com.minecraftcitiesnetwork.vanish.paper.message;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.paper.config.ConfigFiles;
import com.minecraftcitiesnetwork.vanish.paper.config.MissingKeys;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

/** The shipped messages.yml, loaded from the classpath. */
final class TestMessages {

    private TestMessages() {
    }

    static @NotNull ConfigurationNode shippedNode() throws IOException {
        String text = ConfigFiles.bundledText(MessagesLoader.FILE_NAME);
        return YamlConfigurationLoader.builder()
                .source(() -> new BufferedReader(new StringReader(text)))
                .build()
                .load();
    }

    static @NotNull MessageContainer shipped() throws IOException {
        MessageContainer messages = new MessageContainer();
        messages.load(shippedNode());
        return messages;
    }

    /** Every leaf key as a dotted path, without {@code prefix}. */
    static @NotNull List<String> shippedKeys() throws IOException {
        List<String> keys = new ArrayList<>();
        collect(shippedNode(), keys);
        keys.remove("prefix");
        return keys;
    }

    private static void collect(@NotNull ConfigurationNode node, @NotNull List<String> keys) {
        if (node.isMap()) {
            for (ConfigurationNode child : node.childrenMap().values()) {
                collect(child, keys);
            }
            return;
        }
        keys.add(MissingKeys.dottedPath(node));
    }
}
