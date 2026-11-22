package com.minecraftcitiesnetwork.vanish.live;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A real Paper 26.3 server with PacketEvents and the built Vanish jar, started from the paths the
 * {@code liveTest} task passes in. Offline mode, so test clients need no accounts; whitelist off, because
 * 26.3 turns it on by default. Vanish's data is wiped on every start, so each test class begins clean.
 */
final class LiveServer implements AutoCloseable {

    private static final Duration START_TIMEOUT = Duration.ofMinutes(3);

    private final Process process;
    private final OutputStream console;
    private final List<String> log = new CopyOnWriteArrayList<>();
    private final int port;

    private LiveServer(@NotNull Process process, int port) {
        this.process = process;
        this.console = process.getOutputStream();
        this.port = port;
        Thread reader = new Thread(() -> {
            try (BufferedReader lines = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = lines.readLine()) != null) {
                    this.log.add(line);
                }
            } catch (IOException ignored) {
                // The server stopped.
            }
        }, "live-server-log");
        reader.setDaemon(true);
        reader.start();
    }

    /**
     * What a test class's server starts with.
     *
     * @param ops                 names to make operators, who hold every Vanish permission by default
     * @param settingReplacements pairs of exact lines in the bundled settings.yml and their replacements
     * @param messageReplacements pairs of exact lines in the bundled messages.yml and their replacements
     * @param extraPluginProperties system properties naming further plugin jars to install, such as PlaceholderAPI
     * @param pluginFiles         files another plugin needs before it starts, as paths under {@code plugins/} and their text
     */
    record Setup(@NotNull List<String> ops, @NotNull Map<String, String> settingReplacements,
                 @NotNull Map<String, String> messageReplacements, @NotNull List<String> extraPluginProperties,
                 @NotNull Map<String, String> pluginFiles) {

        Setup(@NotNull List<String> ops) {
            this(ops, Map.of(), Map.of(), List.of(), Map.of());
        }

        @NotNull Setup settings(@NotNull Map<String, String> replacements) {
            return new Setup(this.ops, replacements, this.messageReplacements, this.extraPluginProperties, this.pluginFiles);
        }

        @NotNull Setup messages(@NotNull Map<String, String> replacements) {
            return new Setup(this.ops, this.settingReplacements, replacements, this.extraPluginProperties, this.pluginFiles);
        }

        @NotNull Setup plugins(@NotNull String... properties) {
            return new Setup(this.ops, this.settingReplacements, this.messageReplacements, List.of(properties), this.pluginFiles);
        }

        @NotNull Setup files(@NotNull Map<String, String> files) {
            return new Setup(this.ops, this.settingReplacements, this.messageReplacements, this.extraPluginProperties, files);
        }
    }

    static @NotNull LiveServer start(@NotNull List<String> ops, @NotNull Map<String, String> settingReplacements) throws IOException {
        return start(new Setup(ops).settings(settingReplacements));
    }

    /** Installs Vanish, PacketEvents, the companion and every adapter module, then starts the server. */
    static @NotNull LiveServer start(@NotNull Setup setup) throws IOException {
        Path runDir = runDir();
        Path plugins = runDir.resolve("plugins");
        Files.createDirectories(plugins);
        try (Stream<Path> old = Files.list(plugins)) {
            for (Path file : old.filter(path -> path.toString().endsWith(".jar")).toList()) {
                Files.delete(file);
            }
        }
        deleteRecursively(plugins.resolve("Vanish"));
        List<String> jars = new ArrayList<>(List.of(System.getProperty("vanish.live.plugins").split(File.pathSeparator)));
        for (String property : setup.extraPluginProperties()) {
            jars.add(System.getProperty(property));
        }
        for (String jar : jars) {
            link(Path.of(jar), plugins);
        }
        Path vanishFolder = plugins.resolve("Vanish");
        Files.createDirectories(vanishFolder.resolve("modules"));
        for (String jar : System.getProperty("vanish.live.modules").split(File.pathSeparator)) {
            if (jar.isBlank()) {
                continue;
            }
            link(Path.of(jar), vanishFolder.resolve("modules"));
        }
        writeReplaced(Path.of(System.getProperty("vanish.live.settings")), setup.settingReplacements(),
                vanishFolder.resolve("settings.yml"));
        writeReplaced(Path.of(System.getProperty("vanish.live.messages")), setup.messageReplacements(),
                vanishFolder.resolve("messages.yml"));
        for (Map.Entry<String, String> file : setup.pluginFiles().entrySet()) {
            Path target = plugins.resolve(file.getKey());
            Files.createDirectories(target.getParent());
            Files.writeString(target, file.getValue(), StandardCharsets.UTF_8);
        }

        List<String> opEntries = new ArrayList<>();
        for (String op : setup.ops()) {
            opEntries.add("{\"uuid\":\"" + TestClient.offlineUuid(op) + "\",\"name\":\"" + op
                    + "\",\"level\":4,\"bypassesPlayerLimit\":false}");
        }
        Files.writeString(runDir.resolve("ops.json"), "[" + String.join(",", opEntries) + "]", StandardCharsets.UTF_8);
        return launch(runDir);
    }

    /** Stops this server and starts a new one on the same files, Vanish's data included, as a restart does. */
    @NotNull LiveServer restart() throws IOException, InterruptedException {
        close();
        return launch(runDir());
    }

    /** Where Vanish keeps its files on the test server. */
    static @NotNull Path vanishFolder() {
        return runDir().resolve("plugins").resolve("Vanish");
    }

    private static final int MAX_SLOTS = 8;
    private static @Nullable Path slot;

    /**
     * Each test JVM claims a numbered slot with a file lock and keeps it until it exits, so parallel
     * workers never share a server folder and later runs reuse the slots' worlds instead of generating
     * new ones. Gradle's worker numbers change on every run, so they cannot name the folder.
     */
    private static synchronized @NotNull Path runDir() {
        if (slot != null) {
            return slot;
        }
        Path base = Path.of(System.getProperty("vanish.live.runDir"));
        try {
            Files.createDirectories(base);
            for (int index = 0; index < MAX_SLOTS; index++) {
                FileChannel channel = FileChannel.open(base.resolve("slot-" + index + ".lock"),
                        StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                // The lock is never released: the operating system drops it when this JVM exits.
                if (channel.tryLock() != null) {
                    slot = base.resolve("slot-" + index);
                    return slot;
                }
                channel.close();
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        throw new IllegalStateException("All " + MAX_SLOTS + " live-server slots are in use.");
    }

    private static @NotNull LiveServer launch(@NotNull Path runDir) throws IOException {
        int port = freePort();
        Files.writeString(runDir.resolve("eula.txt"), "eula=true\n", StandardCharsets.UTF_8);
        Files.writeString(runDir.resolve("server.properties"), String.join("\n",
                "online-mode=false", "white-list=false", "enforce-whitelist=false", "server-port=" + port,
                "spawn-protection=0", "view-distance=4", "simulation-distance=4", "spawn-monsters=false", ""),
                StandardCharsets.UTF_8);
        String java = ProcessHandle.current().info().command().orElse("java");
        // The libraries and patched jar the liveTest task unpacked once, shared by every worker.
        Process process = new ProcessBuilder(java, "-Xmx1G", "-DbundlerRepoDir=" + System.getProperty("vanish.live.paperRepo"),
                "-jar", System.getProperty("vanish.live.paperJar"), "--nogui")
                .directory(runDir.toFile())
                .redirectErrorStream(true)
                .start();
        LiveServer server = new LiveServer(process, port);
        server.awaitLog("Done (", START_TIMEOUT);
        return server;
    }

    /** Copies a bundled file with exact lines replaced; a line that does not exist is a mistake in the test. */
    private static void writeReplaced(@NotNull Path bundled, @NotNull Map<String, String> replacements, @NotNull Path target)
            throws IOException {
        String text = Files.readString(bundled, StandardCharsets.UTF_8);
        for (Map.Entry<String, String> replacement : replacements.entrySet()) {
            if (!text.contains(replacement.getKey())) {
                throw new IllegalArgumentException(bundled.getFileName() + " has no line '" + replacement.getKey() + "'");
            }
            text = text.replace(replacement.getKey(), replacement.getValue());
        }
        Files.writeString(target, text, StandardCharsets.UTF_8);
    }

    int port() {
        return this.port;
    }

    void console(@NotNull String command) {
        try {
            this.console.write((command + "\n").getBytes(StandardCharsets.UTF_8));
            this.console.flush();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    boolean logged(@NotNull String text) {
        return this.log.stream().anyMatch(line -> line.contains(text));
    }

    void awaitLog(@NotNull String text, @NotNull Duration timeout) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (!logged(text)) {
            if (!this.process.isAlive()) {
                throw new IllegalStateException("The server stopped before logging '" + text + "'. Last lines:\n" + tail());
            }
            if (System.nanoTime() > deadline) {
                throw new IllegalStateException("Timed out waiting for '" + text + "'. Last lines:\n" + tail());
            }
            Await.pause(Duration.ofMillis(100));
        }
    }

    /** The most recent log line containing {@code text}, or an empty string. */
    @NotNull String lastLogged(@NotNull String text) {
        for (int index = this.log.size() - 1; index >= 0; index--) {
            if (this.log.get(index).contains(text)) {
                return this.log.get(index);
            }
        }
        return "";
    }

    /** Lines that mention Vanish at WARN or ERROR, which a passing run must not have. */
    @NotNull List<String> vanishProblems() {
        return this.log.stream()
                .filter(line -> line.contains("WARN") || line.contains("ERROR"))
                .filter(line -> line.contains("Vanish") || line.contains("minecraftcitiesnetwork"))
                .toList();
    }

    private @NotNull String tail() {
        return String.join("\n", this.log.subList(Math.max(0, this.log.size() - 30), this.log.size()));
    }

    @Override
    public void close() throws InterruptedException {
        console("stop");
        if (!this.process.waitFor(60, TimeUnit.SECONDS)) {
            this.process.destroyForcibly();
        }
    }

    /** Plugin jars are linked, not copied: each worker would otherwise hold its own copy. */
    private static void link(@NotNull Path jar, @NotNull Path folder) throws IOException {
        Files.createSymbolicLink(folder.resolve(jar.getFileName()), jar.toAbsolutePath());
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static void deleteRecursively(@NotNull Path path) throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        try (Stream<Path> files = Files.walk(path)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(file);
            }
        }
    }
}
