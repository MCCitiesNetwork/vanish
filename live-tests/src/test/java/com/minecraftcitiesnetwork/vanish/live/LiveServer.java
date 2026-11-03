package com.minecraftcitiesnetwork.vanish.live;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.jetbrains.annotations.NotNull;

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
     * @param ops                names to make operators, who hold every Vanish permission by default
     * @param settingReplacements pairs of exact lines in the bundled settings.yml and their replacements
     */
    static @NotNull LiveServer start(@NotNull List<String> ops, @NotNull Map<String, String> settingReplacements) throws IOException {
        Path runDir = Path.of(System.getProperty("vanish.live.runDir"));
        Path plugins = runDir.resolve("plugins");
        Files.createDirectories(plugins);
        try (Stream<Path> old = Files.list(plugins)) {
            for (Path file : old.filter(path -> path.toString().endsWith(".jar")).toList()) {
                Files.delete(file);
            }
        }
        deleteRecursively(plugins.resolve("Vanish"));
        for (String jar : System.getProperty("vanish.live.plugins").split(File.pathSeparator)) {
            Path source = Path.of(jar);
            Files.copy(source, plugins.resolve(source.getFileName()));
        }
        String settings = Files.readString(Path.of(System.getProperty("vanish.live.settings")), StandardCharsets.UTF_8);
        for (Map.Entry<String, String> replacement : settingReplacements.entrySet()) {
            if (!settings.contains(replacement.getKey())) {
                throw new IllegalArgumentException("settings.yml has no line '" + replacement.getKey() + "'");
            }
            settings = settings.replace(replacement.getKey(), replacement.getValue());
        }
        Files.createDirectories(plugins.resolve("Vanish"));
        Files.writeString(plugins.resolve("Vanish").resolve("settings.yml"), settings, StandardCharsets.UTF_8);

        int port = freePort();
        Files.writeString(runDir.resolve("eula.txt"), "eula=true\n", StandardCharsets.UTF_8);
        Files.writeString(runDir.resolve("server.properties"), String.join("\n",
                "online-mode=false", "white-list=false", "enforce-whitelist=false", "server-port=" + port,
                "spawn-protection=0", "view-distance=4", "simulation-distance=4", "spawn-monsters=false", ""),
                StandardCharsets.UTF_8);
        List<String> opEntries = new ArrayList<>();
        for (String op : ops) {
            opEntries.add("{\"uuid\":\"" + TestClient.offlineUuid(op) + "\",\"name\":\"" + op
                    + "\",\"level\":4,\"bypassesPlayerLimit\":false}");
        }
        Files.writeString(runDir.resolve("ops.json"), "[" + String.join(",", opEntries) + "]", StandardCharsets.UTF_8);

        String java = ProcessHandle.current().info().command().orElse("java");
        Process process = new ProcessBuilder(java, "-Xmx1G", "-jar", System.getProperty("vanish.live.paperJar"), "--nogui")
                .directory(runDir.toFile())
                .redirectErrorStream(true)
                .start();
        LiveServer server = new LiveServer(process, port);
        server.awaitLog("Done (", START_TIMEOUT);
        return server;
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
