plugins {
    id("paper-adapter")
}

dependencies {
    compileOnly(libs.namebook.api)
    testImplementation(libs.namebook.api)
}
