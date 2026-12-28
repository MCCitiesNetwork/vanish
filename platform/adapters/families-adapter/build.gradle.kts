plugins {
    id("paper-adapter")
}

dependencies {
    compileOnly(libs.families.api)
    testImplementation(libs.families.api)
}
