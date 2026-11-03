plugins {
    `java-library`
    id("vanish-conventions")
    id("com.gradleup.shadow")
    id("vanish-shared-relocation")
    alias(libs.plugins.run.paper)
}

// The distributable is vanish-paper-<version>.jar; the module directory name says nothing to an operator.
base {
    archivesName = "vanish-paper"
}

dependencies {
    api(projects.api)
    implementation(projects.core)
    compileOnlyApi(libs.paper.api)
    implementation(libs.configurate.yaml)
    implementation(libs.plugin.infrastructure)
    implementation(libs.mybatis)
    implementation(libs.sqlite.jdbc)
    // compileOnly is not on the test runtime classpath; a test touching Adventure or Bukkit
    // types fails at discovery without this.
    testRuntimeOnly(libs.paper.api)
}

tasks {
    build {
        dependsOn(shadowJar)
    }

    jar {
        archiveClassifier = "unshaded"
    }

    shadowJar {
        archiveClassifier = ""
        // Relocations live in vanish-shared-relocation.
        mergeServiceFiles()
    }

    processResources {
        val projectVersion = version
        inputs.property("version", projectVersion)
        filesMatching("paper-plugin.yml") {
            expand("version" to projectVersion)
        }
    }

    runServer {
        minecraftVersion(libs.versions.minecraft.get())
        downloadPlugins {
            modrinth("packetevents", libs.versions.packetevents.modrinth.get())
        }
    }
}
