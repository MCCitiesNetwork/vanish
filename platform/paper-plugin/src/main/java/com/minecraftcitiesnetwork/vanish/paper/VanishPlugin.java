package com.minecraftcitiesnetwork.vanish.paper;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.compat.PacketEventsVersion;
import com.minecraftcitiesnetwork.vanish.paper.message.MessagesLoader;
import com.minecraftcitiesnetwork.vanish.paper.names.PlayerNames;
import com.minecraftcitiesnetwork.vanish.paper.names.ServerCachePlayerNames;
import com.minecraftcitiesnetwork.vanish.paper.settings.SettingsLoader;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateRepository;
import com.minecraftcitiesnetwork.vanish.paper.storage.sqlite.SqliteDatabase;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class VanishPlugin extends JavaPlugin {

    private static final String PACKET_EVENTS = "packetevents";
    private static final long DATABASE_SHUTDOWN_SECONDS = 10;

    private final AtomicReference<VanishSettings> settings = new AtomicReference<>();
    private final MessageContainer messages = new MessageContainer();
    private final AtomicReference<PlayerNames> playerNames = new AtomicReference<>();

    private @Nullable ExecutorService databaseExecutor;
    private @Nullable SqliteDatabase database;
    private @Nullable VanishStateRepository states;
    private @Nullable Executor mainThreadExecutor;

    @Override
    public void onEnable() {
        if (!packetEventsIsSupported()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Path dataFolder = getDataFolder().toPath();
        try {
            this.settings.set(SettingsLoader.load(dataFolder, getLogger()));
            MessagesLoader.load(dataFolder, getLogger(), this.messages);
        } catch (IOException ex) {
            getLogger().log(Level.SEVERE, "Could not load settings.yml or messages.yml; disabling.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        SqliteDatabase openedDatabase = new SqliteDatabase(dataFolder.resolve("vanish.db"), getLogger());
        this.database = openedDatabase;
        try {
            openedDatabase.migrate();
        } catch (SQLException ex) {
            getLogger().log(Level.SEVERE, "Could not migrate vanish.db; disabling.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.databaseExecutor = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("Vanish Database").factory());
        this.states = new VanishStateRepository(openedDatabase, this.databaseExecutor);
        this.mainThreadExecutor = getServer().getScheduler().getMainThreadExecutor(this);
        this.playerNames.set(ServerCachePlayerNames.forServer(getServer()));
    }

    @Override
    public void onDisable() {
        ExecutorService executor = this.databaseExecutor;
        if (executor != null) {
            // shutdown, not shutdownNow: queued writes hold vanish state, and dropping them would
            // reveal players on the next start.
            executor.shutdown();
            try {
                if (!executor.awaitTermination(DATABASE_SHUTDOWN_SECONDS, TimeUnit.SECONDS)) {
                    getLogger().severe("Vanish's database writes did not finish within "
                            + DATABASE_SHUTDOWN_SECONDS + " seconds; some vanish states may be lost.");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                getLogger().log(Level.SEVERE, "Interrupted while waiting for database writes.", ex);
            }
        }
        if (this.database != null) {
            this.database.close();
        }
    }

    private boolean packetEventsIsSupported() {
        Plugin packetEvents = getServer().getPluginManager().getPlugin(PACKET_EVENTS);
        String version = packetEvents == null ? "none" : packetEvents.getPluginMeta().getVersion();
        if (PacketEventsVersion.isSupported(version)) {
            return true;
        }
        getLogger().severe("Vanish needs PacketEvents " + PacketEventsVersion.MINIMUM
                + " or later, but found " + version + "; disabling.");
        return false;
    }

    public @NotNull AtomicReference<VanishSettings> settings() {
        return this.settings;
    }

    public @NotNull MessageContainer messages() {
        return this.messages;
    }

    public @NotNull AtomicReference<PlayerNames> playerNames() {
        return this.playerNames;
    }
}
