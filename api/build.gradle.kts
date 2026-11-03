plugins {
    `java-library`
    id("vanish-conventions")
}

// The API's events extend Bukkit's Event and it registers through the ServicesManager, so it is
// the one module allowed a Paper dependency. Consumers compile against it with Paper present.
dependencies {
    compileOnlyApi(libs.paper.api)
    // testCompileOnly does not inherit compileOnly, and the event tests name Bukkit types.
    testCompileOnly(libs.paper.api)
    testRuntimeOnly(libs.paper.api)
}
