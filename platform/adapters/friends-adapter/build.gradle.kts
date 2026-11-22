plugins {
    id("paper-adapter")
}

dependencies {
    compileOnly(libs.friends.api)
    testImplementation(libs.friends.api)
}
