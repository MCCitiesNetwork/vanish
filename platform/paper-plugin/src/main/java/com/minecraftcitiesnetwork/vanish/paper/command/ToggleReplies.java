package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Which message a toggle sends, or null when the vanish service has already said everything. */
public final class ToggleReplies {

    private ToggleReplies() {
    }

    /** For a player changing their own state. The service tells them of a change or a storage failure. */
    public static @Nullable String self(@NotNull VanishChange change, boolean vanishing) {
        return switch (change) {
            case VanishChange.AlreadyInState _ -> vanishing ? MessageKeys.VANISH_ALREADY_VANISHED : MessageKeys.VANISH_NOT_VANISHED;
            case VanishChange.Changed _, VanishChange.Cancelled _, VanishChange.StorageFailed _ -> null;
        };
    }

    /** For a sender changing another player's state; the message has a {@code <player>} slot. */
    public static @Nullable String actor(@NotNull VanishChange change, boolean vanishing) {
        return switch (change) {
            case VanishChange.Changed _ -> vanishing ? MessageKeys.VANISH_OTHER_ON : MessageKeys.VANISH_OTHER_OFF;
            case VanishChange.AlreadyInState _ -> vanishing ? MessageKeys.VANISH_ALREADY_INVISIBLE : MessageKeys.VANISH_ALREADY_VISIBLE;
            case VanishChange.StorageFailed _ -> MessageKeys.COMMON_STORAGE_ERROR;
            case VanishChange.Cancelled _ -> null;
        };
    }
}
