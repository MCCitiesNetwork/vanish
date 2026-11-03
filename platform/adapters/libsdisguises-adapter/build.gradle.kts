plugins {
    id("paper-adapter")
}

dependencies {
    compileOnly(libs.libsdisguises) {
        // Partner plugins bring old Bukkit and Spigot APIs that must not shadow Paper's.
        isTransitive = false
    }
}
