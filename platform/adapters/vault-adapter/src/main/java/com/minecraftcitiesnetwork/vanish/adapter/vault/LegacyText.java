package com.minecraftcitiesnetwork.vanish.adapter.vault;

import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Permission plugins store prefixes as legacy text, with either § or & codes. */
final class LegacyText {

    /** An & that starts a colour or format code; any other & is text. */
    private static final Pattern AMPERSAND_CODE = Pattern.compile("&(?=[0-9a-fk-orx#])", Pattern.CASE_INSENSITIVE);

    private LegacyText() {
    }

    static @NotNull Component component(@Nullable String text) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        String sectioned = AMPERSAND_CODE.matcher(text).replaceAll(String.valueOf(LegacyComponentSerializer.SECTION_CHAR));
        return LegacyComponentSerializer.legacySection().deserialize(sectioned);
    }
}
