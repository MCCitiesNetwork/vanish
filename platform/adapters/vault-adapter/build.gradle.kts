plugins {
    id("paper-adapter")
}

dependencies {
    // VaultAPI depends on an old Bukkit, which must not shadow Paper's API.
    compileOnly(libs.vault.api) {
        isTransitive = false
    }
}
