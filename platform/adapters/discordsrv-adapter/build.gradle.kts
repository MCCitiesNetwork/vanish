plugins {
    id("paper-adapter")
}

dependencies {
    compileOnly(libs.discordsrv) {
        // Partner plugins bring old Bukkit and Spigot APIs that must not shadow Paper's.
        isTransitive = false
    }
}
