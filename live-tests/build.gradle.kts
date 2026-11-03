import java.net.URI
import java.security.MessageDigest

plugins {
    java
    id("vanish-conventions")
}

repositories {
    maven {
        name = "opencollab"
        url = uri("https://repo.opencollab.dev/main/")
    }
}

dependencies {
    testImplementation(libs.mcprotocollib)
    // MCProtocolLib logs through SLF4J; without a provider SLF4J prints a warning on every run.
    testRuntimeOnly(libs.slf4j.nop)
}

/** Downloads a file once and checks it against its published checksum. */
abstract class DownloadFile : DefaultTask() {
    @get:Input abstract val url: Property<String>
    @get:Input abstract val algorithm: Property<String>
    @get:Input abstract val checksum: Property<String>
    @get:OutputFile abstract val destination: RegularFileProperty

    @TaskAction
    fun download() {
        val target = destination.get().asFile
        target.parentFile.mkdirs()
        URI(url.get()).toURL().openStream().use { input -> target.outputStream().use { input.copyTo(it) } }
        val actual = MessageDigest.getInstance(algorithm.get()).digest(target.readBytes())
            .joinToString("") { "%02x".format(it) }
        if (actual != checksum.get()) {
            target.delete()
            throw GradleException("Checksum mismatch for ${url.get()}: expected ${checksum.get()}, got $actual")
        }
    }
}

val downloadPaper by tasks.registering(DownloadFile::class) {
    url.set(libs.versions.paper.server.url)
    algorithm.set("SHA-256")
    checksum.set(libs.versions.paper.server.sha256)
    destination.set(layout.buildDirectory.file("downloads/paper.jar"))
}

val downloadPacketEvents by tasks.registering(DownloadFile::class) {
    url.set(libs.versions.packetevents.plugin.url)
    algorithm.set("SHA-512")
    checksum.set(libs.versions.packetevents.plugin.sha512)
    destination.set(layout.buildDirectory.file("downloads/packetevents.jar"))
}

// Installed only by the tests that need it, through LiveServer.Setup.plugins.
val downloadPlaceholderApi by tasks.registering(DownloadFile::class) {
    url.set(libs.versions.placeholderapi.plugin.url)
    algorithm.set("SHA-512")
    checksum.set(libs.versions.placeholderapi.plugin.sha512)
    destination.set(layout.buildDirectory.file("downloads/placeholderapi.jar"))
}

// Paper's launcher unpacks its libraries and the patched server jar. Done once here into a shared
// folder, so parallel test workers neither unpack at the same time nor keep a copy each.
val paperRepo = layout.buildDirectory.dir("live-server/paper-repo")
val preparePaper by tasks.registering(Exec::class) {
    dependsOn(downloadPaper)
    inputs.file(downloadPaper.flatMap { it.destination })
    outputs.dir(paperRepo)
    val launcher = javaToolchains.launcherFor(java.toolchain)
    doFirst { paperRepo.get().asFile.mkdirs() }
    workingDir(paperRepo)
    executable(launcher.get().executablePath.asFile.absolutePath)
    args("-DbundlerRepoDir=" + paperRepo.get().asFile.absolutePath, "-Dpaperclip.patchonly=true",
        "-jar", downloadPaper.get().destination.get().asFile.absolutePath)
}

val companionJar = project(":platform:test-companion").layout.buildDirectory.file("libs/test-companion-${project.version}.jar")
val vanishJar = project(":platform:paper-plugin").layout.buildDirectory.file("libs/vanish-paper-${project.version}.jar")

// Live tests start a real Paper server, so they never run as part of test, check or build.
tasks.test {
    enabled = false
}

val liveTest by tasks.registering(Test::class) {
    description = "Runs the live-server tests against Paper 26.3 with real protocol-777 clients."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform()
    // MCProtocolLib's Netty loads a native library.
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    dependsOn(downloadPaper, preparePaper, downloadPacketEvents, downloadPlaceholderApi, ":platform:paper-plugin:shadowJar", ":platform:test-companion:shadowJar")
    systemProperty("vanish.live.paperRepo", paperRepo.get().asFile.absolutePath)
    systemProperty("vanish.live.paperJar", downloadPaper.get().destination.get().asFile.absolutePath)
    systemProperty("vanish.live.plugins", listOf(
        downloadPacketEvents.get().destination.get().asFile.absolutePath,
        vanishJar.get().asFile.absolutePath,
        companionJar.get().asFile.absolutePath,
    ).joinToString(File.pathSeparator))
    systemProperty("vanish.live.placeholderapi", downloadPlaceholderApi.get().destination.get().asFile.absolutePath)
    systemProperty("vanish.live.settings",
        project(":platform:paper-plugin").layout.projectDirectory.file("src/main/resources/settings.yml").asFile.absolutePath)
    systemProperty("vanish.live.messages",
        project(":platform:paper-plugin").layout.projectDirectory.file("src/main/resources/messages.yml").asFile.absolutePath)
    // Every adapter module is installed; with its plugin missing, a module only logs one line.
    val adapters = rootProject.subprojects.filter { it.path.startsWith(":platform:adapters:") }
    adapters.forEach { dependsOn("${it.path}:shadowJar") }
    systemProperty("vanish.live.modules", adapters.joinToString(File.pathSeparator) {
        it.layout.buildDirectory.file("libs/${it.name}-${project.version}.jar").get().asFile.absolutePath
    })
    systemProperty("vanish.live.runDir", layout.buildDirectory.dir("live-server").get().asFile.absolutePath)
    // One server per test class. Each test JVM claims its own slot folder (LiveServer.runDir), so
    // three servers run at once. Four left a 16 GB machine swapping, which made the run slower.
    maxParallelForks = 3
    outputs.upToDateWhen { false }
}
