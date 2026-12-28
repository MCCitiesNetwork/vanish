rootProject.name = "vanish-parent"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include("api", "core")
include("platform:paper-plugin")
include("platform:test-companion")
include("live-tests")
include("platform:adapters:placeholderapi-adapter", "platform:adapters:vault-adapter", "platform:adapters:namebook-adapter")
include("platform:adapters:essentials-adapter", "platform:adapters:libsdisguises-adapter", "platform:adapters:discordsrv-adapter",
    "platform:adapters:openinv-adapter", "platform:adapters:friends-adapter", "platform:adapters:families-adapter",
    "platform:adapters:homelandsecurity-adapter")
