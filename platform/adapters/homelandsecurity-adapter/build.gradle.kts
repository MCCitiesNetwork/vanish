plugins {
    id("paper-adapter")
}

dependencies {
    // Only the presence filter is used, so none of what the api's other types name, such as WorldGuard.
    compileOnly(libs.homelandsecurity.api) { isTransitive = false }
    testImplementation(libs.homelandsecurity.api) { isTransitive = false }
}
