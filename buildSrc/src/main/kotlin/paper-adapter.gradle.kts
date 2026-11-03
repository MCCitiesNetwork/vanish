// Applied by every adapter module. Module jars are loaded by a class loader whose parent is the
// plugin's, so they compile against the plugin and rewrite references to its shaded libraries with
// the same relocation convention. Partner plugins are compileOnly in each adapter's own build file.
plugins {
    `java-library`
    id("vanish-conventions")
    id("com.gradleup.shadow")
    id("vanish-shared-relocation")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    compileOnly(project(":platform:paper-plugin"))
    compileOnly(project(":core"))
    compileOnly(libs.findLibrary("paper-api").get())
    compileOnly(libs.findLibrary("plugin-infrastructure").get())
    testImplementation(project(":platform:paper-plugin"))
    testImplementation(project(":core"))
    testImplementation(libs.findLibrary("plugin-infrastructure").get())
    testImplementation(libs.findLibrary("paper-api").get())
}

tasks.named<Jar>("jar") {
    archiveClassifier.set("unshaded")
}

tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    archiveClassifier.set("")
}

tasks.named("build") {
    dependsOn("shadowJar")
}
