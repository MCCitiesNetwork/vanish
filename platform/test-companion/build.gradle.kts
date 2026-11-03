plugins {
    java
    id("vanish-conventions")
    id("com.gradleup.shadow")
}

// A test-only plugin the live tests install. Never shipped.
dependencies {
    compileOnly(libs.paper.api)
    compileOnly(libs.packetevents.spigot)
    // Bundled for the Cloud suggestion test, which needs a plugin using Cloud the way others do.
    implementation(libs.cloud.paper)
}

tasks.jar {
    archiveClassifier.set("unshaded")
}

tasks.shadowJar {
    archiveClassifier.set("")
    // Kept apart from Vanish's own relocated Cloud.
    relocate("org.incendo.cloud", "com.minecraftcitiesnetwork.vanish.companion.libraries.cloud")
    relocate("io.leangen.geantyref", "com.minecraftcitiesnetwork.vanish.companion.libraries.geantyref")
    mergeServiceFiles()
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.processResources {
    val projectVersion = version
    inputs.property("version", projectVersion)
    filesMatching("paper-plugin.yml") {
        expand("version" to projectVersion)
    }
}
