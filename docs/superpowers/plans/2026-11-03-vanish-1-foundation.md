# Vanish Plan 1: Foundation

**Goal:** a multi-module Paper plugin that builds, enables on Paper 26.3 with PacketEvents, loads `settings.yml` and `messages.yml`, migrates its SQLite database, and has every pure rule from the spec tested in `core`.
**Spec:** [docs/superpowers/specs/2026-11-01-vanish-paper-plugin-design.md](../specs/2026-11-01-vanish-paper-plugin-design.md)

## Plan series

The spec is too large for one plan. Each plan leaves the build green and is written once the one before it is done, so it can name the files that actually exist.

| Plan | Scope | Spec sections |
|---|---|---|
| **1. Foundation** (this plan) | Scaffold, core rules, settings, messages, storage, name lookups, plugin start-up | 2, 6, 9, 12 |
| 2. Vanishing | `VisibilityRegistry`, hide and reappear sequences, join, quit, world change, reload, shutdown, Cloud commands, `VanishApi` and events | 4, 5, 10 |
| 3. Features and leak channels | Protections, restrictions, messages, spy tools, PacketEvents filters, tab completion, server list | 7, 8 |
| 4. Modules | The seven adapter jars and the host interfaces they use | 3 |
| 5. Live-server tests | plugwright, `test-companion`, tests J1 to M1 | 11 |

## Conventions

| Area | Skill |
|---|---|
| Build files | `project-setup` |
| All Java | `code-style` |
| Rules and tests | `implement`, `testing` |
| `settings.yml` | `configuration` |
| `messages.yml` | `localisation` |
| SQLite | `database` |
| Database executor | `threading` |

## Differences from the spec

Three small decisions made while planning. They are noted here so the spec can be updated with them:

- **`core` does not depend on `api`.** `api` exposes Paper through `compileOnlyApi`, so depending on it would put Paper on `core`'s compile classpath and break the rule that `core` is Paper-free. Nothing in `core` needs `api`. `platform:paper-plugin` depends on both.
- **Two extra message keys, `vanish.other-on` and `vanish.other-off`,** confirm to the sender that another player was vanished or revealed. The spec's keys only covered the target. There is also `list.row-plain-offline`, because the playbook needs one key per case.
- **The database executor uses `shutdown()`, not `shutdownNow()`, before `awaitTermination`.** Queued writes hold vanish state, and dropping them would reveal players on the next start.

## Changes made while building

- **Task 9:** `MessageKeysTest` found that YAML reads the keys `on` and `off` as booleans. `vanish.on`, `vanish.off`, `pickups.on` and `pickups.off` became `vanish.vanished`, `vanish.visible`, `pickups.enabled` and `pickups.disabled`. `MessageContainer` also drops empty values, so `integration.placeholder-suffix` defaults to `<reset>`. The code blocks below show the original names; the repository holds the final ones.
- **Task 10:** the shaded jar held two unrelocated libraries. `net.kyori.option` (from Configurate, also used by Paper's Adventure) was added to `vanish-shared-relocation`. `org.slf4j` (from sqlite-jdbc) is excluded, because Paper provides it. The test JVM gets `--enable-native-access=ALL-UNNAMED`, because sqlite-jdbc loads a native library and Java 25 warns otherwise.

## Versions

| Library | Version | Note |
|---|---|---|
| Gradle wrapper | 9.3.0 | Playbook baseline |
| Java | 25 | Installed: Temurin 25.0.5 |
| Paper API | `26.3.build.+` | Latest stable is 26.3 build 238 |
| Checkstyle | 14.4.0 | Current release |
| Shadow | 9.3.1 | Playbook baseline |
| run-paper | 3.0.2 | Playbook baseline |
| Configurate | 4.2.0 | |
| JUnit | 5.11.4 | |
| JetBrains annotations | 26.0.2-1 | Playbook baseline |
| MyBatis | 3.5.19 | Version the playbook's SQLite pattern was tested with |
| sqlite-jdbc | 3.46.1.0 | As above |
| plugin-infrastructure | 1.0.0-SNAPSHOT | `https://maven.minecraftcitiesnetwork.com/snapshots` |
| PacketEvents (test server) | Modrinth `2.14.0+spigot` | Plugin name `packetevents` |

Cloud and the PacketEvents API join the build in plans 2 and 3.

## Baseline

The repository holds only the spec, so there is no test baseline. Record the counts from Task 1's first `./gradlew build` and compare every later task against them.

---

## Task 1: Scaffold the build

**Files:**
- Create: `settings.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`
- Create: `buildSrc/settings.gradle.kts`, `buildSrc/build.gradle.kts`
- Create: `buildSrc/src/main/kotlin/vanish-conventions.gradle.kts`, `buildSrc/src/main/kotlin/vanish-shared-relocation.gradle.kts`
- Create: `api/build.gradle.kts`, `core/build.gradle.kts`, `platform/paper-plugin/build.gradle.kts`
- Create: `platform/paper-plugin/src/main/resources/paper-plugin.yml`
- Create: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/VanishPlugin.java`
- Create: `config/checkstyle/checkstyle.xml`, `.editorconfig`, `.gitignore`, `.gitattributes`, `CLAUDE.md`
- Generate: `gradlew`, `gradlew.bat`, `gradle/wrapper/`
- Test: `platform/paper-plugin/src/test/java/com/minecraftcitiesnetwork/vanish/paper/PluginDescriptorTest.java`

**Interfaces:** `com.minecraftcitiesnetwork.vanish.paper.VanishPlugin extends JavaPlugin`.

- [ ] Write the failing test, `PluginDescriptorTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PluginDescriptorTest {

    @Test
    void theDescriptorNamesTheMainClassAndHasItsVersionExpanded() throws IOException {
        String descriptor;
        try (InputStream stream = VanishPlugin.class.getResourceAsStream("/paper-plugin.yml")) {
            Assertions.assertNotNull(stream, "paper-plugin.yml is not on the classpath");
            descriptor = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        Assertions.assertTrue(descriptor.contains("main: " + VanishPlugin.class.getName()));
        Assertions.assertFalse(descriptor.contains("${"), "the version placeholder was not expanded");
    }

    @Test
    void packetEventsIsARequiredDependency() throws IOException {
        String descriptor;
        try (InputStream stream = VanishPlugin.class.getResourceAsStream("/paper-plugin.yml")) {
            Assertions.assertNotNull(stream, "paper-plugin.yml is not on the classpath");
            descriptor = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        Assertions.assertTrue(descriptor.contains("packetevents: { load: BEFORE, required: true, join-classpath: true }"));
    }
}
```

- [ ] Write the build files.

`settings.gradle.kts`:

```kotlin
rootProject.name = "vanish-parent"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include("api", "core")
include("platform:paper-plugin")
```

`gradle.properties`:

```properties
version=0.1.0-SNAPSHOT
```

`gradle/libs.versions.toml`:

```toml
[versions]
java = "25"
minecraft = "26.3"
paper-api = "26.3.build.+"
annotations = "26.0.2-1"
configurate = "4.2.0"
junit = "5.11.4"
checkstyle = "14.4.0"
shadow = "9.3.1"
run-paper = "3.0.2"
plugin-infrastructure = "1.0.0-SNAPSHOT"
mybatis = "3.5.19"
sqlite-jdbc = "3.46.1.0"
packetevents-modrinth = "2.14.0+spigot"

[libraries]
shadow-gradle-plugin = { module = "com.gradleup.shadow:shadow-gradle-plugin", version.ref = "shadow" }
paper-api = { module = "io.papermc.paper:paper-api", version.ref = "paper-api" }
annotations = { module = "org.jetbrains:annotations", version.ref = "annotations" }
configurate-yaml = { module = "org.spongepowered:configurate-yaml", version.ref = "configurate" }
plugin-infrastructure = { module = "com.minecraftcitiesnetwork:plugin-infrastructure", version.ref = "plugin-infrastructure" }
mybatis = { module = "org.mybatis:mybatis", version.ref = "mybatis" }
sqlite-jdbc = { module = "org.xerial:sqlite-jdbc", version.ref = "sqlite-jdbc" }
junit-bom = { module = "org.junit:junit-bom", version.ref = "junit" }
junit-jupiter = { module = "org.junit.jupiter:junit-jupiter" }
junit-platform-launcher = { module = "org.junit.platform:junit-platform-launcher" }

[plugins]
run-paper = { id = "xyz.jpenilla.run-paper", version.ref = "run-paper" }
```

`buildSrc/settings.gradle.kts`:

```kotlin
// buildSrc reads the root catalog, so the Shadow version below still lives there.
dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}
```

`buildSrc/build.gradle.kts`:

```kotlin
plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    // Puts Shadow on every build script's classpath, so vanish-shared-relocation can configure
    // shadowJar. Projects therefore apply com.gradleup.shadow without a version.
    implementation(libs.shadow.gradle.plugin)
}
```

`buildSrc/src/main/kotlin/vanish-conventions.gradle.kts`:

```kotlin
plugins {
    java
    checkstyle
}

// Precompiled script plugins cannot use the generated `libs` accessors, so the catalog is
// read by name. Every version still lives in gradle/libs.versions.toml.
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

group = "com.minecraftcitiesnetwork"
version = providers.gradleProperty("version").get()

val targetJavaVersion = libs.findVersion("java").get().requiredVersion.toInt()

java.toolchain.languageVersion.set(JavaLanguageVersion.of(targetJavaVersion))

repositories {
    mavenCentral()
    maven {
        name = "papermc-repo"
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
    maven {
        name = "minecraftcitiesnetwork-snapshots"
        url = uri("https://maven.minecraftcitiesnetwork.com/snapshots")
    }
}

dependencies {
    compileOnly(libs.findLibrary("annotations").get())
    testCompileOnly(libs.findLibrary("annotations").get())
    testImplementation(platform(libs.findLibrary("junit-bom").get()))
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}

checkstyle {
    toolVersion = libs.findVersion("checkstyle").get().requiredVersion
    configDirectory.set(rootProject.layout.projectDirectory.dir("config/checkstyle"))
}

tasks {
    test {
        useJUnitPlatform()
    }

    withType(JavaCompile::class) {
        options.release.set(targetJavaVersion)
        options.encoding = "UTF-8"
        options.isFork = true
        options.isDeprecation = true
    }
}
```

`buildSrc/src/main/kotlin/vanish-shared-relocation.gradle.kts`:

```kotlin
plugins {
    id("com.gradleup.shadow")
}

// Every package the plugin shades is relocated here and nowhere else. Adapter modules apply this
// same convention, so their references land where the plugin put the classes.
val prefix = "com.minecraftcitiesnetwork.vanish.libraries"

tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    listOf(
        "com.minecraftcitiesnetwork.pluginInfrastructure",
        "org.spongepowered",
        "io.leangen.geantyref",
        "org.yaml",
        "org.apache.ibatis",
        "org.sqlite",
    ).forEach {
        relocate(it, "$prefix.$it")
    }
}
```

`api/build.gradle.kts`:

```kotlin
plugins {
    `java-library`
    id("vanish-conventions")
}

// The API's events extend Bukkit's Event and it registers through the ServicesManager, so it is
// the one module allowed a Paper dependency. Consumers compile against it with Paper present.
dependencies {
    compileOnlyApi(libs.paper.api)
    testRuntimeOnly(libs.paper.api)
}
```

`core/build.gradle.kts`:

```kotlin
plugins {
    `java-library`
    id("vanish-conventions")
}

// Rules only. No Paper dependency and no dependency on api (which exposes Paper), so a Bukkit
// import here fails the build and every rule tests without a server.
```

`platform/paper-plugin/build.gradle.kts`:

```kotlin
plugins {
    `java-library`
    id("vanish-conventions")
    id("com.gradleup.shadow")
    id("vanish-shared-relocation")
    alias(libs.plugins.run.paper)
}

// The distributable is vanish-paper-<version>.jar; the module directory name says nothing to an operator.
base {
    archivesName = "vanish-paper"
}

dependencies {
    api(projects.api)
    implementation(projects.core)
    compileOnlyApi(libs.paper.api)
    implementation(libs.configurate.yaml)
    implementation(libs.plugin.infrastructure)
    implementation(libs.mybatis)
    implementation(libs.sqlite.jdbc)
    // compileOnly is not on the test runtime classpath; a test touching Adventure or Bukkit
    // types fails at discovery without this.
    testRuntimeOnly(libs.paper.api)
}

tasks {
    build {
        dependsOn(shadowJar)
    }

    jar {
        archiveClassifier = "unshaded"
    }

    shadowJar {
        archiveClassifier = ""
        // Relocations live in vanish-shared-relocation.
        mergeServiceFiles()
    }

    processResources {
        val projectVersion = version
        inputs.property("version", projectVersion)
        filesMatching("paper-plugin.yml") {
            expand("version" to projectVersion)
        }
    }

    runServer {
        minecraftVersion(libs.versions.minecraft.get())
        downloadPlugins {
            modrinth("packetevents", libs.versions.packetevents.modrinth.get())
        }
    }
}
```

- [ ] Write `platform/paper-plugin/src/main/resources/paper-plugin.yml`:

```yaml
name: Vanish
version: "${version}"
main: com.minecraftcitiesnetwork.vanish.paper.VanishPlugin
api-version: "26.3"
authors: [ Technofied ]
description: Makes staff undetectable to ordinary players.
dependencies:
  server:
    packetevents: { load: BEFORE, required: true, join-classpath: true }
    Essentials: { load: BEFORE, required: false, join-classpath: true }
    LibsDisguises: { load: BEFORE, required: false, join-classpath: true }
    DiscordSRV: { load: BEFORE, required: false, join-classpath: true }
    OpenInv: { load: BEFORE, required: false, join-classpath: true }
    PlaceholderAPI: { load: BEFORE, required: false, join-classpath: true }
    Vault: { load: BEFORE, required: false, join-classpath: true }
    Namebook: { load: BEFORE, required: false, join-classpath: true }

# Every permission is declared here with a description and a default. Plan 2 adds them with the
# commands that check them.
permissions: {}
```

- [ ] Write `VanishPlugin.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper;

import org.bukkit.plugin.java.JavaPlugin;

public final class VanishPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
    }

    @Override
    public void onDisable() {
    }
}
```

- [ ] Copy the playbook's style files unchanged:

```sh
P=~/.claude/plugins/cache/paper-plugin-playbook/paper-plugin-playbook/0.1.0/skills/project-setup/references
mkdir -p config/checkstyle
cp "$P/checkstyle.xml" config/checkstyle/checkstyle.xml
cp "$P/editorconfig.txt" .editorconfig
```

- [ ] Write `.gitignore`:

```text
.gradle/
build/
run/
.idea/
*.iml
.DS_Store
.claude/settings.local.json
```

- [ ] Write `.gitattributes`:

```text
* text=auto eol=lf
*.bat text eol=crlf
```

- [ ] Generate the wrapper: `gradle wrapper --gradle-version 9.3.0`
- [ ] Write the starter `CLAUDE.md`:

```markdown
# Vanish

Paper plugin that makes staff undetectable to ordinary players. Spec:
`docs/superpowers/specs/2026-11-01-vanish-paper-plugin-design.md`. Plans: `docs/superpowers/plans/`.

Follows `paper-plugin-playbook`.

## Build

- `./gradlew build`: everything, Checkstyle included
- `./gradlew test`: every module's tests
- `./gradlew :platform:paper-plugin:runServer`: Paper 26.3 test server with PacketEvents

Java 25, Paper 26.3, PacketEvents 2.14.0 or later (required, not shaded).

## Modules

| Module | Holds |
|---|---|
| `api` | `VanishApi` and events. Depends on Paper |
| `core` | Rules with no Paper dependency |
| `platform:paper-plugin` | The plugin. Jar: `vanish-paper-<version>.jar` |
```

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*PluginDescriptorTest"`. Expect PASS, 2 tests. This is the one task whose test cannot be seen failing first, because no build exists to run it until the scaffold does. To confirm it tests something, temporarily change `main:` in `paper-plugin.yml`, see the first test fail, and change it back.
- [ ] Run `./gradlew build`. Expect `BUILD SUCCESSFUL` with `checkstyleMain` and `test` run. Record the test counts as the baseline.
- [ ] Commit: `Scaffold Vanish multi-module build`

---

## Task 2: Layer levels and the visibility rule

**Files:**
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/visibility/LayerLevels.java`
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/visibility/VisibilityRules.java`
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/visibility/VisibilityPolicy.java`
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/visibility/ViewerAccess.java`
- Test: `core/src/test/java/com/minecraftcitiesnetwork/vanish/core/visibility/LayerLevelsTest.java`
- Test: `core/src/test/java/com/minecraftcitiesnetwork/vanish/core/visibility/VisibilityRulesTest.java`

**Interfaces:**
- `static int LayerLevels.highest(IntPredicate holdsLevel, boolean holdsBare, int maxLevel)`
- `record VisibilityPolicy(boolean layersEnabled, boolean seePermissionEnabled)`
- `record ViewerAccess(boolean holdsSee, int seeLevel)`
- `static boolean VisibilityRules.canSee(VisibilityPolicy policy, ViewerAccess viewer, int targetUseLevel)`

- [ ] Write the failing tests.

`LayerLevelsTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.visibility;

import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class LayerLevelsTest {

    @Test
    void theHighestHeldLevelWins() {
        Set<Integer> held = Set.of(3, 7);
        Assertions.assertEquals(7, LayerLevels.highest(held::contains, false, 100));
    }

    @Test
    void theBarePermissionAloneCountsAsLevelOne() {
        Assertions.assertEquals(1, LayerLevels.highest(level -> false, true, 100));
    }

    @Test
    void holdingNothingIsLevelZero() {
        Assertions.assertEquals(0, LayerLevels.highest(level -> false, false, 100));
    }

    @Test
    void aLevelAboveTheMaximumIsIgnored() {
        Assertions.assertEquals(0, LayerLevels.highest(level -> level == 101, false, 100));
    }

    @Test
    void aLevelAtTheMaximumCounts() {
        Assertions.assertEquals(100, LayerLevels.highest(level -> level == 100, false, 100));
    }
}
```

`VisibilityRulesTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.visibility;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VisibilityRulesTest {

    private static final VisibilityPolicy LAYERS_OFF = new VisibilityPolicy(false, true);
    private static final VisibilityPolicy LAYERS_OFF_NO_SEE = new VisibilityPolicy(false, false);
    private static final VisibilityPolicy LAYERS_ON = new VisibilityPolicy(true, true);

    @Test
    void withLayersOffAViewerHoldingSeeSeesTheTarget() {
        Assertions.assertTrue(VisibilityRules.canSee(LAYERS_OFF, new ViewerAccess(true, 0), 0));
    }

    @Test
    void withLayersOffAViewerWithoutSeeDoesNot() {
        Assertions.assertFalse(VisibilityRules.canSee(LAYERS_OFF, new ViewerAccess(false, 0), 0));
    }

    @Test
    void withTheSeePermissionDisabledNobodySeesVanishedPlayers() {
        Assertions.assertFalse(VisibilityRules.canSee(LAYERS_OFF_NO_SEE, new ViewerAccess(true, 0), 0));
    }

    @Test
    void withLayersOnAnEqualLevelSeesTheTarget() {
        Assertions.assertTrue(VisibilityRules.canSee(LAYERS_ON, new ViewerAccess(true, 5), 5));
    }

    @Test
    void withLayersOnALowerLevelDoesNot() {
        Assertions.assertFalse(VisibilityRules.canSee(LAYERS_ON, new ViewerAccess(true, 4), 5));
    }

    @Test
    void aSeeLevelOfZeroNeverSees() {
        Assertions.assertFalse(VisibilityRules.canSee(LAYERS_ON, new ViewerAccess(false, 0), 0));
    }

    @Test
    void aTargetUseLevelOfZeroCountsAsOne() {
        Assertions.assertTrue(VisibilityRules.canSee(LAYERS_ON, new ViewerAccess(true, 1), 0));
    }
}
```

- [ ] Run `./gradlew :core:test --tests "*.visibility.*"`. Expect FAIL: the classes do not exist (compilation error naming `LayerLevels` and `VisibilityRules`).
- [ ] Implement.

`LayerLevels.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.visibility;

import java.util.function.IntPredicate;
import org.jetbrains.annotations.NotNull;

/** Works out a player's see or use level from the level permissions they hold. */
public final class LayerLevels {

    private LayerLevels() {
    }

    /**
     * The highest level from 1 to {@code maxLevel} the player holds; otherwise 1 if they hold the
     * bare permission, or 0 if they hold neither.
     */
    public static int highest(@NotNull IntPredicate holdsLevel, boolean holdsBare, int maxLevel) {
        for (int level = maxLevel; level >= 1; level--) {
            if (holdsLevel.test(level)) {
                return level;
            }
        }
        return holdsBare ? 1 : 0;
    }
}
```

`VisibilityPolicy.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.visibility;

/** The server-wide settings that decide how visibility is worked out. */
public record VisibilityPolicy(boolean layersEnabled, boolean seePermissionEnabled) {
}
```

`ViewerAccess.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.visibility;

/** What a viewer holds: the bare see permission, and their see level when layers are on. */
public record ViewerAccess(boolean holdsSee, int seeLevel) {
}
```

`VisibilityRules.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.visibility;

import org.jetbrains.annotations.NotNull;

/** Whether a viewer sees a vanished player. A player always sees themselves; callers check that first. */
public final class VisibilityRules {

    private VisibilityRules() {
    }

    public static boolean canSee(@NotNull VisibilityPolicy policy, @NotNull ViewerAccess viewer, int targetUseLevel) {
        if (!policy.layersEnabled()) {
            return policy.seePermissionEnabled() && viewer.holdsSee();
        }
        // A use level of 0 still needs see level 1, so a vanished player is never visible to everyone.
        return viewer.seeLevel() > 0 && viewer.seeLevel() >= Math.max(1, targetUseLevel);
    }
}
```

- [ ] Run the same command and expect PASS, 12 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add layer levels and the visibility rule`

---

## Task 3: Suggestion name filter

**Files:**
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/suggestion/SuggestionNameFilter.java`
- Test: `core/src/test/java/com/minecraftcitiesnetwork/vanish/core/suggestion/SuggestionNameFilterTest.java`

**Interfaces:** `static boolean SuggestionNameFilter.mentionsHiddenName(String text, Set<String> hiddenLowerCaseNames)`. Plan 3's event filter and packet filter both call it, on a suggestion's text and on its tooltip's plain text.

- [ ] Write the failing test:

```java
package com.minecraftcitiesnetwork.vanish.core.suggestion;

import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SuggestionNameFilterTest {

    private static final Set<String> HIDDEN = Set.of("steve", "12345");

    @Test
    void anExactNameMatches() {
        Assertions.assertTrue(SuggestionNameFilter.mentionsHiddenName("Steve", HIDDEN));
    }

    @Test
    void matchingIgnoresCase() {
        Assertions.assertTrue(SuggestionNameFilter.mentionsHiddenName("sTeVe", HIDDEN));
    }

    @Test
    void aNameInsideLongerTextMatches() {
        Assertions.assertTrue(SuggestionNameFilter.mentionsHiddenName("team:Steve", HIDDEN));
    }

    @Test
    void aNameInATooltipSentenceMatches() {
        Assertions.assertTrue(SuggestionNameFilter.mentionsHiddenName("Steve (online)", HIDDEN));
    }

    @Test
    void partOfAWordDoesNotMatch() {
        Assertions.assertFalse(SuggestionNameFilter.mentionsHiddenName("Stevenson", HIDDEN));
    }

    @Test
    void anAllDigitNameMatches() {
        Assertions.assertTrue(SuggestionNameFilter.mentionsHiddenName("12345", HIDDEN));
    }

    @Test
    void nothingMatchesWhenNobodyIsHidden() {
        Assertions.assertFalse(SuggestionNameFilter.mentionsHiddenName("Steve", Set.of()));
    }

    @Test
    void emptyTextDoesNotMatch() {
        Assertions.assertFalse(SuggestionNameFilter.mentionsHiddenName("", HIDDEN));
    }
}
```

- [ ] Run `./gradlew :core:test --tests "*SuggestionNameFilterTest"`. Expect FAIL: `SuggestionNameFilter` does not exist.
- [ ] Implement:

```java
package com.minecraftcitiesnetwork.vanish.core.suggestion;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.jetbrains.annotations.NotNull;

/** Decides whether a suggestion would reveal a hidden player's name. */
public final class SuggestionNameFilter {

    // Everything that cannot appear in a player name separates words, so "team:Steve" holds the
    // word "Steve" while "Stevenson" does not.
    private static final Pattern SEPARATOR = Pattern.compile("[^A-Za-z0-9_]+");

    private SuggestionNameFilter() {
    }

    /** @param hiddenLowerCaseNames names hidden from the viewer, lower-cased with {@link Locale#ROOT} */
    public static boolean mentionsHiddenName(@NotNull String text, @NotNull Set<String> hiddenLowerCaseNames) {
        if (hiddenLowerCaseNames.isEmpty() || text.isEmpty()) {
            return false;
        }
        for (String word : SEPARATOR.split(text)) {
            if (!word.isEmpty() && hiddenLowerCaseNames.contains(word.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}
```

- [ ] Run the same command and expect PASS, 8 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add the suggestion name filter`

---

## Task 4: Chat suffix rule

**Files:**
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/chat/ChatSuffixRule.java`
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/chat/ChatDecision.java`
- Test: `core/src/test/java/com/minecraftcitiesnetwork/vanish/core/chat/ChatSuffixRuleTest.java`

**Interfaces:**
- `sealed interface ChatSuffixRule` with `Off`, `Deny`, `RequireSuffix(String suffix)`, `static ChatSuffixRule fromSetting(String)`, `ChatDecision decide(String plainMessage)`
- `sealed interface ChatDecision` with `Send(String message)`, `Denied()`, `MissingSuffix(String suffix)`

- [ ] Write the failing test:

```java
package com.minecraftcitiesnetwork.vanish.core.chat;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ChatSuffixRuleTest {

    @Test
    void offAndBlankSettingsAllowEverything() {
        Assertions.assertInstanceOf(ChatSuffixRule.Off.class, ChatSuffixRule.fromSetting("off"));
        Assertions.assertInstanceOf(ChatSuffixRule.Off.class, ChatSuffixRule.fromSetting("OFF"));
        Assertions.assertInstanceOf(ChatSuffixRule.Off.class, ChatSuffixRule.fromSetting(""));
    }

    @Test
    void denyBlocksEveryMessage() {
        ChatSuffixRule rule = ChatSuffixRule.fromSetting("deny");
        Assertions.assertInstanceOf(ChatDecision.Denied.class, rule.decide("hello"));
    }

    @Test
    void anyOtherSettingIsTheSuffix() {
        Assertions.assertEquals(new ChatSuffixRule.RequireSuffix("/"), ChatSuffixRule.fromSetting("/"));
    }

    @Test
    void aMessageWithoutTheSuffixIsHeldBack() {
        ChatSuffixRule rule = ChatSuffixRule.fromSetting("/");
        Assertions.assertEquals(new ChatDecision.MissingSuffix("/"), rule.decide("hello"));
    }

    @Test
    void aMessageWithTheSuffixIsSentWithoutIt() {
        ChatSuffixRule rule = ChatSuffixRule.fromSetting("/");
        Assertions.assertEquals(new ChatDecision.Send("hello"), rule.decide("hello/"));
    }

    @Test
    void aSuffixLongerThanOneCharacterIsTrimmedWhole() {
        ChatSuffixRule rule = ChatSuffixRule.fromSetting("!!");
        Assertions.assertEquals(new ChatDecision.Send("hello"), rule.decide("hello!!"));
    }

    @Test
    void aMessageThatIsOnlyTheSuffixIsHeldBack() {
        ChatSuffixRule rule = ChatSuffixRule.fromSetting("/");
        Assertions.assertEquals(new ChatDecision.MissingSuffix("/"), rule.decide("/"));
    }

    @Test
    void offSendsTheMessageUnchanged() {
        Assertions.assertEquals(new ChatDecision.Send("hello/"), ChatSuffixRule.fromSetting("off").decide("hello/"));
    }
}
```

- [ ] Run `./gradlew :core:test --tests "*ChatSuffixRuleTest"`. Expect FAIL: the types do not exist.
- [ ] Implement.

`ChatDecision.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.chat;

import org.jetbrains.annotations.NotNull;

/** What happens to a vanished player's chat message. */
public sealed interface ChatDecision {

    record Send(@NotNull String message) implements ChatDecision {
    }

    record Denied() implements ChatDecision {
    }

    record MissingSuffix(@NotNull String suffix) implements ChatDecision {
    }
}
```

`ChatSuffixRule.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.chat;

import org.jetbrains.annotations.NotNull;

/** The {@code require-chat-suffix} setting: off, deny, or a suffix a vanished player must type. */
public sealed interface ChatSuffixRule {

    record Off() implements ChatSuffixRule {
    }

    record Deny() implements ChatSuffixRule {
    }

    record RequireSuffix(@NotNull String suffix) implements ChatSuffixRule {
    }

    static @NotNull ChatSuffixRule fromSetting(@NotNull String setting) {
        String trimmed = setting.strip();
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("off")) {
            return new Off();
        }
        if (trimmed.equalsIgnoreCase("deny")) {
            return new Deny();
        }
        return new RequireSuffix(trimmed);
    }

    /** @param plainMessage the message as plain text */
    default @NotNull ChatDecision decide(@NotNull String plainMessage) {
        return switch (this) {
            case Off _ -> new ChatDecision.Send(plainMessage);
            case Deny _ -> new ChatDecision.Denied();
            case RequireSuffix require -> {
                String suffix = require.suffix();
                if (!plainMessage.endsWith(suffix)) {
                    yield new ChatDecision.MissingSuffix(suffix);
                }
                String trimmed = plainMessage.substring(0, plainMessage.length() - suffix.length());
                // Only the suffix: nothing to send, so treat it as a message still missing its suffix.
                yield trimmed.isBlank() ? new ChatDecision.MissingSuffix(suffix) : new ChatDecision.Send(trimmed);
            }
        };
    }
}
```

- [ ] Run the same command and expect PASS, 8 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add the chat suffix rule`

---

## Task 5: Command template and command list rules

**Files:**
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/command/CommandLines.java`
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/command/CommandTemplateMatcher.java`
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/command/CommandListRule.java`
- Test: `core/src/test/java/com/minecraftcitiesnetwork/vanish/core/command/CommandTemplateMatcherTest.java`
- Test: `core/src/test/java/com/minecraftcitiesnetwork/vanish/core/command/CommandListRuleTest.java`

**Interfaces:**
- `static List<String> CommandLines.words(String commandLine)`: words without the leading slash
- `static String CommandLines.label(String commandLine)`: first word, no slash, no namespace, lower case
- `static Optional<String> CommandTemplateMatcher.target(String template, String commandLine)`
- `static boolean CommandListRule.isBlocked(String commandLine, List<String> listed, boolean whitelist, Set<String> alwaysAllowed)`

- [ ] Write the failing tests.

`CommandTemplateMatcherTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class CommandTemplateMatcherTest {

    @Test
    void theWordInTheTargetPositionIsReturned() {
        Assertions.assertEquals(Optional.of("Steve"), CommandTemplateMatcher.target("/msg <vanished>", "/msg Steve hello"));
    }

    @Test
    void aNamespaceOnTheCommandIsIgnored() {
        Assertions.assertEquals(Optional.of("Steve"), CommandTemplateMatcher.target("/msg <vanished>", "/essentials:msg Steve hi"));
    }

    @Test
    void matchingIgnoresCase() {
        Assertions.assertEquals(Optional.of("Steve"), CommandTemplateMatcher.target("/msg <vanished>", "/MSG Steve"));
    }

    @Test
    void aCommandWithNoArgumentsDoesNotMatch() {
        Assertions.assertEquals(Optional.empty(), CommandTemplateMatcher.target("/msg <vanished>", "/msg"));
    }

    @Test
    void aLongerCommandNameDoesNotMatch() {
        Assertions.assertEquals(Optional.empty(), CommandTemplateMatcher.target("/msg <vanished>", "/msgs Steve"));
    }

    @Test
    void aMultiWordTemplateMatchesEveryWordBeforeTheTarget() {
        Assertions.assertEquals(Optional.of("Steve"), CommandTemplateMatcher.target("/mail send <vanished>", "/mail send Steve hi"));
        Assertions.assertEquals(Optional.empty(), CommandTemplateMatcher.target("/mail send <vanished>", "/mail read Steve"));
    }

    @Test
    void aTemplateWithoutTheTargetNeverMatches() {
        Assertions.assertEquals(Optional.empty(), CommandTemplateMatcher.target("/msg", "/msg Steve"));
    }
}
```

`CommandListRuleTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class CommandListRuleTest {

    private static final Set<String> OWN = Set.of("vanish", "v", "vlist");

    @Test
    void anEmptyListBlocksNothing() {
        Assertions.assertFalse(CommandListRule.isBlocked("/home", List.of(), false, OWN));
        Assertions.assertFalse(CommandListRule.isBlocked("/home", List.of(), true, OWN));
    }

    @Test
    void aBlacklistBlocksListedCommands() {
        Assertions.assertTrue(CommandListRule.isBlocked("/home bed", List.of("home"), false, OWN));
        Assertions.assertFalse(CommandListRule.isBlocked("/spawn", List.of("home"), false, OWN));
    }

    @Test
    void aWhitelistAllowsOnlyListedCommands() {
        Assertions.assertFalse(CommandListRule.isBlocked("/home", List.of("home"), true, OWN));
        Assertions.assertTrue(CommandListRule.isBlocked("/spawn", List.of("home"), true, OWN));
    }

    @Test
    void aWhitelistAlwaysAllowsThePluginsOwnCommands() {
        Assertions.assertFalse(CommandListRule.isBlocked("/v", List.of("home"), true, OWN));
    }

    @Test
    void theNamespaceAndCaseAreIgnored() {
        Assertions.assertTrue(CommandListRule.isBlocked("/Essentials:HOME", List.of("home"), false, OWN));
        Assertions.assertTrue(CommandListRule.isBlocked("/home", List.of("HOME"), false, OWN));
    }

    @Test
    void anAliasNotOnTheListIsNotResolved() {
        Assertions.assertFalse(CommandListRule.isBlocked("/h", List.of("home"), false, OWN));
    }
}
```

- [ ] Run `./gradlew :core:test --tests "*.command.*"`. Expect FAIL: the classes do not exist.
- [ ] Implement.

`CommandLines.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.List;
import java.util.Locale;
import org.jetbrains.annotations.NotNull;

/** Splits a typed command line into words. */
public final class CommandLines {

    private CommandLines() {
    }

    /** The words of a command line, without its leading slash. */
    public static @NotNull List<String> words(@NotNull String commandLine) {
        String trimmed = commandLine.strip();
        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.isEmpty()) {
            return List.of();
        }
        return List.of(trimmed.split("\\s+"));
    }

    /** The command's name: the first word, without slash or {@code plugin:} namespace, in lower case. */
    public static @NotNull String label(@NotNull String commandLine) {
        List<String> words = words(commandLine);
        return words.isEmpty() ? "" : stripNamespace(words.getFirst()).toLowerCase(Locale.ROOT);
    }

    static @NotNull String stripNamespace(@NotNull String word) {
        int colon = word.indexOf(':');
        return colon < 0 ? word : word.substring(colon + 1);
    }
}
```

`CommandTemplateMatcher.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.List;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/** Matches a typed command against a {@code custom-command-messages} template such as {@code /msg <vanished>}. */
public final class CommandTemplateMatcher {

    private static final String TARGET = "<vanished>";

    private CommandTemplateMatcher() {
    }

    /** The word in the template's {@code <vanished>} position, if every word before it matches. */
    public static @NotNull Optional<String> target(@NotNull String template, @NotNull String commandLine) {
        List<String> templateWords = CommandLines.words(template);
        List<String> typedWords = CommandLines.words(commandLine);
        int targetIndex = templateWords.indexOf(TARGET);
        if (targetIndex < 1 || typedWords.size() <= targetIndex) {
            return Optional.empty();
        }
        for (int index = 0; index < targetIndex; index++) {
            String expected = templateWords.get(index);
            String typed = typedWords.get(index);
            if (index == 0) {
                expected = CommandLines.stripNamespace(expected);
                typed = CommandLines.stripNamespace(typed);
            }
            if (!expected.equalsIgnoreCase(typed)) {
                return Optional.empty();
            }
        }
        return Optional.of(typedWords.get(targetIndex));
    }
}
```

`CommandListRule.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/** The vanished command blacklist or whitelist. Only the first word is checked; aliases are not resolved. */
public final class CommandListRule {

    private CommandListRule() {
    }

    /** @param alwaysAllowed this plugin's own command labels, allowed in whitelist mode */
    public static boolean isBlocked(@NotNull String commandLine, @NotNull List<String> listed, boolean whitelist,
                                    @NotNull Set<String> alwaysAllowed) {
        if (listed.isEmpty()) {
            return false;
        }
        String label = CommandLines.label(commandLine);
        if (whitelist && containsIgnoringCase(alwaysAllowed, label)) {
            return false;
        }
        boolean onList = containsIgnoringCase(listed, label);
        return whitelist != onList;
    }

    private static boolean containsIgnoringCase(@NotNull Collection<String> values, @NotNull String label) {
        for (String value : values) {
            if (value.equalsIgnoreCase(label)) {
                return true;
            }
        }
        return false;
    }
}
```

- [ ] Run the same command and expect PASS, 13 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add command template and command list rules`

---

## Task 6: PacketEvents version check

**Files:**
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/compat/PacketEventsVersion.java`
- Test: `core/src/test/java/com/minecraftcitiesnetwork/vanish/core/compat/PacketEventsVersionTest.java`

**Interfaces:** `static final String PacketEventsVersion.MINIMUM`; `static boolean PacketEventsVersion.isSupported(String version)`.

- [ ] Write the failing test:

```java
package com.minecraftcitiesnetwork.vanish.core.compat;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PacketEventsVersionTest {

    @Test
    void theMinimumIsSupported() {
        Assertions.assertTrue(PacketEventsVersion.isSupported("2.14.0"));
    }

    @Test
    void aBuildSuffixIsIgnored() {
        Assertions.assertTrue(PacketEventsVersion.isSupported("2.14.1+abc1234-SNAPSHOT"));
    }

    @Test
    void anOlderPatchReleaseIsRejected() {
        Assertions.assertFalse(PacketEventsVersion.isSupported("2.13.9"));
    }

    @Test
    void versionsCompareAsNumbersNotText() {
        Assertions.assertFalse(PacketEventsVersion.isSupported("2.9.0"));
        Assertions.assertTrue(PacketEventsVersion.isSupported("10.0.0"));
    }

    @Test
    void aMissingPatchNumberCountsAsZero() {
        Assertions.assertTrue(PacketEventsVersion.isSupported("3.0"));
    }

    @Test
    void textThatIsNotAVersionIsRejected() {
        Assertions.assertFalse(PacketEventsVersion.isSupported("missing"));
    }
}
```

- [ ] Run `./gradlew :core:test --tests "*PacketEventsVersionTest"`. Expect FAIL: the class does not exist.
- [ ] Implement:

```java
package com.minecraftcitiesnetwork.vanish.core.compat;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jetbrains.annotations.NotNull;

/** PacketEvents 2.14.0 is the first release that supports Minecraft 26.3. */
public final class PacketEventsVersion {

    public static final String MINIMUM = "2.14.0";

    private static final Pattern LEADING_NUMBERS = Pattern.compile("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?");
    private static final int[] MINIMUM_PARTS = {2, 14, 0};

    private PacketEventsVersion() {
    }

    public static boolean isSupported(@NotNull String version) {
        Matcher matcher = LEADING_NUMBERS.matcher(version.strip());
        if (!matcher.find()) {
            return false;
        }
        int[] parts = {
                Integer.parseInt(matcher.group(1)),
                Integer.parseInt(matcher.group(2)),
                matcher.group(3) == null ? 0 : Integer.parseInt(matcher.group(3))
        };
        for (int index = 0; index < parts.length; index++) {
            if (parts[index] != MINIMUM_PARTS[index]) {
                return parts[index] > MINIMUM_PARTS[index];
            }
        }
        return true;
    }
}
```

- [ ] Run the same command and expect PASS, 6 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add the PacketEvents version check`

---

## Task 7: Config file loading

**Files:**
- Create: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/config/ConfigFiles.java`
- Create: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/config/MissingKeys.java`
- Test: `platform/paper-plugin/src/test/java/com/minecraftcitiesnetwork/vanish/paper/config/MissingKeysTest.java`
- Test: `platform/paper-plugin/src/test/java/com/minecraftcitiesnetwork/vanish/paper/config/ConfigFilesTest.java`
- Test resource: `platform/paper-plugin/src/test/resources/sample.yml`

**Interfaces:**
- `static List<String> MissingKeys.find(ConfigurationNode bundled, ConfigurationNode operator)`
- `static String MissingKeys.dottedPath(ConfigurationNode node)`
- `static ConfigFiles.LoadedFile ConfigFiles.load(Path dataFolder, String name, Logger logger) throws IOException`
- `static String ConfigFiles.bundledText(String name) throws IOException`
- `record ConfigFiles.LoadedFile(ConfigurationNode operator, ConfigurationNode bundled)`

**Why:** both `settings.yml` and `messages.yml` follow the same rules from the `configuration` skill. The bundled file is copied only when the operator's is missing, never written over afterwards, mirrored to `defaults/` on every start, and compared for missing keys.

- [ ] Write the failing tests.

`sample.yml`:

```yaml
top: 1
section:
  inner: true
  nested:
    deep: text
```

`MissingKeysTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.config;

import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

class MissingKeysTest {

    private static ConfigurationNode yaml(String text) throws ConfigurateException {
        return YamlConfigurationLoader.builder().buildAndLoadString(text);
    }

    @Test
    void identicalFilesHaveNoMissingKeys() throws ConfigurateException {
        String text = "a: 1\nb:\n  c: 2\n";
        Assertions.assertEquals(List.of(), MissingKeys.find(yaml(text), yaml(text)));
    }

    @Test
    void aMissingNestedKeyIsReportedByItsDottedPath() throws ConfigurateException {
        Assertions.assertEquals(List.of("b.d"), MissingKeys.find(yaml("a: 1\nb:\n  c: 2\n  d: 3\n"), yaml("a: 1\nb:\n  c: 2\n")));
    }

    @Test
    void aMissingSectionIsReportedOnceNotPerChild() throws ConfigurateException {
        Assertions.assertEquals(List.of("b"), MissingKeys.find(yaml("a: 1\nb:\n  c: 2\n  d: 3\n"), yaml("a: 1\n")));
    }

    @Test
    void extraKeysInTheOperatorFileAreNotReported() throws ConfigurateException {
        Assertions.assertEquals(List.of(), MissingKeys.find(yaml("a: 1\n"), yaml("a: 1\nmine: 2\n")));
    }
}
```

`ConfigFilesTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFilesTest {

    private static final Logger LOGGER = Logger.getLogger(ConfigFilesTest.class.getName());

    @Test
    void theBundledFileIsCopiedWhenTheOperatorHasNone(@TempDir Path dataFolder) throws IOException {
        ConfigFiles.load(dataFolder, "sample.yml", LOGGER);
        Assertions.assertEquals(ConfigFiles.bundledText("sample.yml"),
                Files.readString(dataFolder.resolve("sample.yml"), StandardCharsets.UTF_8));
    }

    @Test
    void theOperatorFileIsNeverOverwritten(@TempDir Path dataFolder) throws IOException {
        Files.writeString(dataFolder.resolve("sample.yml"), "# mine\ntop: 5\n", StandardCharsets.UTF_8);
        ConfigFiles.LoadedFile file = ConfigFiles.load(dataFolder, "sample.yml", LOGGER);
        Assertions.assertEquals("# mine\ntop: 5\n", Files.readString(dataFolder.resolve("sample.yml"), StandardCharsets.UTF_8));
        Assertions.assertEquals(5, file.operator().node("top").getInt());
    }

    @Test
    void theDefaultsCopyIsRewrittenOnEveryLoad(@TempDir Path dataFolder) throws IOException {
        Files.createDirectories(dataFolder.resolve("defaults"));
        Files.writeString(dataFolder.resolve("defaults").resolve("sample.yml"), "stale: true\n", StandardCharsets.UTF_8);
        ConfigFiles.load(dataFolder, "sample.yml", LOGGER);
        Assertions.assertEquals(ConfigFiles.bundledText("sample.yml"),
                Files.readString(dataFolder.resolve("defaults").resolve("sample.yml"), StandardCharsets.UTF_8));
    }

    @Test
    void theBundledNodeIsReturnedForMerging(@TempDir Path dataFolder) throws IOException {
        Files.writeString(dataFolder.resolve("sample.yml"), "top: 5\n", StandardCharsets.UTF_8);
        ConfigFiles.LoadedFile file = ConfigFiles.load(dataFolder, "sample.yml", LOGGER);
        Assertions.assertEquals("text", file.bundled().node("section", "nested", "deep").getString());
    }

    @Test
    void aFileMissingFromTheJarFailsTheLoad(@TempDir Path dataFolder) {
        Assertions.assertThrows(IOException.class, () -> ConfigFiles.load(dataFolder, "absent.yml", LOGGER));
    }
}
```

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*.config.*"`. Expect FAIL: `MissingKeys` and `ConfigFiles` do not exist.
- [ ] Implement.

`MissingKeys.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;

/** Finds keys the bundled file has and the operator's file lacks, so an upgrade does not add them silently. */
public final class MissingKeys {

    private MissingKeys() {
    }

    public static @NotNull List<String> find(@NotNull ConfigurationNode bundled, @NotNull ConfigurationNode operator) {
        List<String> missing = new ArrayList<>();
        collect(bundled, operator, missing);
        return missing;
    }

    public static @NotNull String dottedPath(@NotNull ConfigurationNode node) {
        StringBuilder path = new StringBuilder();
        for (Object part : node.path()) {
            if (!path.isEmpty()) {
                path.append('.');
            }
            path.append(part);
        }
        return path.toString();
    }

    private static void collect(@NotNull ConfigurationNode bundled, @NotNull ConfigurationNode operator,
                                @NotNull List<String> missing) {
        for (Map.Entry<Object, ? extends ConfigurationNode> entry : bundled.childrenMap().entrySet()) {
            ConfigurationNode theirs = operator.node(entry.getKey());
            if (theirs.virtual()) {
                missing.add(dottedPath(entry.getValue()));
            } else if (entry.getValue().isMap()) {
                collect(entry.getValue(), theirs, missing);
            }
        }
    }
}
```

`ConfigFiles.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.config;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.NodeStyle;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

/**
 * Loads an operator-editable file. The bundled copy is written only when the operator has none, and
 * the operator's file is never saved back: re-saving through Configurate would strip their comments.
 */
public final class ConfigFiles {

    private static final String DEFAULTS_FOLDER = "defaults";

    private ConfigFiles() {
    }

    public static @NotNull LoadedFile load(@NotNull Path dataFolder, @NotNull String name, @NotNull Logger logger)
            throws IOException {
        String bundledText = bundledText(name);
        Path defaults = dataFolder.resolve(DEFAULTS_FOLDER);
        Files.createDirectories(defaults);
        // Rewritten every start so `diff defaults/<name> <name>` shows what a new version added.
        Files.writeString(defaults.resolve(name), bundledText, StandardCharsets.UTF_8);
        Path file = dataFolder.resolve(name);
        if (Files.notExists(file)) {
            Files.writeString(file, bundledText, StandardCharsets.UTF_8);
        }
        ConfigurationNode operator = YamlConfigurationLoader.builder()
                .path(file)
                .nodeStyle(NodeStyle.BLOCK)
                .build()
                .load();
        ConfigurationNode bundled = YamlConfigurationLoader.builder()
                .source(() -> new BufferedReader(new StringReader(bundledText)))
                .nodeStyle(NodeStyle.BLOCK)
                .build()
                .load();
        List<String> missing = MissingKeys.find(bundled, operator);
        if (!missing.isEmpty()) {
            logger.warning(name + " lacks keys this version added: " + String.join(", ", missing)
                    + ". Compare it with " + DEFAULTS_FOLDER + "/" + name + ".");
        }
        return new LoadedFile(operator, bundled);
    }

    public static @NotNull String bundledText(@NotNull String name) throws IOException {
        try (InputStream stream = ConfigFiles.class.getResourceAsStream("/" + name)) {
            if (stream == null) {
                throw new IOException(name + " is missing from the plugin jar");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** The operator's file as loaded, and the bundled default for comparison or merging. */
    public record LoadedFile(@NotNull ConfigurationNode operator, @NotNull ConfigurationNode bundled) {
    }
}
```

- [ ] Run the same command and expect PASS, 9 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add config file loading with defaults copy and missing-key warning`

---

## Task 8: Settings

**Files:**
- Create in `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/settings/`: `VanishSettings.java`, `StateSettings.java`, `LayerSettings.java`, `InvisibilitySettings.java`, `GameplaySettings.java`, `FlySettings.java`, `GameModeSettings.java`, `GameModeRule.java`, `MessageSettings.java`, `BroadcastSettings.java`, `BroadcastAudience.java`, `RestrictionSettings.java`, `CommandRestrictionSettings.java`, `ServerListSettings.java`, `CompatibilitySettings.java`, `SettingsLoader.java`
- Create: `platform/paper-plugin/src/main/resources/settings.yml`
- Test: `platform/paper-plugin/src/test/java/com/minecraftcitiesnetwork/vanish/paper/settings/SettingsLoaderTest.java`

**Interfaces:**
- `static VanishSettings SettingsLoader.load(Path dataFolder, Logger logger) throws IOException`
- `VanishSettings` with components `state`, `layers`, `invisibility`, `gameplay`, `messages`, `restrictions`, `serverList`, `compatibility`, `debug`
- `ChatSuffixRule InvisibilitySettings.chatSuffixRule()`
- `String GameModeRule.forWorld(String world)`: upper case, a game mode name or `KEEP`
- `BroadcastAudience BroadcastSettings.audienceType()`

- [ ] Write the failing test, `SettingsLoaderTest.java`. This is the playbook's guard test that the bundled file parses, plus the rules that protect against bad operator values:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import com.minecraftcitiesnetwork.vanish.core.chat.ChatSuffixRule;
import com.minecraftcitiesnetwork.vanish.paper.config.ConfigFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsLoaderTest {

    private static final Logger LOGGER = Logger.getLogger(SettingsLoaderTest.class.getName());

    private static void writeBundledWith(Path dataFolder, String from, String to) throws IOException {
        String text = ConfigFiles.bundledText(SettingsLoader.FILE_NAME);
        Assertions.assertTrue(text.contains(from), "the bundled settings.yml no longer contains: " + from);
        Files.writeString(dataFolder.resolve(SettingsLoader.FILE_NAME), text.replace(from, to), StandardCharsets.UTF_8);
    }

    @Test
    void theBundledSettingsParse(@TempDir Path dataFolder) throws IOException {
        VanishSettings settings = SettingsLoader.load(dataFolder, LOGGER);
        Assertions.assertEquals(100, settings.layers().maxLevel());
        Assertions.assertTrue(settings.state().checkPermissionOnLogin());
        Assertions.assertEquals(BroadcastAudience.EVERYONE, settings.messages().broadcast().audienceType());
        Assertions.assertInstanceOf(ChatSuffixRule.Off.class, settings.invisibility().chatSuffixRule());
        Assertions.assertEquals("KEEP", settings.gameplay().gamemode().onVanish().forWorld("world"));
        Assertions.assertFalse(settings.debug());
    }

    @Test
    void aMaxLevelOfZeroUsesTheDefault(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "max-level: 100", "max-level: 0");
        Assertions.assertEquals(100, SettingsLoader.load(dataFolder, LOGGER).layers().maxLevel());
    }

    @Test
    void aNegativeGracePeriodIsClampedToZero(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "post-reappear-damage-grace-seconds: 0", "post-reappear-damage-grace-seconds: -5");
        Assertions.assertEquals(0, SettingsLoader.load(dataFolder, LOGGER).invisibility().postReappearDamageGraceSeconds());
    }

    @Test
    void aPerWorldGameModeOverridesTheDefault(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "on-vanish: { default: KEEP, worlds: {} }",
                "on-vanish: { default: KEEP, worlds: { creative_world: creative } }");
        GameModeRule rule = SettingsLoader.load(dataFolder, LOGGER).gameplay().gamemode().onVanish();
        Assertions.assertEquals("CREATIVE", rule.forWorld("creative_world"));
        Assertions.assertEquals("KEEP", rule.forWorld("world"));
    }

    @Test
    void anUnknownGameModeFailsTheLoad(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "on-vanish: { default: KEEP, worlds: {} }", "on-vanish: { default: FLYING, worlds: {} }");
        Assertions.assertThrows(IOException.class, () -> SettingsLoader.load(dataFolder, LOGGER));
    }

    @Test
    void anUnknownAudienceFailsTheLoad(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "audience: everyone", "audience: everybody");
        Assertions.assertThrows(IOException.class, () -> SettingsLoader.load(dataFolder, LOGGER));
    }

    @Test
    void aMissingRequiredListFailsTheLoad(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "  vanish-commands: []\n", "");
        Assertions.assertThrows(IOException.class, () -> SettingsLoader.load(dataFolder, LOGGER));
    }
}
```

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*SettingsLoaderTest"`. Expect FAIL: the settings types do not exist.
- [ ] Write `platform/paper-plugin/src/main/resources/settings.yml`:

```yaml
# Vanish settings. A reference copy of this file's defaults is written to defaults/settings.yml on
# every start. Run /vanish reload after editing.

state:
  # Vanish players with vanish.joinvanished when they join.
  auto-vanish-on-join: false
  # Make a player visible on login, quit or world change if they have lost permission to vanish.
  check-permission-on-login: true
  check-permission-on-quit: false
  check-permission-on-world-change: false
  # Make every vanished player visible when they quit or change world.
  reappear-on-quit: false
  reappear-on-world-change: false

layers:
  # Use vanish.use.levelN and vanish.see.levelN: a viewer sees a vanished player whose use level
  # is at or below their see level.
  enabled: false
  # With layers off: whether vanish.see lets staff see vanished players at all.
  see-permission-enabled: true
  max-level: 100
  # /vanish setlevel <N> also needs vanish.command.setlevel.N.
  strict-setlevel-permissions: false
  # Commands, suggestions and /vanish list leave out vanished players the sender cannot see.
  hide-invisible-in-commands: false

invisibility:
  # Put vanished players in a no-push team. Turn off if it clashes with another scoreboard plugin.
  disable-push: true
  set-sleeping-ignored: true
  hide-advancements: true
  disable-damage: true
  # After reappearing, ignore environmental damage for this many seconds. 0 turns it off.
  post-reappear-damage-grace-seconds: 0
  disable-hunger: true
  disable-mob-target: true
  # Let other players place blocks where a vanished player stands.
  allow-placing-on-vanished: true
  disable-pressure-plates: true
  prevent-sculk-activation: true
  # Whether a player with no saved setting picks up items while vanished.
  default-item-pickups: false
  open-chests-silently: true
  night-vision: true
  # Double-tap sneak to switch between spectator and your previous game mode.
  switch-gamemode: true
  # Staff who can see a vanished player see them as a spectator in the tab list.
  mark-as-spectators: false
  # off, deny, or a suffix such as "/" that a vanished player must end chat messages with.
  require-chat-suffix: "off"
  # Run as console, or as the player with a [P] prefix. <player> is the player's name.
  vanish-commands: []
  reappear-commands: []
  # A command template and the reply sent when its target is a vanished player the sender cannot
  # see, for example:  "/msg <vanished>": "<red>No player called <vanished> is online."
  custom-command-messages: {}

gameplay:
  fly:
    # Allow flight on vanish, for players with vanish.fly.
    enable: true
    # Take flight away on reappear, unless the player has vanish.keepfly.
    disable-on-reappear: true
  gamemode:
    # Game mode changes below apply only to players with vanish.gamemode.
    require-permission: false
    reapply-on-join: false
    reapply-on-world-change: false
    always-apply-on-join-vanished: false
    # KEEP, SURVIVAL, CREATIVE, ADVENTURE or SPECTATOR, with optional per-world overrides.
    on-vanish: { default: KEEP, worlds: {} }
    on-reappear: { default: KEEP, worlds: {} }

messages:
  display-action-bar: true
  remind-vanished-on-join: true
  hide-real-join-quit: true
  announce-real-join-quit-to-staff: true
  reappear-on-quit-hide-message: false
  broadcast:
    fake-quit-on-vanish: true
    fake-join-on-reappear: true
    # everyone, players-only or staff-only
    audience: everyone
    staff-separate-message: false

restrictions:
  prevent-hitting-entities: false
  prevent-dropping-items: false
  prevent-block-breaking: false
  prevent-block-placing: false
  prevent-interact: false
  prevent-own-inventory: false
  prevent-other-inventory: false
  prevent-creative-grab: false
  prevent-spectator-teleport: false
  commands:
    # Command names blocked while vanished, or the only ones allowed with use-as-whitelist.
    list: []
    use-as-whitelist: false

server-list:
  adjust-online-count: true
  adjust-player-sample: true

compatibility:
  # Regexes for typed commands whose suggestions are never filtered.
  tab-complete-whitelist: []

debug: false
```

- [ ] Implement the records. Every component has an explicit kebab-case `@Setting`; every reference-typed component is `@Required`; primitives take their default and clamp in the compact constructor.

`BroadcastAudience.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import java.util.Locale;
import org.jetbrains.annotations.NotNull;

/** Who receives vanish and reappear broadcasts. */
public enum BroadcastAudience {
    EVERYONE,
    PLAYERS_ONLY,
    STAFF_ONLY;

    public static @NotNull BroadcastAudience fromSetting(@NotNull String setting) {
        return switch (setting.strip().toLowerCase(Locale.ROOT)) {
            case "everyone" -> EVERYONE;
            case "players-only" -> PLAYERS_ONLY;
            case "staff-only" -> STAFF_ONLY;
            default -> throw new IllegalArgumentException(
                    "Unknown broadcast audience '" + setting + "': use everyone, players-only or staff-only");
        };
    }
}
```

`StateSettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record StateSettings(
        @Setting("auto-vanish-on-join") boolean autoVanishOnJoin,
        @Setting("check-permission-on-login") boolean checkPermissionOnLogin,
        @Setting("check-permission-on-quit") boolean checkPermissionOnQuit,
        @Setting("check-permission-on-world-change") boolean checkPermissionOnWorldChange,
        @Setting("reappear-on-quit") boolean reappearOnQuit,
        @Setting("reappear-on-world-change") boolean reappearOnWorldChange
) {
}
```

`LayerSettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record LayerSettings(
        @Setting("enabled") boolean enabled,
        @Setting("see-permission-enabled") boolean seePermissionEnabled,
        @Setting("max-level") int maxLevel,
        @Setting("strict-setlevel-permissions") boolean strictSetlevelPermissions,
        @Setting("hide-invisible-in-commands") boolean hideInvisibleInCommands
) {
    private static final int DEFAULT_MAX_LEVEL = 100;

    public LayerSettings {
        // An absent primitive key deserialises to 0, so 0 or less means "use the default".
        if (maxLevel <= 0) {
            maxLevel = DEFAULT_MAX_LEVEL;
        }
    }
}
```

`InvisibilitySettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import com.minecraftcitiesnetwork.vanish.core.chat.ChatSuffixRule;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record InvisibilitySettings(
        @Setting("disable-push") boolean disablePush,
        @Setting("set-sleeping-ignored") boolean setSleepingIgnored,
        @Setting("hide-advancements") boolean hideAdvancements,
        @Setting("disable-damage") boolean disableDamage,
        @Setting("post-reappear-damage-grace-seconds") long postReappearDamageGraceSeconds,
        @Setting("disable-hunger") boolean disableHunger,
        @Setting("disable-mob-target") boolean disableMobTarget,
        @Setting("allow-placing-on-vanished") boolean allowPlacingOnVanished,
        @Setting("disable-pressure-plates") boolean disablePressurePlates,
        @Setting("prevent-sculk-activation") boolean preventSculkActivation,
        @Setting("default-item-pickups") boolean defaultItemPickups,
        @Setting("open-chests-silently") boolean openChestsSilently,
        @Setting("night-vision") boolean nightVision,
        @Setting("switch-gamemode") boolean switchGamemode,
        @Setting("mark-as-spectators") boolean markAsSpectators,
        @Setting("require-chat-suffix") @Required @NotNull String requireChatSuffix,
        @Setting("vanish-commands") @Required @NotNull List<String> vanishCommands,
        @Setting("reappear-commands") @Required @NotNull List<String> reappearCommands,
        @Setting("custom-command-messages") @Required @NotNull Map<String, String> customCommandMessages
) {
    public InvisibilitySettings {
        postReappearDamageGraceSeconds = Math.max(0, postReappearDamageGraceSeconds);
        vanishCommands = List.copyOf(vanishCommands);
        reappearCommands = List.copyOf(reappearCommands);
        customCommandMessages = Map.copyOf(customCommandMessages);
    }

    public @NotNull ChatSuffixRule chatSuffixRule() {
        return ChatSuffixRule.fromSetting(this.requireChatSuffix);
    }
}
```

`GameModeRule.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/** A game mode to switch to, or KEEP, with per-world overrides. */
@ConfigSerializable
public record GameModeRule(
        @Setting("default") @Required @NotNull String defaultMode,
        @Setting("worlds") @Required @NotNull Map<String, String> worlds
) {
    public static final String KEEP = "KEEP";

    private static final Set<String> VALID = Set.of(KEEP, "SURVIVAL", "CREATIVE", "ADVENTURE", "SPECTATOR");

    public GameModeRule {
        defaultMode = normalise(defaultMode);
        Map<String, String> normalised = new HashMap<>();
        worlds.forEach((world, mode) -> normalised.put(world, normalise(mode)));
        worlds = Map.copyOf(normalised);
    }

    /** The mode for a world in upper case: a {@code GameMode} name, or {@link #KEEP}. */
    public @NotNull String forWorld(@NotNull String world) {
        return this.worlds.getOrDefault(world, this.defaultMode);
    }

    private static @NotNull String normalise(@NotNull String mode) {
        String upper = mode.strip().toUpperCase(Locale.ROOT);
        if (!VALID.contains(upper)) {
            throw new IllegalArgumentException(
                    "Unknown game mode '" + mode + "': use KEEP, SURVIVAL, CREATIVE, ADVENTURE or SPECTATOR");
        }
        return upper;
    }
}
```

`FlySettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record FlySettings(
        @Setting("enable") boolean enable,
        @Setting("disable-on-reappear") boolean disableOnReappear
) {
}
```

`GameModeSettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record GameModeSettings(
        @Setting("require-permission") boolean requirePermission,
        @Setting("reapply-on-join") boolean reapplyOnJoin,
        @Setting("reapply-on-world-change") boolean reapplyOnWorldChange,
        @Setting("always-apply-on-join-vanished") boolean alwaysApplyOnJoinVanished,
        @Setting("on-vanish") @Required @NotNull GameModeRule onVanish,
        @Setting("on-reappear") @Required @NotNull GameModeRule onReappear
) {
}
```

`GameplaySettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record GameplaySettings(
        @Setting("fly") @Required @NotNull FlySettings fly,
        @Setting("gamemode") @Required @NotNull GameModeSettings gamemode
) {
}
```

`BroadcastSettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record BroadcastSettings(
        @Setting("fake-quit-on-vanish") boolean fakeQuitOnVanish,
        @Setting("fake-join-on-reappear") boolean fakeJoinOnReappear,
        @Setting("audience") @Required @NotNull String audience,
        @Setting("staff-separate-message") boolean staffSeparateMessage
) {
    public BroadcastSettings {
        // Parsed here so a typo fails the load instead of the first broadcast.
        BroadcastAudience.fromSetting(audience);
    }

    public @NotNull BroadcastAudience audienceType() {
        return BroadcastAudience.fromSetting(this.audience);
    }
}
```

`MessageSettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record MessageSettings(
        @Setting("display-action-bar") boolean displayActionBar,
        @Setting("remind-vanished-on-join") boolean remindVanishedOnJoin,
        @Setting("hide-real-join-quit") boolean hideRealJoinQuit,
        @Setting("announce-real-join-quit-to-staff") boolean announceRealJoinQuitToStaff,
        @Setting("reappear-on-quit-hide-message") boolean reappearOnQuitHideMessage,
        @Setting("broadcast") @Required @NotNull BroadcastSettings broadcast
) {
}
```

`CommandRestrictionSettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record CommandRestrictionSettings(
        @Setting("list") @Required @NotNull List<String> list,
        @Setting("use-as-whitelist") boolean useAsWhitelist
) {
    public CommandRestrictionSettings {
        list = List.copyOf(list);
    }
}
```

`RestrictionSettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record RestrictionSettings(
        @Setting("prevent-hitting-entities") boolean preventHittingEntities,
        @Setting("prevent-dropping-items") boolean preventDroppingItems,
        @Setting("prevent-block-breaking") boolean preventBlockBreaking,
        @Setting("prevent-block-placing") boolean preventBlockPlacing,
        @Setting("prevent-interact") boolean preventInteract,
        @Setting("prevent-own-inventory") boolean preventOwnInventory,
        @Setting("prevent-other-inventory") boolean preventOtherInventory,
        @Setting("prevent-creative-grab") boolean preventCreativeGrab,
        @Setting("prevent-spectator-teleport") boolean preventSpectatorTeleport,
        @Setting("commands") @Required @NotNull CommandRestrictionSettings commands
) {
}
```

`ServerListSettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record ServerListSettings(
        @Setting("adjust-online-count") boolean adjustOnlineCount,
        @Setting("adjust-player-sample") boolean adjustPlayerSample
) {
}
```

`CompatibilitySettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

@ConfigSerializable
public record CompatibilitySettings(
        @Setting("tab-complete-whitelist") @Required @NotNull List<String> tabCompleteWhitelist
) {
    public CompatibilitySettings {
        tabCompleteWhitelist = List.copyOf(tabCompleteWhitelist);
    }
}
```

`VanishSettings.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/** Everything in settings.yml. Consumers read it through an {@code AtomicReference} at use time. */
@ConfigSerializable
public record VanishSettings(
        @Setting("state") @Required @NotNull StateSettings state,
        @Setting("layers") @Required @NotNull LayerSettings layers,
        @Setting("invisibility") @Required @NotNull InvisibilitySettings invisibility,
        @Setting("gameplay") @Required @NotNull GameplaySettings gameplay,
        @Setting("messages") @Required @NotNull MessageSettings messages,
        @Setting("restrictions") @Required @NotNull RestrictionSettings restrictions,
        @Setting("server-list") @Required @NotNull ServerListSettings serverList,
        @Setting("compatibility") @Required @NotNull CompatibilitySettings compatibility,
        @Setting("debug") boolean debug
) {
}
```

`SettingsLoader.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.settings;

import com.minecraftcitiesnetwork.vanish.paper.config.ConfigFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;

/** Loads settings.yml. Blocking file IO: call it off the main thread except during onEnable. */
public final class SettingsLoader {

    public static final String FILE_NAME = "settings.yml";

    private SettingsLoader() {
    }

    public static @NotNull VanishSettings load(@NotNull Path dataFolder, @NotNull Logger logger) throws IOException {
        ConfigFiles.LoadedFile file = ConfigFiles.load(dataFolder, FILE_NAME, logger);
        VanishSettings settings;
        try {
            settings = file.operator().get(VanishSettings.class);
        } catch (RuntimeException ex) {
            // A record's compact constructor rejects a bad value with IllegalArgumentException. Wrap it
            // so callers handle one exception type for every kind of broken file.
            throw new IOException(FILE_NAME + " has an invalid value: " + ex.getMessage(), ex);
        }
        if (settings == null) {
            throw new IOException(FILE_NAME + " is empty");
        }
        return settings;
    }
}
```

- [ ] Run the same command and expect PASS, 7 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add settings records, bundled settings.yml and loader`

---

## Task 9: Messages

**Files:**
- Create: `platform/paper-plugin/src/main/resources/messages.yml`
- Create: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/message/MessageKeys.java`
- Create: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/message/MessagesLoader.java`
- Test: `platform/paper-plugin/src/test/java/com/minecraftcitiesnetwork/vanish/paper/message/TestMessages.java`
- Test: `platform/paper-plugin/src/test/java/com/minecraftcitiesnetwork/vanish/paper/message/MessageKeysTest.java`
- Test: `platform/paper-plugin/src/test/java/com/minecraftcitiesnetwork/vanish/paper/message/MessagesLoaderTest.java`

**Interfaces:**
- `MessageKeys`: one `public static final String` per key
- `static void MessagesLoader.load(Path dataFolder, Logger logger, MessageContainer messages) throws IOException`

- [ ] Write the failing tests.

`TestMessages.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.message;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.paper.config.ConfigFiles;
import com.minecraftcitiesnetwork.vanish.paper.config.MissingKeys;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

/** The shipped messages.yml, loaded from the classpath. */
final class TestMessages {

    private TestMessages() {
    }

    static @NotNull ConfigurationNode shippedNode() throws IOException {
        String text = ConfigFiles.bundledText(MessagesLoader.FILE_NAME);
        return YamlConfigurationLoader.builder()
                .source(() -> new BufferedReader(new StringReader(text)))
                .build()
                .load();
    }

    static @NotNull MessageContainer shipped() throws IOException {
        MessageContainer messages = new MessageContainer();
        messages.load(shippedNode());
        return messages;
    }

    /** Every leaf key as a dotted path, without {@code prefix}. */
    static @NotNull List<String> shippedKeys() throws IOException {
        List<String> keys = new ArrayList<>();
        collect(shippedNode(), keys);
        keys.remove("prefix");
        return keys;
    }

    private static void collect(@NotNull ConfigurationNode node, @NotNull List<String> keys) {
        if (node.isMap()) {
            for (ConfigurationNode child : node.childrenMap().values()) {
                collect(child, keys);
            }
            return;
        }
        keys.add(MissingKeys.dottedPath(node));
    }
}
```

`MessageKeysTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.message;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class MessageKeysTest {

    private static final int FEWEST_EXPECTED_KEYS = 80;

    @Test
    void everyDeclaredKeyIsPresentInTheShippedFile() throws IOException, IllegalAccessException {
        MessageContainer messages = TestMessages.shipped();
        for (String key : declaredKeys()) {
            Assertions.assertNotEquals(key, messages.miniMessageFormattedFor(key),
                    "MessageKeys declares '" + key + "' but messages.yml has no such key");
        }
    }

    @Test
    void everyShippedKeyHasADeclaredConstant() throws IOException, IllegalAccessException {
        Set<String> declared = new HashSet<>(declaredKeys());
        for (String key : TestMessages.shippedKeys()) {
            Assertions.assertTrue(declared.contains(key),
                    "messages.yml defines '" + key + "' but MessageKeys has no constant for it");
        }
    }

    private static List<String> declaredKeys() throws IllegalAccessException {
        List<String> keys = new ArrayList<>();
        for (Field field : MessageKeys.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == String.class) {
                keys.add((String) field.get(null));
            }
        }
        Assertions.assertTrue(keys.size() >= FEWEST_EXPECTED_KEYS,
                "reflection found " + keys.size() + " keys; the walk is broken");
        return keys;
    }
}
```

`MessagesLoaderTest.java`. This is the merge-direction test the `localisation` skill requires:

```java
package com.minecraftcitiesnetwork.vanish.paper.message;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MessagesLoaderTest {

    private static final Logger LOGGER = Logger.getLogger(MessagesLoaderTest.class.getName());

    @Test
    void theOperatorsWordingWinsAndMissingKeysComeFromTheShippedFile(@TempDir Path dataFolder) throws IOException {
        Files.writeString(dataFolder.resolve(MessagesLoader.FILE_NAME),
                "common:\n  no-permission: '<red>Nope.'\n", StandardCharsets.UTF_8);
        MessageContainer messages = new MessageContainer();

        MessagesLoader.load(dataFolder, LOGGER, messages);

        Assertions.assertEquals("<red>Nope.", messages.miniMessageFormattedFor(MessageKeys.COMMON_NO_PERMISSION));
        Assertions.assertEquals(TestMessages.shipped().miniMessageFormattedFor(MessageKeys.COMMON_PLAYERS_ONLY),
                messages.miniMessageFormattedFor(MessageKeys.COMMON_PLAYERS_ONLY));
    }

    @Test
    void theOperatorsFileIsNotRewrittenByTheMerge(@TempDir Path dataFolder) throws IOException {
        String theirs = "common:\n  no-permission: '<red>Nope.'\n";
        Files.writeString(dataFolder.resolve(MessagesLoader.FILE_NAME), theirs, StandardCharsets.UTF_8);

        MessagesLoader.load(dataFolder, LOGGER, new MessageContainer());

        Assertions.assertEquals(theirs, Files.readString(dataFolder.resolve(MessagesLoader.FILE_NAME), StandardCharsets.UTF_8));
    }
}
```

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*.message.*"`. Expect FAIL: `MessageKeys` and `MessagesLoader` do not exist.
- [ ] Write `platform/paper-plugin/src/main/resources/messages.yml`:

```yaml
# <green> happened  <red> did not  <yellow> a state  <gold> the subject
# <white> a live value or a command  <gray> a hint  <dark_gray> structure only
# Broadcasts imitate vanilla join and leave lines, so they use vanilla's <yellow>.
# <prefix> is on lines that stand alone, not on rows inside a listing or on the action bar.
prefix: '<dark_gray>[<gradient:#9B5DE5:#00BBF9>Vanish</gradient><dark_gray>]<reset>'

common:
  invalid-usage: '<prefix> <red>That command was not understood. <gray>Try <white>/vanish help</white>.'
  no-permission: '<prefix> <red>You do not have permission to do that.'
  players-only: '<prefix> <red>Only players can use this command.'
  # <player>
  player-not-found: '<prefix> <red>No player called <gold><player></gold> was found.'
  storage-error: '<prefix> <red>Vanish could not read or save its data. <gray>Tell an administrator.'
  # <time> in milliseconds
  reload-success: '<prefix> <green>Reloaded in <white><time></white> ms.'
  reload-failed: '<prefix> <red>The reload failed, so the previous settings are still in use. <gray>See the server log.'

vanish:
  on: '<prefix> <green>You are now vanished.'
  # <actor> the player who vanished you
  on-by-other: '<prefix> <gold><actor></gold> <green>vanished you.'
  off: '<prefix> <green>You are visible again.'
  # <actor>
  off-by-other: '<prefix> <gold><actor></gold> <green>made you visible.'
  # <player>
  other-on: '<prefix> <gold><player></gold> <green>is now vanished.'
  # <player>
  other-off: '<prefix> <gold><player></gold> <green>is visible again.'
  already-vanished: '<prefix> <red>You are already vanished.'
  not-vanished: '<prefix> <red>You are not vanished.'
  # <player>
  already-invisible: '<prefix> <gold><player></gold> <red>is already vanished.'
  # <player>
  already-visible: '<prefix> <gold><player></gold> <red>is not vanished.'
  # <player>
  cannot-toggle: '<prefix> <red>You cannot change whether <gold><player></gold> is vanished.'
  applied-silent: '<prefix> <gray>Silent: nobody else was told.'
  reminder: '<prefix> <yellow>You are still vanished.'
  action-bar: '<yellow>You are vanished'
  # <mode>
  switched-gamemode: '<prefix> <gray>Switched to <white><mode></white>. Double-tap sneak to switch back.'

broadcast:
  # <player>
  vanish: '<yellow><player> left the game'
  # <player>
  reappear: '<yellow><player> joined the game'
  # <player>
  vanish-staff: '<gray><gold><player></gold> vanished.'
  # <player>
  reappear-staff: '<gray><gold><player></gold> reappeared.'
  # <player>
  silent-join-staff: '<gray><gold><player></gold> joined vanished.'
  # <player>
  silent-quit-staff: '<gray><gold><player></gold> left while vanished.'

level:
  layers-disabled: '<prefix> <red>Vanish levels are turned off on this server.'
  # <max>
  invalid: '<prefix> <red>Choose a level from <white>1</white> to <white><max></white>.'
  # <level>
  denied: '<prefix> <red>You cannot use vanish level <white><level></white>.'
  # <level>
  changed: '<prefix> <green>Your vanish level is now <white><level></white>.'

pickups:
  on: '<prefix> <green>You now pick up items while vanished.'
  off: '<prefix> <yellow>You no longer pick up items while vanished.'

restriction:
  entity-hit-denied: '<prefix> <red>You cannot hit entities while vanished.'
  block-break-denied: '<prefix> <red>You cannot break blocks while vanished.'
  block-place-denied: '<prefix> <red>You cannot place blocks while vanished.'
  block-interact-denied: '<prefix> <red>You cannot use blocks while vanished.'
  inventory-modify-denied: '<prefix> <red>You cannot change inventories while vanished.'
  creative-item-denied: '<prefix> <red>You cannot take creative items while vanished.'
  spectator-teleport-denied: '<prefix> <red>You cannot teleport through the spectator menu while vanished.'
  command-access-denied: '<prefix> <red>You cannot use that command while vanished.'
  chat-denied: '<prefix> <red>You cannot chat while vanished.'
  # <suffix>
  chat-suffix-warning: '<prefix> <yellow>You are vanished, so your message was not sent. <gray>End it with <white><suffix></white> to send it.'
  chat-suffix-resend: '<gray>[Click to send it anyway]'

list:
  # <count>
  header: '<prefix> <yellow>Vanished players (<white><count></white>):'
  empty: '<prefix> <gray>Nobody is vanished.'
  # <player>
  row-online: '<dark_gray>- <white><player>'
  # <player>
  row-offline: '<dark_gray>- <gray><player>'
  # <player>
  row-plain: '- <player>'
  # <player>
  row-plain-offline: '- <player> [offline]'
  hover-online-here: '<green>Online on this server'
  hover-online-elsewhere: '<gray>Not online on this server'
  # <time>
  hover-last-played: '<gray>Last played <white><time></white> ago'
  hover-click: '<gray>Click to make them visible'

help:
  header: '<prefix> <yellow>Vanish commands:'
  # <version>
  version: '<gray>Version <white><version>'
  # <usage> <description>
  row: '<white><usage></white> <dark_gray>- <gray><description>'
  # <description> <permission> <console>
  hover: '<gray><description><newline><dark_gray>Permission: <white><permission><newline><dark_gray>Console: <white><console>'
  console-yes: 'yes'
  console-no: 'no'
  permissions-header: '<yellow>Permissions:'
  # <permission> <description>
  permission-row: '<dark_gray>- <white><permission></white> <gray><description>'
  command:
    toggle:
      short: 'Vanish or reappear'
      long: 'Toggles your own vanish. Add on or off to choose, and --silent to tell nobody.'
    toggle-others:
      short: 'Vanish or reveal another player'
      long: 'Changes another player''s vanish state. Works for offline players too.'
    list:
      short: 'List vanished players'
      long: 'Lists every vanished player, online or offline. Click a name to make them visible.'
    help:
      short: 'Show this help'
      long: 'Shows the commands and permissions you can use.'
    reload:
      short: 'Reload settings and messages'
      long: 'Reloads settings.yml and messages.yml. A broken file leaves the old one in use.'
    pickups:
      short: 'Toggle item pickups'
      long: 'Chooses whether you pick up items while vanished.'
    setlevel:
      short: 'Change your vanish level'
      long: 'Sets your vanish level until you rejoin. Only staff with a see level this high or higher can see you.'

integration:
  # <player>
  discord-fake-quit: '<player> left the server'
  # <player>
  discord-fake-join: '<player> joined the server'
  disguise-denied-vanished: '<prefix> <red>Reappear before disguising.'
  vanish-denied-disguised: '<prefix> <red>Undisguise before vanishing.'
  placeholder-yes: 'Yes'
  placeholder-no: 'No'
  placeholder-prefix: '<gray>[V] '
  placeholder-suffix: ''
```

- [ ] Implement `MessageKeys.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.message;

/** One constant per key in messages.yml. {@code MessageKeysTest} checks both directions. */
public final class MessageKeys {

    public static final String COMMON_INVALID_USAGE = "common.invalid-usage";
    public static final String COMMON_NO_PERMISSION = "common.no-permission";
    public static final String COMMON_PLAYERS_ONLY = "common.players-only";
    public static final String COMMON_PLAYER_NOT_FOUND = "common.player-not-found";
    public static final String COMMON_STORAGE_ERROR = "common.storage-error";
    public static final String COMMON_RELOAD_SUCCESS = "common.reload-success";
    public static final String COMMON_RELOAD_FAILED = "common.reload-failed";

    public static final String VANISH_ON = "vanish.on";
    public static final String VANISH_ON_BY_OTHER = "vanish.on-by-other";
    public static final String VANISH_OFF = "vanish.off";
    public static final String VANISH_OFF_BY_OTHER = "vanish.off-by-other";
    public static final String VANISH_OTHER_ON = "vanish.other-on";
    public static final String VANISH_OTHER_OFF = "vanish.other-off";
    public static final String VANISH_ALREADY_VANISHED = "vanish.already-vanished";
    public static final String VANISH_NOT_VANISHED = "vanish.not-vanished";
    public static final String VANISH_ALREADY_INVISIBLE = "vanish.already-invisible";
    public static final String VANISH_ALREADY_VISIBLE = "vanish.already-visible";
    public static final String VANISH_CANNOT_TOGGLE = "vanish.cannot-toggle";
    public static final String VANISH_APPLIED_SILENT = "vanish.applied-silent";
    public static final String VANISH_REMINDER = "vanish.reminder";
    public static final String VANISH_ACTION_BAR = "vanish.action-bar";
    public static final String VANISH_SWITCHED_GAMEMODE = "vanish.switched-gamemode";

    public static final String BROADCAST_VANISH = "broadcast.vanish";
    public static final String BROADCAST_REAPPEAR = "broadcast.reappear";
    public static final String BROADCAST_VANISH_STAFF = "broadcast.vanish-staff";
    public static final String BROADCAST_REAPPEAR_STAFF = "broadcast.reappear-staff";
    public static final String BROADCAST_SILENT_JOIN_STAFF = "broadcast.silent-join-staff";
    public static final String BROADCAST_SILENT_QUIT_STAFF = "broadcast.silent-quit-staff";

    public static final String LEVEL_LAYERS_DISABLED = "level.layers-disabled";
    public static final String LEVEL_INVALID = "level.invalid";
    public static final String LEVEL_DENIED = "level.denied";
    public static final String LEVEL_CHANGED = "level.changed";

    public static final String PICKUPS_ON = "pickups.on";
    public static final String PICKUPS_OFF = "pickups.off";

    public static final String RESTRICTION_ENTITY_HIT_DENIED = "restriction.entity-hit-denied";
    public static final String RESTRICTION_BLOCK_BREAK_DENIED = "restriction.block-break-denied";
    public static final String RESTRICTION_BLOCK_PLACE_DENIED = "restriction.block-place-denied";
    public static final String RESTRICTION_BLOCK_INTERACT_DENIED = "restriction.block-interact-denied";
    public static final String RESTRICTION_INVENTORY_MODIFY_DENIED = "restriction.inventory-modify-denied";
    public static final String RESTRICTION_CREATIVE_ITEM_DENIED = "restriction.creative-item-denied";
    public static final String RESTRICTION_SPECTATOR_TELEPORT_DENIED = "restriction.spectator-teleport-denied";
    public static final String RESTRICTION_COMMAND_ACCESS_DENIED = "restriction.command-access-denied";
    public static final String RESTRICTION_CHAT_DENIED = "restriction.chat-denied";
    public static final String RESTRICTION_CHAT_SUFFIX_WARNING = "restriction.chat-suffix-warning";
    public static final String RESTRICTION_CHAT_SUFFIX_RESEND = "restriction.chat-suffix-resend";

    public static final String LIST_HEADER = "list.header";
    public static final String LIST_EMPTY = "list.empty";
    public static final String LIST_ROW_ONLINE = "list.row-online";
    public static final String LIST_ROW_OFFLINE = "list.row-offline";
    public static final String LIST_ROW_PLAIN = "list.row-plain";
    public static final String LIST_ROW_PLAIN_OFFLINE = "list.row-plain-offline";
    public static final String LIST_HOVER_ONLINE_HERE = "list.hover-online-here";
    public static final String LIST_HOVER_ONLINE_ELSEWHERE = "list.hover-online-elsewhere";
    public static final String LIST_HOVER_LAST_PLAYED = "list.hover-last-played";
    public static final String LIST_HOVER_CLICK = "list.hover-click";

    public static final String HELP_HEADER = "help.header";
    public static final String HELP_VERSION = "help.version";
    public static final String HELP_ROW = "help.row";
    public static final String HELP_HOVER = "help.hover";
    public static final String HELP_CONSOLE_YES = "help.console-yes";
    public static final String HELP_CONSOLE_NO = "help.console-no";
    public static final String HELP_PERMISSIONS_HEADER = "help.permissions-header";
    public static final String HELP_PERMISSION_ROW = "help.permission-row";
    public static final String HELP_TOGGLE_SHORT = "help.command.toggle.short";
    public static final String HELP_TOGGLE_LONG = "help.command.toggle.long";
    public static final String HELP_TOGGLE_OTHERS_SHORT = "help.command.toggle-others.short";
    public static final String HELP_TOGGLE_OTHERS_LONG = "help.command.toggle-others.long";
    public static final String HELP_LIST_SHORT = "help.command.list.short";
    public static final String HELP_LIST_LONG = "help.command.list.long";
    public static final String HELP_HELP_SHORT = "help.command.help.short";
    public static final String HELP_HELP_LONG = "help.command.help.long";
    public static final String HELP_RELOAD_SHORT = "help.command.reload.short";
    public static final String HELP_RELOAD_LONG = "help.command.reload.long";
    public static final String HELP_PICKUPS_SHORT = "help.command.pickups.short";
    public static final String HELP_PICKUPS_LONG = "help.command.pickups.long";
    public static final String HELP_SETLEVEL_SHORT = "help.command.setlevel.short";
    public static final String HELP_SETLEVEL_LONG = "help.command.setlevel.long";

    public static final String INTEGRATION_DISCORD_FAKE_QUIT = "integration.discord-fake-quit";
    public static final String INTEGRATION_DISCORD_FAKE_JOIN = "integration.discord-fake-join";
    public static final String INTEGRATION_DISGUISE_DENIED_VANISHED = "integration.disguise-denied-vanished";
    public static final String INTEGRATION_VANISH_DENIED_DISGUISED = "integration.vanish-denied-disguised";
    public static final String INTEGRATION_PLACEHOLDER_YES = "integration.placeholder-yes";
    public static final String INTEGRATION_PLACEHOLDER_NO = "integration.placeholder-no";
    public static final String INTEGRATION_PLACEHOLDER_PREFIX = "integration.placeholder-prefix";
    public static final String INTEGRATION_PLACEHOLDER_SUFFIX = "integration.placeholder-suffix";

    private MessageKeys() {
    }
}
```

That is 84 keys, above the test's floor of 80.

- [ ] Implement `MessagesLoader.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.message;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.paper.config.ConfigFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;

/** Loads messages.yml into the plugin's one {@link MessageContainer}. Blocking file IO. */
public final class MessagesLoader {

    public static final String FILE_NAME = "messages.yml";

    private MessagesLoader() {
    }

    public static void load(@NotNull Path dataFolder, @NotNull Logger logger, @NotNull MessageContainer messages)
            throws IOException {
        ConfigFiles.LoadedFile file = ConfigFiles.load(dataFolder, FILE_NAME, logger);
        // The operator's node receives the merge, so their wording wins and the bundled file only
        // fills keys they lack. The merged node is never saved back to their file.
        file.operator().mergeFrom(file.bundled());
        messages.load(file.operator());
    }
}
```

- [ ] Run the same command and expect PASS, 4 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add messages.yml, MessageKeys and the merge loader`

---

## Task 10: SQLite storage

**Files:**
- Create: `platform/paper-plugin/src/main/resources/sql/migrations/V1__vanish_state.sql`
- Create in `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/storage/`: `UUIDAsBin16Handler.java`, `VanishStateEntity.java`, `VanishStateMapper.java`, `SqlSessionWrapper.java`, `VanishStateRepository.java`
- Create in `.../storage/sqlite/`: `SqliteVanishStateMapper.java`, `VanishSchemaMigrator.java`, `SqliteDatabase.java`
- Test: `platform/paper-plugin/src/test/java/com/minecraftcitiesnetwork/vanish/paper/storage/VanishStateRepositoryTest.java`

**Interfaces:**
- `record VanishStateEntity(UUID playerUuid, boolean vanished, boolean itemPickups)`
- `SqliteDatabase(Path file, Logger logger)`, `void migrate() throws SQLException`, `SqlSessionWrapper session(boolean autoCommit)`, `void close()`
- `VanishStateRepository(SqliteDatabase database, Executor databaseExecutor)`
- `CompletableFuture<Optional<VanishStateEntity>> find(UUID player)`
- `CompletableFuture<Set<UUID>> vanishedPlayers()`
- `CompletableFuture<Void> saveVanished(UUID player, boolean vanished, boolean defaultItemPickups)`
- `CompletableFuture<Void> saveItemPickups(UUID player, boolean itemPickups, boolean defaultVanished)`

**Why the repository takes defaults:** a row is created by whichever write comes first. Passing the other column's default keeps one statement per write, with no read before it.

- [ ] Write the failing test, `VanishStateRepositoryTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.storage;

import com.minecraftcitiesnetwork.vanish.paper.storage.sqlite.SqliteDatabase;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VanishStateRepositoryTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SAM = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @TempDir
    Path folder;

    private SqliteDatabase database;
    private VanishStateRepository repository;

    @BeforeEach
    void openDatabase() throws SQLException {
        this.database = new SqliteDatabase(this.folder.resolve("vanish.db"), Logger.getLogger("test"));
        this.database.migrate();
        // Runnable::run executes the "async" work inline, so every future is already complete.
        this.repository = new VanishStateRepository(this.database, Runnable::run);
    }

    @AfterEach
    void closeDatabase() {
        this.database.close();
    }

    @Test
    void anUnknownPlayerHasNoRow() {
        Assertions.assertEquals(Optional.empty(), this.repository.find(ALEX).join());
    }

    @Test
    void savingVanishCreatesARowWithTheDefaultPickupSetting() {
        this.repository.saveVanished(ALEX, true, false).join();
        Assertions.assertEquals(Optional.of(new VanishStateEntity(ALEX, true, false)), this.repository.find(ALEX).join());
    }

    @Test
    void savingVanishAgainKeepsThePickupSetting() {
        this.repository.saveItemPickups(ALEX, true, false).join();
        this.repository.saveVanished(ALEX, true, false).join();
        Assertions.assertEquals(Optional.of(new VanishStateEntity(ALEX, true, true)), this.repository.find(ALEX).join());
    }

    @Test
    void savingPickupsKeepsTheVanishState() {
        this.repository.saveVanished(ALEX, true, false).join();
        this.repository.saveItemPickups(ALEX, true, false).join();
        Assertions.assertEquals(Optional.of(new VanishStateEntity(ALEX, true, true)), this.repository.find(ALEX).join());
    }

    @Test
    void onlyVanishedPlayersAreListed() {
        this.repository.saveVanished(ALEX, true, false).join();
        this.repository.saveVanished(SAM, false, false).join();
        Assertions.assertEquals(Set.of(ALEX), this.repository.vanishedPlayers().join());
    }

    @Test
    void migratingTwiceIsHarmless() throws SQLException {
        this.repository.saveVanished(ALEX, true, false).join();
        this.database.migrate();
        Assertions.assertEquals(Set.of(ALEX), this.repository.vanishedPlayers().join());
    }
}
```

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*VanishStateRepositoryTest"`. Expect FAIL: the storage classes do not exist.
- [ ] Write `V1__vanish_state.sql`:

```sql
CREATE TABLE IF NOT EXISTS PlayerVanishState (
    playerUuid BLOB NOT NULL PRIMARY KEY,
    vanished INTEGER NOT NULL,
    itemPickups INTEGER NOT NULL
);
```

- [ ] Implement.

`UUIDAsBin16Handler.java`: copy from the playbook's `database/references/sqlite.md`, with the package `com.minecraftcitiesnetwork.vanish.paper.storage` and `@NotNull` or `@Nullable` added to every reference-typed parameter and return, as `code-style` requires.

`VanishStateEntity.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.storage;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** One row of PlayerVanishState. */
public record VanishStateEntity(@NotNull UUID playerUuid, boolean vanished, boolean itemPickups) {
}
```

`VanishStateMapper.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.storage;

import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Vendor-neutral contract. The SQL lives on the vendor sub-interface. */
public interface VanishStateMapper {

    /** @return the row, or null when the player has none */
    @Nullable VanishStateEntity selectByUuid(@NotNull UUID playerUuid);

    @NotNull List<UUID> selectVanished();

    /** Sets vanished, creating the row with {@code defaultItemPickups} if absent. */
    int upsertVanished(@NotNull UUID playerUuid, boolean vanished, boolean defaultItemPickups);

    /** Sets itemPickups, creating the row with {@code defaultVanished} if absent. */
    int upsertItemPickups(@NotNull UUID playerUuid, boolean itemPickups, boolean defaultVanished);
}
```

`sqlite/SqliteVanishStateMapper.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.storage.sqlite;

import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateEntity;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateMapper;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface SqliteVanishStateMapper extends VanishStateMapper {

    @Override
    @Select("""
            SELECT playerUuid, vanished, itemPickups
            FROM PlayerVanishState
            WHERE playerUuid = #{playerUuid}
            """)
    @ConstructorArgs({
            @Arg(column = "playerUuid", javaType = UUID.class),
            @Arg(column = "vanished", javaType = boolean.class),
            @Arg(column = "itemPickups", javaType = boolean.class)
    })
    @Nullable VanishStateEntity selectByUuid(@Param("playerUuid") @NotNull UUID playerUuid);

    @Override
    @Select("""
            SELECT playerUuid
            FROM PlayerVanishState
            WHERE vanished = 1
            """)
    @NotNull List<UUID> selectVanished();

    @Override
    @Insert("""
            INSERT INTO PlayerVanishState (playerUuid, vanished, itemPickups)
            VALUES (#{playerUuid}, #{vanished}, #{defaultItemPickups})
            ON CONFLICT (playerUuid) DO UPDATE
            SET vanished = excluded.vanished
            """)
    int upsertVanished(@Param("playerUuid") @NotNull UUID playerUuid,
                       @Param("vanished") boolean vanished,
                       @Param("defaultItemPickups") boolean defaultItemPickups);

    @Override
    @Insert("""
            INSERT INTO PlayerVanishState (playerUuid, vanished, itemPickups)
            VALUES (#{playerUuid}, #{defaultVanished}, #{itemPickups})
            ON CONFLICT (playerUuid) DO UPDATE
            SET itemPickups = excluded.itemPickups
            """)
    int upsertItemPickups(@Param("playerUuid") @NotNull UUID playerUuid,
                          @Param("itemPickups") boolean itemPickups,
                          @Param("defaultVanished") boolean defaultVanished);
}
```

`sqlite/VanishSchemaMigrator.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.storage.sqlite;

import com.minecraftcitiesnetwork.pluginInfrastructure.sql.MigrationStep;
import com.minecraftcitiesnetwork.pluginInfrastructure.sql.SchemaMigrator;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** The version table is namespaced so another plugin sharing the database cannot read it as its own. */
public final class VanishSchemaMigrator extends SchemaMigrator {

    /** Adding a migration means adding the V*.sql file and a step here. The list is not discovered. */
    public static final List<MigrationStep> MIGRATIONS = List.of(
            new MigrationStep(1, "vanish state", "V1__vanish_state.sql")
    );

    @Override
    protected @NotNull String bootstrapDdl() {
        return """
                CREATE TABLE IF NOT EXISTS vanish_schema_version (
                    version INTEGER PRIMARY KEY,
                    description TEXT NOT NULL,
                    applied_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """;
    }

    @Override
    protected @NotNull String selectVersion() {
        return "SELECT COALESCE(MAX(version), 0) FROM vanish_schema_version";
    }

    @Override
    protected @NotNull String insertVersion() {
        return "INSERT INTO vanish_schema_version (version, description) VALUES (?, ?)";
    }
}
```

`SqlSessionWrapper.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.storage;

import com.minecraftcitiesnetwork.vanish.paper.storage.sqlite.SqliteVanishStateMapper;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

/** Typed access to the mappers for one unit of work. Always used in try-with-resources. */
public final class SqlSessionWrapper implements AutoCloseable {

    private final SqlSession session;

    public SqlSessionWrapper(@NotNull SqlSession session) {
        this.session = session;
    }

    public @NotNull VanishStateMapper vanishStates() {
        return this.session.getMapper(SqliteVanishStateMapper.class);
    }

    public void commit() {
        this.session.commit();
    }

    @Override
    public void close() {
        this.session.close();
    }
}
```

`sqlite/SqliteDatabase.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.storage.sqlite;

import com.minecraftcitiesnetwork.vanish.paper.storage.SqlSessionWrapper;
import com.minecraftcitiesnetwork.vanish.paper.storage.UUIDAsBin16Handler;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.UUID;
import java.util.logging.Logger;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.apache.ibatis.type.JdbcType;
import org.jetbrains.annotations.NotNull;

/** The plugin's SQLite file. Every call blocks: use it from the database executor only. */
public final class SqliteDatabase implements AutoCloseable {

    private final PooledDataSource dataSource;
    private final SqlSessionFactory sessionFactory;
    private final Logger logger;

    public SqliteDatabase(@NotNull Path file, @NotNull Logger logger) {
        this.dataSource = new PooledDataSource("org.sqlite.JDBC", "jdbc:sqlite:" + file.toAbsolutePath(), null, null);
        // SQLite allows one writer at a time. One pooled connection queues writers in the pool
        // instead of failing them with SQLITE_BUSY.
        this.dataSource.setPoolMaximumActiveConnections(1);
        this.dataSource.setPoolMaximumIdleConnections(1);
        this.logger = logger;
        Environment environment = new Environment("production", new JdbcTransactionFactory(), this.dataSource);
        Configuration configuration = new Configuration(environment);
        configuration.getTypeHandlerRegistry().register(UUID.class, JdbcType.OTHER, UUIDAsBin16Handler.class);
        // Every mapper is registered here, by hand.
        configuration.addMapper(SqliteVanishStateMapper.class);
        this.sessionFactory = new SqlSessionFactoryBuilder().build(configuration);
    }

    public void migrate() throws SQLException {
        new VanishSchemaMigrator().migrate(this.dataSource, Path.of("sql/migrations"),
                VanishSchemaMigrator.MIGRATIONS, SqliteDatabase.class.getClassLoader(), this.logger);
    }

    /** With {@code autoCommit} false, the caller commits; closing without a commit discards the work. */
    public @NotNull SqlSessionWrapper session(boolean autoCommit) {
        return new SqlSessionWrapper(this.sessionFactory.openSession(autoCommit));
    }

    @Override
    public void close() {
        this.dataSource.forceCloseAll();
    }
}
```

`VanishStateRepository.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.storage;

import com.minecraftcitiesnetwork.vanish.paper.storage.sqlite.SqliteDatabase;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import org.jetbrains.annotations.NotNull;

/**
 * Async access to vanish state. Futures complete on the database executor; callers hop to the main
 * thread before touching Bukkit. A database failure completes the future exceptionally.
 */
public final class VanishStateRepository {

    private final SqliteDatabase database;
    private final Executor databaseExecutor;

    public VanishStateRepository(@NotNull SqliteDatabase database, @NotNull Executor databaseExecutor) {
        this.database = database;
        this.databaseExecutor = databaseExecutor;
    }

    public @NotNull CompletableFuture<Optional<VanishStateEntity>> find(@NotNull UUID player) {
        return CompletableFuture.supplyAsync(() -> {
            try (SqlSessionWrapper session = this.database.session(true)) {
                return Optional.ofNullable(session.vanishStates().selectByUuid(player));
            }
        }, this.databaseExecutor);
    }

    public @NotNull CompletableFuture<Set<UUID>> vanishedPlayers() {
        return CompletableFuture.supplyAsync(() -> {
            try (SqlSessionWrapper session = this.database.session(true)) {
                return Set.copyOf(session.vanishStates().selectVanished());
            }
        }, this.databaseExecutor);
    }

    public @NotNull CompletableFuture<Void> saveVanished(@NotNull UUID player, boolean vanished, boolean defaultItemPickups) {
        return CompletableFuture.runAsync(() -> {
            try (SqlSessionWrapper session = this.database.session(true)) {
                session.vanishStates().upsertVanished(player, vanished, defaultItemPickups);
            }
        }, this.databaseExecutor);
    }

    public @NotNull CompletableFuture<Void> saveItemPickups(@NotNull UUID player, boolean itemPickups, boolean defaultVanished) {
        return CompletableFuture.runAsync(() -> {
            try (SqlSessionWrapper session = this.database.session(true)) {
                session.vanishStates().upsertItemPickups(player, itemPickups, defaultVanished);
            }
        }, this.databaseExecutor);
    }
}
```

- [ ] Run the same command and expect PASS, 6 tests.
- [ ] Run `./gradlew build`.
- [ ] Check the shaded jar: `jar tf platform/paper-plugin/build/libs/vanish-paper-0.1.0-SNAPSHOT.jar | grep -E '^(org/sqlite|org/apache/ibatis|com/minecraftcitiesnetwork/pluginInfrastructure)/' | head`. Expect no output: everything lives under `com/minecraftcitiesnetwork/vanish/libraries/`.
- [ ] Commit: `Add SQLite vanish state storage`

---

## Task 11: Name lookups

**Files:**
- Create: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/names/PlayerNames.java`
- Create: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/names/ServerCachePlayerNames.java`
- Test: `platform/paper-plugin/src/test/java/com/minecraftcitiesnetwork/vanish/paper/names/ServerCachePlayerNamesTest.java`

**Interfaces:**
- `interface PlayerNames` with `nameOf(UUID)`, `uuidOf(String)`, `namesOf(Collection<UUID>)`, as in spec section 6
- `ServerCachePlayerNames(Function<String, Optional<UUID>> cachedUuidByName, Function<UUID, Optional<String>> nameByUuid)`
- `static ServerCachePlayerNames ServerCachePlayerNames.forServer(Server server)`

- [ ] Write the failing test:

```java
package com.minecraftcitiesnetwork.vanish.paper.names;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ServerCachePlayerNamesTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID UNKNOWN = UUID.fromString("00000000-0000-0000-0000-000000000009");

    private final PlayerNames names = new ServerCachePlayerNames(
            name -> name.equalsIgnoreCase("Alex") ? Optional.of(ALEX) : Optional.empty(),
            uuid -> uuid.equals(ALEX) ? Optional.of("Alex") : Optional.empty());

    @Test
    void aCachedNameResolvesToItsUuid() {
        Assertions.assertEquals(Optional.of(ALEX), this.names.uuidOf("alex").join());
    }

    @Test
    void anUncachedNameIsUnknown() {
        Assertions.assertEquals(Optional.empty(), this.names.uuidOf("Nobody").join());
    }

    @Test
    void aKnownUuidResolvesToItsName() {
        Assertions.assertEquals(Optional.of("Alex"), this.names.nameOf(ALEX).join());
    }

    @Test
    void aBulkLookupReturnsEveryRequestedUuidInOrder() {
        Map<UUID, Optional<String>> expected = new LinkedHashMap<>();
        expected.put(UNKNOWN, Optional.empty());
        expected.put(ALEX, Optional.of("Alex"));
        Map<UUID, Optional<String>> result = this.names.namesOf(List.of(UNKNOWN, ALEX)).join();
        Assertions.assertEquals(expected, result);
        Assertions.assertEquals(List.of(UNKNOWN, ALEX), List.copyOf(result.keySet()));
    }
}
```

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*ServerCachePlayerNamesTest"`. Expect FAIL: the types do not exist.
- [ ] Implement.

`PlayerNames.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.names;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/**
 * Name and UUID lookups. Futures never fail: an unknown player is an empty result. They may complete
 * on any thread, so callers hop to the main thread before touching Bukkit.
 */
public interface PlayerNames {

    @NotNull CompletableFuture<Optional<String>> nameOf(@NotNull UUID player);

    /** Case-insensitive. */
    @NotNull CompletableFuture<Optional<UUID>> uuidOf(@NotNull String name);

    /** Every requested UUID is a key, in request order. */
    @NotNull CompletableFuture<Map<UUID, Optional<String>>> namesOf(@NotNull Collection<UUID> players);
}
```

`ServerCachePlayerNames.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.names;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.jetbrains.annotations.NotNull;

/** The default lookups: the server's own player cache, never Mojang. Completes immediately. */
public final class ServerCachePlayerNames implements PlayerNames {

    private final Function<String, Optional<UUID>> cachedUuidByName;
    private final Function<UUID, Optional<String>> nameByUuid;

    public ServerCachePlayerNames(@NotNull Function<String, Optional<UUID>> cachedUuidByName,
                                  @NotNull Function<UUID, Optional<String>> nameByUuid) {
        this.cachedUuidByName = cachedUuidByName;
        this.nameByUuid = nameByUuid;
    }

    public static @NotNull ServerCachePlayerNames forServer(@NotNull Server server) {
        // getOfflinePlayerIfCached never contacts Mojang; getOfflinePlayer(UUID) never does either.
        return new ServerCachePlayerNames(
                name -> Optional.ofNullable(server.getOfflinePlayerIfCached(name)).map(OfflinePlayer::getUniqueId),
                uuid -> Optional.ofNullable(server.getOfflinePlayer(uuid).getName()));
    }

    @Override
    public @NotNull CompletableFuture<Optional<String>> nameOf(@NotNull UUID player) {
        return CompletableFuture.completedFuture(this.nameByUuid.apply(player));
    }

    @Override
    public @NotNull CompletableFuture<Optional<UUID>> uuidOf(@NotNull String name) {
        return CompletableFuture.completedFuture(this.cachedUuidByName.apply(name));
    }

    @Override
    public @NotNull CompletableFuture<Map<UUID, Optional<String>>> namesOf(@NotNull Collection<UUID> players) {
        Map<UUID, Optional<String>> names = new LinkedHashMap<>();
        for (UUID player : players) {
            names.put(player, this.nameByUuid.apply(player));
        }
        return CompletableFuture.completedFuture(names);
    }
}
```

- [ ] Run the same command and expect PASS, 4 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add player name lookups backed by the server cache`

---

## Task 12: Plugin start-up and shutdown

This task's code runs only inside a server, so it has no unit test: `VanishPlugin` is a `JavaPlugin`. Everything it calls is tested in Tasks 6 to 11. It is verified by hand on `runServer` and reported as manually verified.

**Files:**
- Modify: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/VanishPlugin.java`

**Interfaces:** for plan 2, `VanishPlugin` holds `AtomicReference<VanishSettings> settings`, `MessageContainer messages`, `VanishStateRepository states`, `AtomicReference<PlayerNames> playerNames` and `Executor mainThreadExecutor`.

- [ ] Implement:

```java
package com.minecraftcitiesnetwork.vanish.paper;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.compat.PacketEventsVersion;
import com.minecraftcitiesnetwork.vanish.paper.message.MessagesLoader;
import com.minecraftcitiesnetwork.vanish.paper.names.PlayerNames;
import com.minecraftcitiesnetwork.vanish.paper.names.ServerCachePlayerNames;
import com.minecraftcitiesnetwork.vanish.paper.settings.SettingsLoader;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateRepository;
import com.minecraftcitiesnetwork.vanish.paper.storage.sqlite.SqliteDatabase;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class VanishPlugin extends JavaPlugin {

    private static final String PACKET_EVENTS = "packetevents";
    private static final long DATABASE_SHUTDOWN_SECONDS = 10;

    private final AtomicReference<VanishSettings> settings = new AtomicReference<>();
    private final MessageContainer messages = new MessageContainer();
    private final AtomicReference<PlayerNames> playerNames = new AtomicReference<>();

    private @Nullable ExecutorService databaseExecutor;
    private @Nullable SqliteDatabase database;
    private @Nullable VanishStateRepository states;
    private @Nullable Executor mainThreadExecutor;

    @Override
    public void onEnable() {
        if (!packetEventsIsSupported()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Path dataFolder = getDataFolder().toPath();
        try {
            this.settings.set(SettingsLoader.load(dataFolder, getLogger()));
            MessagesLoader.load(dataFolder, getLogger(), this.messages);
        } catch (IOException ex) {
            getLogger().log(Level.SEVERE, "Could not load settings.yml or messages.yml; disabling.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        SqliteDatabase openedDatabase = new SqliteDatabase(dataFolder.resolve("vanish.db"), getLogger());
        this.database = openedDatabase;
        try {
            openedDatabase.migrate();
        } catch (SQLException ex) {
            getLogger().log(Level.SEVERE, "Could not migrate vanish.db; disabling.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.databaseExecutor = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("Vanish Database").factory());
        this.states = new VanishStateRepository(openedDatabase, this.databaseExecutor);
        this.mainThreadExecutor = getServer().getScheduler().getMainThreadExecutor(this);
        this.playerNames.set(ServerCachePlayerNames.forServer(getServer()));
    }

    @Override
    public void onDisable() {
        ExecutorService executor = this.databaseExecutor;
        if (executor != null) {
            // shutdown, not shutdownNow: queued writes hold vanish state, and dropping them would
            // reveal players on the next start.
            executor.shutdown();
            try {
                if (!executor.awaitTermination(DATABASE_SHUTDOWN_SECONDS, TimeUnit.SECONDS)) {
                    getLogger().severe("Vanish's database writes did not finish within "
                            + DATABASE_SHUTDOWN_SECONDS + " seconds; some vanish states may be lost.");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                getLogger().log(Level.SEVERE, "Interrupted while waiting for database writes.", ex);
            }
        }
        if (this.database != null) {
            this.database.close();
        }
    }

    private boolean packetEventsIsSupported() {
        Plugin packetEvents = getServer().getPluginManager().getPlugin(PACKET_EVENTS);
        String version = packetEvents == null ? "none" : packetEvents.getPluginMeta().getVersion();
        if (PacketEventsVersion.isSupported(version)) {
            return true;
        }
        getLogger().severe("Vanish needs PacketEvents " + PacketEventsVersion.MINIMUM
                + " or later, but found " + version + "; disabling.");
        return false;
    }

    public @NotNull AtomicReference<VanishSettings> settings() {
        return this.settings;
    }

    public @NotNull MessageContainer messages() {
        return this.messages;
    }

    public @NotNull AtomicReference<PlayerNames> playerNames() {
        return this.playerNames;
    }
}
```

Plan 2 adds accessors for `states` and `mainThreadExecutor` when it first uses them, and adds the vanished-player set loaded from `states.vanishedPlayers()`.

- [ ] Run `./gradlew build`. Expect `BUILD SUCCESSFUL`, with test counts at or above the previous task's.
- [ ] Verify by hand:
  1. Run `./gradlew :platform:paper-plugin:runServer`. On first run, accept the EULA through run-paper's prompt or `run/eula.txt`.
  2. Expect the log to show PacketEvents 2.14.0 enabling before Vanish, and Vanish enabling with no SEVERE line.
  3. Check that `run/plugins/Vanish/` holds `settings.yml`, `messages.yml`, `defaults/settings.yml`, `defaults/messages.yml` and `vanish.db`.
  4. Stop the server with `stop`. Expect no SEVERE line on disable.
  5. Edit `run/plugins/Vanish/settings.yml` to set `audience: everybody`, start again, and expect a SEVERE line naming the invalid value followed by Vanish disabling. Restore the value afterwards.
  6. Delete `run/plugins/packetevents*.jar`, start again, and expect Paper to refuse to load Vanish because a required dependency is missing. Run `runServer` again to restore the jar.
- [ ] Report this task as manually verified, not covered by tests.
- [ ] Commit: `Wire settings, messages and storage into plugin start-up`

---

## Task 13: Update CLAUDE.md

**Files:**
- Modify: `CLAUDE.md`

- [ ] Add a section after "Modules":

```markdown
## Layout in platform:paper-plugin

| Package | Holds |
|---|---|
| `config` | Loading operator files: bundled copy, `defaults/` mirror, missing-key warning |
| `settings` | `VanishSettings` records and `SettingsLoader` for `settings.yml` |
| `message` | `MessageKeys` and `MessagesLoader` for `messages.yml` |
| `storage` | SQLite: `VanishStateRepository`, mapper, migrator. Migrations in `src/main/resources/sql/migrations/` |
| `names` | `PlayerNames` and the server-cache default |

## Two-part changes

- A migration script and its `MigrationStep` in `VanishSchemaMigrator.MIGRATIONS`
- A message key in `messages.yml` and its constant in `MessageKeys`
- A permission check and its declaration in `paper-plugin.yml`
- A mapper and its `addMapper` line in `SqliteDatabase`
```

- [ ] Run `./gradlew build`.
- [ ] Commit: `Document plugin layout in CLAUDE.md`

---

## Self-check

| Spec requirement | Task |
|---|---|
| Multi-module layout, conventions, relocation, `paper-plugin.yml` | 1 |
| Visibility rule and layer levels (section 5) | 2 |
| Suggestion word matching (section 8.1) | 3 |
| Chat suffix modes and whole-suffix trim (section 7) | 4 |
| Custom command templates and command list (section 7) | 5 |
| PacketEvents 2.14.0 minimum (section 2) | 6, 12 |
| Bundled copy, `defaults/`, missing-key warning, no saving back (section 12) | 7 |
| `settings.yml` records, `@Required`, clamps, guard test (section 12) | 8 |
| `messages.yml`, `MessageKeys`, both guard tests, merge direction (section 9) | 9 |
| SQLite table, migrator, mappers, no stored names (section 6) | 10 |
| `PlayerNames` with server-cache default (section 6) | 11 |
| Fatal start-up failures disable the plugin; executor shutdown (section 2) | 12 |

Names checked across tasks: `ConfigFiles.bundledText` (Tasks 7, 8, 9), `MissingKeys.dottedPath` (Tasks 7, 9), `SettingsLoader.FILE_NAME` (Task 8), `MessagesLoader.FILE_NAME` (Task 9), `SqliteDatabase.session` (Task 10), `PlayerNames` (Tasks 11, 12).
