package com.minecraftcitiesnetwork.vanish.paper.message;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class MessageKeysTest {

    private static final int FEWEST_EXPECTED_KEYS = 80;

    @Test
    void everyDeclaredKeyIsPresentInTheShippedFile() throws IOException, IllegalAccessException {
        MessageContainer messages = TestMessages.shipped();
        for (String key : declaredKeys()) {
            Assertions.assertNotEquals(key, messages.miniMessageFormattedFor(key),
                    "MessageKeys declares '" + key + "' but messages.yml has no such key");
        }
    }

    @Test
    void everyShippedKeyHasADeclaredConstant() throws IOException, IllegalAccessException {
        Set<String> declared = new HashSet<>(declaredKeys());
        for (String key : TestMessages.shippedKeys()) {
            Assertions.assertTrue(declared.contains(key),
                    "messages.yml defines '" + key + "' but MessageKeys has no constant for it");
        }
    }

    private static List<String> declaredKeys() throws IllegalAccessException {
        List<String> keys = new ArrayList<>();
        for (Field field : MessageKeys.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == String.class) {
                keys.add((String) field.get(null));
            }
        }
        Assertions.assertTrue(keys.size() >= FEWEST_EXPECTED_KEYS,
                "reflection found " + keys.size() + " keys; the walk is broken");
        return keys;
    }
}
