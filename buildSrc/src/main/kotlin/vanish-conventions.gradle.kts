plugins {
    java
    checkstyle
}

// Precompiled script plugins cannot use the generated `libs` accessors, so the catalog is
// read by name. Every version still lives in gradle/libs.versions.toml.
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

group = "com.minecraftcitiesnetwork"
version = providers.gradleProperty("version").get()

val targetJavaVersion = libs.findVersion("java").get().requiredVersion.toInt()

java.toolchain.languageVersion.set(JavaLanguageVersion.of(targetJavaVersion))

repositories {
    // The presence filter in these two apis is not released yet: run publishToMavenLocal in each
    // repository. Remove this block, and name the releases in the version catalog, once they are.
    exclusiveContent {
        forRepository { mavenLocal() }
        filter {
            includeModule("com.minecraftcitiesnetwork", "families-api")
            includeModule("com.minecraftcitiesnetwork", "homelandsecurity-api")
        }
    }
    mavenCentral()
    maven {
        name = "papermc-repo"
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
    maven {
        name = "minecraftcitiesnetwork-releases"
        url = uri("https://maven.minecraftcitiesnetwork.com/releases")
    }
    maven {
        name = "minecraftcitiesnetwork-snapshots"
        url = uri("https://maven.minecraftcitiesnetwork.com/snapshots")
    }
    maven {
        name = "codemc-releases"
        url = uri("https://repo.codemc.io/repository/maven-releases/")
    }
    maven {
        name = "extendedclip"
        url = uri("https://repo.extendedclip.com/releases/")
        content { includeGroup("me.clip") }
    }
    maven {
        name = "jitpack"
        url = uri("https://jitpack.io")
        content {
            includeGroup("com.github.MilkBowl")
            includeGroup("com.github.Jikoo")
        }
    }
    maven {
        name = "essentialsx"
        url = uri("https://repo.essentialsx.net/releases/")
        content { includeGroup("net.essentialsx") }
    }
    maven {
        name = "libsdisguises"
        url = uri("https://mvn.lib.co.nz/public/")
        content { includeGroup("me.libraryaddict.disguises") }
    }
    maven {
        name = "discordsrv"
        url = uri("https://nexus.scarsz.me/content/groups/public/")
        content { includeGroup("com.discordsrv") }
    }
}

dependencies {
    compileOnly(libs.findLibrary("annotations").get())
    testCompileOnly(libs.findLibrary("annotations").get())
    testImplementation(platform(libs.findLibrary("junit-bom").get()))
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}

checkstyle {
    toolVersion = libs.findVersion("checkstyle").get().requiredVersion
    configDirectory.set(rootProject.layout.projectDirectory.dir("config/checkstyle"))
}

tasks {
    test {
        useJUnitPlatform()
    }

    withType(JavaCompile::class) {
        options.release.set(targetJavaVersion)
        options.encoding = "UTF-8"
        options.isFork = true
        options.isDeprecation = true
    }
}
