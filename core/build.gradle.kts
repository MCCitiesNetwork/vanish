plugins {
    `java-library`
    id("vanish-conventions")
}

// Rules only. No Paper dependency and no dependency on api (which exposes Paper), so a Bukkit
// import here fails the build and every rule tests without a server.
