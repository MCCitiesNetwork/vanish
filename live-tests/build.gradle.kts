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
    // Friends and HomelandSecurity keep their data in MariaDB, so their live tests start one in Docker.
    testImplementation(libs.testcontainers.mariadb)
    // Testcontainers asks the database whether it is ready through this driver.
    testRuntimeOnly(libs.mariadb.client)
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

/** Checks a file kept in the repository against its checksum, so a swapped jar is noticed. */
abstract class VerifyFile : DefaultTask() {
    @get:InputFile abstract val file: RegularFileProperty
    @get:Input abstract val sha256: Property<String>

    @TaskAction
    fun verify() {
        val actual = MessageDigest.getInstance("SHA-256").digest(file.get().asFile.readBytes())
            .joinToString("") { "%02x".format(it) }
        if (actual != sha256.get()) {
            throw GradleException("Checksum mismatch for ${file.get().asFile}: expected ${sha256.get()}, got $actual")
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

// Partner plugins for the module live tests, each checked against its published checksum (Modrinth's
// SHA-512, or GitHub's SHA-256). Vault 1.7.3 predates GitHub's checksums; its SHA-512 is pinned here.
data class Partner(val property: String, val url: String, val algorithm: String, val checksum: String)

val partners = listOf(
    Partner("essentials", "https://cdn.modrinth.com/data/hXiIvTyT/versions/nY6VN1XH/EssentialsX-2.22.0.jar", "SHA-512",
        "472ecf71924801723643ca6e1f9931297de5aa0874a544f8a719e2e2f7c81af81ef7bcbd38b6e43f0260a9dae6abe42c97907e70e2430e326ff8cff12ebd61cf"),
    Partner("libsdisguises", "https://github.com/libraryaddict/LibsDisguises/releases/download/v26.10.24/LibsDisguises-26.10.24-Github.jar",
        "SHA-256", "5504f991a7d9ab4d57d22ec5a59bb9500b6fb9942ef47ddc844c3f3afe8d0e63"),
    Partner("openinv", "https://cdn.modrinth.com/data/1UlvXbzL/versions/DtpGKTg8/OpenInv.jar", "SHA-512",
        "cf0afc1c7459eeaa7135a6781122496a48ed76b7c93acc137b50956563e500f3d9744c9ad94fdd878522f574e8ba380238019748c033fa880b02b1ec2831c0ba"),
    Partner("discordsrv", "https://cdn.modrinth.com/data/UmLGoGij/versions/ATlquwiT/DiscordSRV-Build-1.30.5.jar", "SHA-512",
        "ef31c7dd8962c7f907bc37b6d762c0ebd1b52f20ff72bb2dd35edb0e354010c03d3eb4cafa8f7acec42aa5e91988814bd0c338a5bced06095c07a6b9b366505c"),
    Partner("luckperms", "https://cdn.modrinth.com/data/Vebnzrzj/versions/b0mk8uS6/LuckPerms-Bukkit-5.5.71.jar", "SHA-512",
        "188a91f0a543d23bfda32385fca6db63d61e49c8a422bd452a260bd9cbc6a7d7fe45071199e9fca8f3ce43c2b41ee84fd315bd15464577028ff3951a7d4fab27"),
    Partner("vault", "https://github.com/MilkBowl/Vault/releases/download/1.7.3/Vault.jar", "SHA-512",
        "aa02af3c9770249bda77b91058ce97240d4fd4cba3f07918534127acace297feb05445122b499c2623123dfde49670e9a763221e0f41ef03f51e6880ea8f6647"),
    Partner("homelandsecurity", libs.versions.homelandsecurity.asProvider().get().let {
        "https://github.com/MCCitiesNetwork/homeland-security/releases/download/$it/HomelandSecurity-$it.jar"
    }, "SHA-256", libs.versions.homelandsecurity.plugin.sha256.get()),
    // HomelandSecurity needs WorldGuard, which needs WorldEdit.
    Partner("worldedit", "https://cdn.modrinth.com/data/1u6JkXh5/versions/YFnqiUlL/worldedit-bukkit-7.4.6.jar", "SHA-512",
        "1fe3975132857093f971fed9efc601299bfa76fa7885f52a542fee41e7a0165ca9cb3cbcf5ae244474887d774d650b0db6f8f79aa80f98b245dea44f1c1b4152"),
    Partner("worldguard", "https://cdn.modrinth.com/data/DKY9btbd/versions/9YdeGXiK/worldguard-bukkit-7.0.20.jar", "SHA-512",
        "d7ad3f8b14c57deceb409dc8997fe3d7f0a98dd4158c52648111bfbe6934ca9be53fa42ece4d60d9c2d9da33f7d6ecf597117991bd3b8e7afbf308cd925e409c"),
)

val partnerDownloads = partners.map { partner ->
    partner to tasks.register<DownloadFile>("download" + partner.property.replaceFirstChar { it.uppercase() }) {
        url.set(partner.url)
        algorithm.set(partner.algorithm)
        checksum.set(partner.checksum)
        destination.set(layout.buildDirectory.file("downloads/${partner.property}.jar"))
    }
}

// Friends' release jar sits in a private repository and only its API is on Maven, so the plugin jar
// the live test installs is one each developer puts in partners/, which git ignores: the release
// asset friends-paper-<version>.jar. Without it FriendsLiveTest is skipped. A newer Friends needs
// the new jar's checksum in the version catalog.
val friendsJar = layout.projectDirectory.file("partners/friends-paper-${libs.versions.friends.asProvider().get()}.jar")
val verifyFriends by tasks.registering(VerifyFile::class) {
    file.set(friendsJar)
    sha256.set(libs.versions.friends.plugin.sha256)
}

// Families is in a private repository too: the release asset Families-<version>.jar.
val familiesJar = layout.projectDirectory.file("partners/Families-${libs.versions.families.asProvider().get()}.jar")
val verifyFamilies by tasks.registering(VerifyFile::class) {
    file.set(familiesJar)
    sha256.set(libs.versions.families.plugin.sha256)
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
    partnerDownloads.forEach { (partner, download) ->
        dependsOn(download)
        systemProperty("vanish.live.${partner.property}", download.get().destination.get().asFile.absolutePath)
    }
    systemProperty("vanish.live.placeholderapi", downloadPlaceholderApi.get().destination.get().asFile.absolutePath)
    if (friendsJar.asFile.exists()) {
        dependsOn(verifyFriends)
        systemProperty("vanish.live.friends", friendsJar.asFile.absolutePath)
    }
    if (familiesJar.asFile.exists()) {
        dependsOn(verifyFamilies)
        systemProperty("vanish.live.families", familiesJar.asFile.absolutePath)
    }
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
