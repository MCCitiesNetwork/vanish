package com.minecraftcitiesnetwork.vanish.paper.message;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MessagesLoaderTest {

    private static final Logger LOGGER = Logger.getLogger(MessagesLoaderTest.class.getName());

    @Test
    void theOperatorsWordingWinsAndMissingKeysComeFromTheShippedFile(@TempDir Path dataFolder) throws IOException {
        Files.writeString(dataFolder.resolve(MessagesLoader.FILE_NAME),
                "common:\n  no-permission: '<red>Nope.'\n", StandardCharsets.UTF_8);
        MessageContainer messages = new MessageContainer();

        MessagesLoader.load(dataFolder, LOGGER, messages);

        Assertions.assertEquals("<red>Nope.", messages.miniMessageFormattedFor(MessageKeys.COMMON_NO_PERMISSION));
        Assertions.assertEquals(TestMessages.shipped().miniMessageFormattedFor(MessageKeys.COMMON_PLAYERS_ONLY),
                messages.miniMessageFormattedFor(MessageKeys.COMMON_PLAYERS_ONLY));
    }

    @Test
    void theOperatorsFileIsNotRewrittenByTheMerge(@TempDir Path dataFolder) throws IOException {
        String theirs = "common:\n  no-permission: '<red>Nope.'\n";
        Files.writeString(dataFolder.resolve(MessagesLoader.FILE_NAME), theirs, StandardCharsets.UTF_8);

        MessagesLoader.load(dataFolder, LOGGER, new MessageContainer());

        Assertions.assertEquals(theirs, Files.readString(dataFolder.resolve(MessagesLoader.FILE_NAME), StandardCharsets.UTF_8));
    }
}
