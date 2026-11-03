package com.minecraftcitiesnetwork.vanish.adapter.namebook;

import com.minecraftcitiesnetwork.namebook.api.Namebook;
import com.minecraftcitiesnetwork.namebook.api.NamebookFinder;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.names.ServerCachePlayerNames;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The only class that names Namebook types. */
final class NamebookBinding {

    private NamebookBinding() {
    }

    /** @return an action that restores the server-cache lookups, or null if Namebook registered no service */
    static @Nullable Runnable install(@NotNull VanishPlugin plugin) {
        Optional<Namebook> namebook = NamebookFinder.find(plugin.getServer().getServicesManager());
        if (namebook.isEmpty()) {
            plugin.getLogger().info("Namebook is installed but has not registered its service; namebook-adapter does nothing.");
            return null;
        }
        plugin.playerNames().set(new NamebookPlayerNames(namebook.get()));
        return () -> plugin.playerNames().set(ServerCachePlayerNames.forServer(plugin.getServer()));
    }
}
