package com.minecraftcitiesnetwork.vanish.paper.reload;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;

/** Reads every file off the main thread, then swaps all at once on it. A failure changes nothing. */
public final class ReloadService {

    /** Reads one file. */
    @FunctionalInterface
    public interface Loader<T> {
        @NotNull T load() throws IOException;
    }

    private final Loader<VanishSettings> settingsLoader;
    private final Loader<ConfigurationNode> messagesLoader;
    private final AtomicReference<VanishSettings> settings;
    private final MessageContainer messages;
    private final Runnable applyOnMainThread;
    private final Executor ioExecutor;
    private final Executor mainThread;
    private final Logger logger;
    private final LongSupplier nanoTime;

    public ReloadService(@NotNull Loader<VanishSettings> settingsLoader, @NotNull Loader<ConfigurationNode> messagesLoader,
                         @NotNull AtomicReference<VanishSettings> settings, @NotNull MessageContainer messages,
                         @NotNull Runnable applyOnMainThread, @NotNull Executor ioExecutor, @NotNull Executor mainThread,
                         @NotNull Logger logger, @NotNull LongSupplier nanoTime) {
        this.settingsLoader = settingsLoader;
        this.messagesLoader = messagesLoader;
        this.settings = settings;
        this.messages = messages;
        this.applyOnMainThread = applyOnMainThread;
        this.ioExecutor = ioExecutor;
        this.mainThread = mainThread;
        this.logger = logger;
        this.nanoTime = nanoTime;
    }

    /** Completes on the main thread. */
    public @NotNull CompletableFuture<ReloadResult> reload() {
        long start = this.nanoTime.getAsLong();
        return CompletableFuture.supplyAsync(() -> {
            try {
                return new LoadedFiles(this.settingsLoader.load(), this.messagesLoader.load());
            } catch (IOException ex) {
                throw new CompletionException(ex);
            }
        }, this.ioExecutor).handleAsync((files, failure) -> {
            if (failure != null) {
                this.logger.log(Level.SEVERE, "Reload failed; the previous settings and messages stay in use.", failure);
                return new ReloadResult.Failed();
            }
            this.settings.set(files.settings());
            this.messages.load(files.messages());
            this.applyOnMainThread.run();
            return new ReloadResult.Reloaded(TimeUnit.NANOSECONDS.toMillis(this.nanoTime.getAsLong() - start));
        }, this.mainThread);
    }

    private record LoadedFiles(@NotNull VanishSettings settings, @NotNull ConfigurationNode messages) {
    }
}
