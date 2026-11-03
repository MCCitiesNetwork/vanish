plugins {
    java
    id("vanish-conventions")
}

// A test-only plugin the live tests install. Never shipped.
dependencies {
    compileOnly(libs.paper.api)
    compileOnly(libs.packetevents.spigot)
}

tasks.processResources {
    val projectVersion = version
    inputs.property("version", projectVersion)
    filesMatching("paper-plugin.yml") {
        expand("version" to projectVersion)
    }
}
