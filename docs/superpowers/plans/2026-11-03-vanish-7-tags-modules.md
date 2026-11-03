# Vanish Plan 7: Message tags and the first modules

**Goal:** the message tags of spec section 9 in every message that has a subject player, the module system of spec section 3, and the three modules that plug into tags and name lookups: PlaceholderAPI, Vault and Namebook.
**Spec:** [docs/superpowers/specs/2026-11-01-vanish-paper-plugin-design.md](../specs/2026-11-01-vanish-paper-plugin-design.md), sections 3 and 9.
**Builds on:** [plan 6](2026-11-03-vanish-6-spy-tools.md), merged to `main` as `ca61f7e`.

## Why this plan exists

A check of the spec against what plans 1 to 6 built found that section 9's tags (`<ping>`, `<tps>`, `<health>`, `<max_health>`, `<use_level>`, `<see_level>`, and the module-provided `<vault_*>` and `<papi:...>`) were never built: messages fill only `<player>`, `<actor>` and their own values. The tags come first here, because two of the modules supply tags.

## Series, revised again

| Plan | Scope |
|---|---|
| 1 to 6 | Done |
| **7. Tags and the first modules** (this plan) | Message tags, the module host, `placeholderapi-adapter`, `vault-adapter`, `namebook-adapter` |
| 8. The other modules and the last live tests | `essentials-adapter`, `libsdisguises-adapter`, `discordsrv-adapter`, `openinv-adapter`; reload, restart and Cloud-parser live tests |

## Design settled here

- **One `MessageTags.forSubject(Player)` resolver** carries `<player>`, the six stat tags and every module's tags. Every message about an online player passes it; messages about an offline player keep a plain `<player>` value.
- **Module tags are providers,** `Function<Player, TagResolver>` registered under the module's name. A provider that throws is skipped and logged once, so a broken module cannot break Vanish's messages.
- **The module entry class names no partner types,** and neither do its fields: the binding returns a plain `Runnable` that undoes everything it registered. The JVM may load a field's type when it loads the class, so even a field typed as a binding class is avoided.
- **PlaceholderAPI values and Vault prefixes are legacy text.** They are converted with `LegacyComponentSerializer` and inserted as components, never parsed as MiniMessage, as spec section 9 requires.
- **`%vanish_playercount%` counts what the requesting player could see:** online players minus vanished players hidden from them, or minus every online vanished player when there is no requesting player.

## Versions

| Library | Version | Repository |
|---|---|---|
| PlaceholderAPI | 2.12.3 | `https://repo.extendedclip.com/releases/` |
| VaultAPI | 1.7.1 | `https://jitpack.io` |
| namebook-api | 1.0.1-SNAPSHOT | Minecraft Cities Network snapshots |
| PlaceholderAPI plugin (live tests) | Modrinth 2.12.3, supports 26.3 | checksum-verified download |

## Changes made while building

- **Task 3, live test added:** a new behaviour needs a live test, so `MessageTagLiveTest` replaces the `vanish.vanished` line with every built-in tag and checks the filled text. It failed with the tags removed from `notifyVanished`. `LiveServer.start` now takes a `Setup` record (operators, `settings.yml` and `messages.yml` line replacements, extra plugin jars); the two-argument form stays.
- **Task 3, `MessageTags` is created in `onEnable`,** not as a field initializer, because the plugin's logger is not ready while the plugin is constructed.
- **Task 3, `/vanish` actor replies** use the target's tags if the target is still online when the change completes, else the plain name.
- **Task 4:** the live-test JVM now gets `--enable-native-access=ALL-UNNAMED`, as unit tests do, for MCProtocolLib's Netty.
- **Task 6, `LegacyText`:** replacing every `&` turned literal text such as "R & D" into a broken code; only an `&` followed by a code character is converted, with a test.
- **Review, guarded module tags:** the `<papi>` tag calls PlaceholderAPI while the message is parsed, after the provider returned, so the provider guard missed it. MiniMessage swallows such a failure but prints the raw tag and logs nothing. Each module's resolver is now wrapped: a failure shows nothing and is logged once. The unit test fails without the wrapper.
- **Review, Vault:** the chat provider is looked up for each message rather than once, so a permissions plugin that registers its Vault chat after Vanish enables is still used. `Hooked into Vault.` is logged whenever Vault is present.
- **Review, placeholders:** `PlaceholderFacts` is an interface answered lazily, so `%vanish_isvanished%` no longer scans every online player and serializes four messages on each request. Whether the requester is online comes from `Sessions`, not `Server#getPlayer`, because PlaceholderAPI may ask off the main thread.
- **Task 8, sensitivity:** making `VanishPlaceholders.resolve` answer nothing fails the placeholder test; not registering the `<papi>` provider fails the tag test; not starting modules fails `ModuleLiveTest`.
- **Not covered live here:** `vault-adapter` and `namebook-adapter` with their plugins installed. Vault needs a chat provider plugin as well, and Namebook has no public build; both are left to plan 8's M1 work. Their behaviour is unit-tested, and both load and log correctly without their plugins.

- **Result:** 246 unit tests and 29 live tests, all passing.

## Baseline

`main` at `ca61f7e`: 223 unit tests and 24 live tests, all passing.

---

## Task 1: Stat colours

**Files:** create `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/format/StatColors.java`; test `core/src/test/java/.../core/format/StatColorsTest.java`.

**Interfaces:** `static int cappedPing(int)`, `static String pingColor(int)`, `static String tpsColor(double)`, `static String formatTps(double)`, `static Optional<String> healthColor(double)`, `static String formatHealth(double)`. Colours are Adventure `NamedTextColor` names.

- [ ] Write the failing test:

```java
package com.minecraftcitiesnetwork.vanish.core.format;

import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class StatColorsTest {

    @Test
    void pingColoursFollowTheSpecThresholds() {
        Assertions.assertEquals("dark_green", StatColors.pingColor(79));
        Assertions.assertEquals("green", StatColors.pingColor(80));
        Assertions.assertEquals("green", StatColors.pingColor(149));
        Assertions.assertEquals("gold", StatColors.pingColor(150));
        Assertions.assertEquals("red", StatColors.pingColor(300));
        Assertions.assertEquals("dark_red", StatColors.pingColor(600));
    }

    @Test
    void pingIsCappedAndNeverNegative() {
        Assertions.assertEquals(999_999, StatColors.cappedPing(5_000_000));
        Assertions.assertEquals(0, StatColors.cappedPing(-1));
    }

    @Test
    void tpsColoursFollowTheSpecThresholds() {
        Assertions.assertEquals("dark_green", StatColors.tpsColor(19.5));
        Assertions.assertEquals("green", StatColors.tpsColor(19));
        Assertions.assertEquals("gold", StatColors.tpsColor(15));
        Assertions.assertEquals("red", StatColors.tpsColor(12));
        Assertions.assertEquals("dark_red", StatColors.tpsColor(8));
    }

    @Test
    void tpsIsShownToOneDecimalAndCappedAtTwenty() {
        Assertions.assertEquals("20.0", StatColors.formatTps(20.04));
        Assertions.assertEquals("18.3", StatColors.formatTps(18.27));
    }

    @Test
    void healthIsRedOnlyBelowOne() {
        Assertions.assertEquals(Optional.of("red"), StatColors.healthColor(0.5));
        Assertions.assertEquals(Optional.empty(), StatColors.healthColor(1));
        Assertions.assertEquals("19.5", StatColors.formatHealth(19.5));
    }
}
```

- [ ] Run `./gradlew :core:test --tests "*StatColorsTest"`. Expect FAIL: the class does not exist.
- [ ] Implement:

```java
package com.minecraftcitiesnetwork.vanish.core.format;

import java.util.Locale;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/** Spec section 9: how ping, TPS and health are coloured and written. Colours are Adventure colour names. */
public final class StatColors {

    public static final int PING_CAP = 999_999;
    private static final double MAX_TPS = 20;

    private StatColors() {
    }

    public static int cappedPing(int ping) {
        return Math.min(Math.max(ping, 0), PING_CAP);
    }

    public static @NotNull String pingColor(int ping) {
        if (ping < 80) {
            return "dark_green";
        }
        if (ping < 150) {
            return "green";
        }
        if (ping < 300) {
            return "gold";
        }
        return ping < 600 ? "red" : "dark_red";
    }

    public static @NotNull String tpsColor(double tps) {
        if (tps > 19) {
            return "dark_green";
        }
        if (tps > 15) {
            return "green";
        }
        if (tps > 12) {
            return "gold";
        }
        return tps > 8 ? "red" : "dark_red";
    }

    public static @NotNull String formatTps(double tps) {
        return String.format(Locale.ROOT, "%.1f", Math.min(tps, MAX_TPS));
    }

    public static @NotNull Optional<String> healthColor(double health) {
        return health < 1 ? Optional.of("red") : Optional.empty();
    }

    public static @NotNull String formatHealth(double health) {
        return String.format(Locale.ROOT, "%.1f", health);
    }
}
```

- [ ] Run the same command and expect PASS, 5 tests. Run `./gradlew build`.
- [ ] Commit: `Add stat colours for message tags`

---

## Task 2: Message tags

**Files:**
- Create in `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/message/`: `MessageTagRegistry.java`, `SubjectStats.java`, `MessageTags.java`
- Test: `platform/paper-plugin/src/test/java/.../paper/message/MessageTagsTest.java`

**Interfaces:**
- `interface MessageTagRegistry`: `register(String owner, Function<Player, TagResolver> provider)`, `unregister(String owner)`
- `record SubjectStats(String name, int ping, double tps, double health, double maxHealth, int useLevel, int seeLevel)`
- `MessageTags(Sessions, DoubleSupplier tps, Logger) implements MessageTagRegistry`; `TagResolver forSubject(Player)`; `static TagResolver builtIn(SubjectStats)`

- [ ] Write the failing test:

```java
package com.minecraftcitiesnetwork.vanish.paper.message;

import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class MessageTagsTest {

    private static final SubjectStats STATS = new SubjectStats("Alex", 120, 19.97, 0.5, 20, 3, 4);

    private static Component render(String text) {
        return MiniMessage.miniMessage().deserialize(text, MessageTags.builtIn(STATS));
    }

    @Test
    void everyBuiltInTagIsFilled() {
        Assertions.assertEquals("Alex 120 20.0 0.5 20.0 3 4", PlainTextComponentSerializer.plainText()
                .serialize(render("<player> <plain_ping> <plain_tps> <health> <max_health> <use_level> <see_level>")));
    }

    @Test
    void pingAndTpsAreColoured() {
        Assertions.assertEquals(NamedTextColor.GREEN, findColour(render("<ping>"), "120"));
        Assertions.assertEquals(NamedTextColor.DARK_GREEN, findColour(render("<tps>"), "20.0"));
    }

    @Test
    void healthBelowOneIsRed() {
        Assertions.assertEquals(NamedTextColor.RED, findColour(render("<health>"), "0.5"));
    }

    @Test
    void providersCanBeRegisteredAndRemoved() {
        MessageTags tags = new MessageTags(new com.minecraftcitiesnetwork.vanish.core.state.Sessions(), () -> 20,
                Logger.getLogger(MessageTagsTest.class.getName()));
        tags.register("vault-adapter", player -> MessageContainerTags.empty());
        Assertions.assertEquals(1, tags.providerCount());
        tags.unregister("vault-adapter");
        Assertions.assertEquals(0, tags.providerCount());
    }

    private static NamedTextColor findColour(Component component, String text) {
        if (component instanceof net.kyori.adventure.text.TextComponent textComponent && textComponent.content().equals(text)) {
            return (NamedTextColor) component.color();
        }
        for (Component child : component.children()) {
            NamedTextColor found = findColour(child, text);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
```

Replace `MessageContainerTags.empty()` with `TagResolver.empty()`, and the qualified `Sessions` and `TextComponent` with imports. The test body is otherwise as written.

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*MessageTagsTest"`. Expect FAIL: the classes do not exist.
- [ ] Implement.

`MessageTagRegistry.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.message;

import java.util.function.Function;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The host interface modules add message tags through, such as {@code <vault_prefix>}. A provider is called
 * for the message's subject player and must not block.
 */
public interface MessageTagRegistry {

    void register(@NotNull String owner, @NotNull Function<Player, TagResolver> provider);

    void unregister(@NotNull String owner);
}
```

`SubjectStats.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.message;

import org.jetbrains.annotations.NotNull;

/** The values the built-in tags show for one player. */
public record SubjectStats(@NotNull String name, int ping, double tps, double health, double maxHealth, int useLevel,
                           int seeLevel) {
}
```

`MessageTags.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.message;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.format.StatColors;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Spec section 9's tags for a message about one player, plus every module's tags. */
public final class MessageTags implements MessageTagRegistry {

    private final Sessions sessions;
    private final DoubleSupplier tps;
    private final Logger logger;
    private final Map<String, Function<Player, TagResolver>> providers = new ConcurrentHashMap<>();
    private final Set<String> failedProviders = ConcurrentHashMap.newKeySet();

    public MessageTags(@NotNull Sessions sessions, @NotNull DoubleSupplier tps, @NotNull Logger logger) {
        this.sessions = sessions;
        this.tps = tps;
        this.logger = logger;
    }

    @Override
    public void register(@NotNull String owner, @NotNull Function<Player, TagResolver> provider) {
        this.providers.put(owner, provider);
        this.failedProviders.remove(owner);
    }

    @Override
    public void unregister(@NotNull String owner) {
        this.providers.remove(owner);
    }

    int providerCount() {
        return this.providers.size();
    }

    /** Every tag for a message whose subject is this online player. Main thread. */
    public @NotNull TagResolver forSubject(@NotNull Player subject) {
        Session session = this.sessions.get(subject.getUniqueId());
        AttributeInstance maxHealth = subject.getAttribute(Attribute.MAX_HEALTH);
        SubjectStats stats = new SubjectStats(subject.getName(), subject.getPing(), this.tps.getAsDouble(),
                subject.getHealth(), maxHealth == null ? subject.getHealth() : maxHealth.getValue(),
                session == null ? 0 : session.access().useLevel(),
                session == null ? 0 : session.access().viewer().seeLevel());
        List<TagResolver> resolvers = new ArrayList<>();
        resolvers.add(builtIn(stats));
        this.providers.forEach((owner, provider) -> {
            try {
                resolvers.add(provider.apply(subject));
            } catch (RuntimeException | LinkageError ex) {
                if (this.failedProviders.add(owner)) {
                    this.logger.log(Level.WARNING, owner + "'s message tags failed and are left out; further errors are not logged.", ex);
                }
            }
        });
        return TagResolver.resolver(resolvers);
    }

    public static @NotNull TagResolver builtIn(@NotNull SubjectStats stats) {
        int ping = StatColors.cappedPing(stats.ping());
        String tps = StatColors.formatTps(stats.tps());
        String health = StatColors.formatHealth(stats.health());
        Component healthComponent = StatColors.healthColor(stats.health())
                .map(colour -> Component.text(health, NamedTextColor.NAMES.value(colour)))
                .orElse(Component.text(health));
        return TagResolver.resolver(
                MessageContainer.value("player", stats.name()),
                MessageContainer.markup("ping", Component.text(Integer.toString(ping), NamedTextColor.NAMES.value(StatColors.pingColor(ping)))),
                MessageContainer.value("plain_ping", Integer.toString(ping)),
                MessageContainer.markup("tps", Component.text(tps, NamedTextColor.NAMES.value(StatColors.tpsColor(stats.tps())))),
                MessageContainer.value("plain_tps", tps),
                MessageContainer.markup("health", healthComponent),
                MessageContainer.value("max_health", StatColors.formatHealth(stats.maxHealth())),
                MessageContainer.value("use_level", Integer.toString(stats.useLevel())),
                MessageContainer.value("see_level", Integer.toString(stats.seeLevel())));
    }
}
```

- [ ] Run the same command and expect PASS, 4 tests. Run `./gradlew build`.
- [ ] Commit: `Add message tags`

---

## Task 3: Tags in every message with a subject

Server-only glue; the existing live tests check the messages still read the same.

**Files:** modify `VanishPlugin.java` (create `MessageTags` before the steps, accessor `messageTags()`), `vanish/BukkitVanishSteps.java`, `listener/StaffNotices.java` and its two callers, `listener/JoinListener.java` (reminder), `feature/BroadcastListener.java`, `feature/ActionBarTask.java`, `command/ToggleCommand.java` (replies about an online target), `command/ListCommand.java` (online rows).

- [ ] In each, replace `MessageContainer.value("player", <online player>.getName())` with `tags.forSubject(<online player>)`, and add `tags.forSubject(player)` to messages sent to a player about themselves (`vanish.vanished`, `vanish.visible`, `vanish.on-by-other`, `vanish.off-by-other`, `vanish.reminder`, `vanish.action-bar`). Values for an offline player stay `MessageContainer.value("player", name)`. `MessageTags` reaches each class through its constructor, as `MessageContainer` does.
- [ ] Create `MessageTags` in `VanishPlugin` as `new MessageTags(this.sessions, () -> getServer().getTPS()[0], getLogger())`.
- [ ] Run `./gradlew build` and `./gradlew :live-tests:liveTest`. Expect every test to pass: the wording is unchanged.
- [ ] Commit: `Fill message tags wherever a message has a subject`

---

## Task 4: The module host

**Files:**
- Create: `buildSrc/src/main/kotlin/paper-adapter.gradle.kts`
- Modify: `VanishPlugin.java` (start modules last in `onEnable`, stop them first in `onDisable`), `live-tests/build.gradle.kts` and `LiveServer.java` (install module jars)

- [ ] `paper-adapter.gradle.kts`:

```kotlin
// Applied by every adapter module. Module jars are loaded by the host's class loader, so they compile
// against the host and rewrite references to the host's relocated libraries with the same convention.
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
    testRuntimeOnly(libs.findLibrary("paper-api").get())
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
```

- [ ] In `VanishPlugin`, add a `@Nullable ModuleLifecycleManager<VanishPlugin> modules` field. At the very end of `onEnable`:

```java
        try {
            Path moduleDir = dataFolder.resolve("modules");
            Files.createDirectories(moduleDir);
            ModuleLifecycleManager<VanishPlugin> manager = new ModuleLifecycleManager<>(this, new ModuleLoader(moduleDir));
            this.modules = manager;
            manager.start();
        } catch (IOException | LinkageError ex) {
            // One bad module jar must not stop Vanish enabling.
            getLogger().log(Level.SEVERE, "Could not load modules.", ex);
        }
```

and at the very start of `onDisable`:

```java
        if (this.modules != null) {
            this.modules.stop();
        }
```

importing `java.nio.file.Files`, `ModuleLifecycleManager` and `ModuleLoader` from `com.minecraftcitiesnetwork.pluginInfrastructure.modules`.
- [ ] `live-tests/build.gradle.kts`: pass the adapter jars as `vanish.live.modules`, a path-separated list built from each `:platform:adapters:*` project's `libs/<name>-<version>.jar`, and make `liveTest` depend on each adapter's `shadowJar`. `LiveServer.start` copies them into `plugins/Vanish/modules/` after wiping `plugins/Vanish`. Add an overload `start(List<String> ops, Map<String, String> settings, List<String> extraPluginProperties)` whose extra entries name system properties holding further plugin jars, for the PlaceholderAPI test.
- [ ] Run `./gradlew build` and `./gradlew :live-tests:liveTest`.
- [ ] Commit: `Load adapter modules`

---

## Task 5: `placeholderapi-adapter`

**Files:**
- Modify: `settings.gradle.kts` (`include("platform:adapters:placeholderapi-adapter")`), `gradle/libs.versions.toml`, `buildSrc/src/main/kotlin/vanish-conventions.gradle.kts` (the extendedclip repository)
- Create in `platform/adapters/placeholderapi-adapter/`: `build.gradle.kts`, `src/main/resources/module-manifest.yml`, and in `src/main/java/com/minecraftcitiesnetwork/vanish/adapter/placeholderapi/`: `PlaceholderApiModule.java`, `PlaceholderApiBinding.java`, `VanishExpansion.java`, `PlaceholderFacts.java`, `VanishPlaceholders.java`
- Test: `src/test/java/.../adapter/placeholderapi/VanishPlaceholdersTest.java`

- [ ] Catalog: version `placeholderapi = "2.12.3"`, library `placeholderapi = { module = "me.clip:placeholderapi", version.ref = "placeholderapi" }`. Repository `https://repo.extendedclip.com/releases/` in the conventions.
- [ ] `build.gradle.kts`:

```kotlin
plugins {
    id("paper-adapter")
}

dependencies {
    compileOnly(libs.placeholderapi)
}
```

- [ ] `module-manifest.yml`:

```yaml
module-name: placeholderapi-adapter
entry-class: com.minecraftcitiesnetwork.vanish.adapter.placeholderapi.PlaceholderApiModule
author: Technofied
expected-plugin-class: com.minecraftcitiesnetwork.vanish.paper.VanishPlugin
reloadable: false
```

- [ ] Write the failing test, `VanishPlaceholdersTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VanishPlaceholdersTest {

    private static PlaceholderFacts facts(boolean vanished) {
        return new PlaceholderFacts(vanished, 3, 4, List.of("Alex", "Sam"), 7, "Yes", "No", "[V] ", "");
    }

    @Test
    void everyAliasOfIsVanishedAnswers() {
        for (String alias : List.of("isvanished", "isinvisible", "vanished", "invisible")) {
            Assertions.assertEquals("Yes", VanishPlaceholders.resolve(alias, facts(true)), alias);
            Assertions.assertEquals("No", VanishPlaceholders.resolve(alias, facts(false)), alias);
        }
    }

    @Test
    void thePrefixAndSuffixShowOnlyWhileVanished() {
        Assertions.assertEquals("[V] ", VanishPlaceholders.resolve("vanishprefix", facts(true)));
        Assertions.assertEquals("", VanishPlaceholders.resolve("vanishprefix", facts(false)));
        Assertions.assertEquals("", VanishPlaceholders.resolve("vanishsuffix", facts(true)));
    }

    @Test
    void listsCountsAndLevelsAnswer() {
        Assertions.assertEquals("Alex, Sam", VanishPlaceholders.resolve("vanishedplayers", facts(false)));
        Assertions.assertEquals("7", VanishPlaceholders.resolve("playercount", facts(false)));
        Assertions.assertEquals("3", VanishPlaceholders.resolve("uselevel", facts(false)));
        Assertions.assertEquals("4", VanishPlaceholders.resolve("seelevel", facts(false)));
    }

    @Test
    void levelsAreBlankForAnOfflinePlayer() {
        PlaceholderFacts offline = new PlaceholderFacts(false, null, null, List.of(), 0, "Yes", "No", "", "");
        Assertions.assertEquals("", VanishPlaceholders.resolve("uselevel", offline));
    }

    @Test
    void anUnknownPlaceholderIsLeftToPlaceholderApi() {
        Assertions.assertNull(VanishPlaceholders.resolve("nonsense", facts(true)));
    }

    @Test
    void namesIgnoreCase() {
        Assertions.assertEquals("Yes", VanishPlaceholders.resolve("IsVanished", facts(true)));
    }
}
```

- [ ] Run `./gradlew :platform:adapters:placeholderapi-adapter:test`. Expect FAIL: the classes do not exist.
- [ ] Implement.

`PlaceholderFacts.java`:

```java
package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** What {@code %vanish_*%} needs about the requesting player, gathered on the main thread. */
public record PlaceholderFacts(boolean vanished, @Nullable Integer useLevel, @Nullable Integer seeLevel,
                               @NotNull List<String> visibleVanishedNames, int visibleOnlineCount,
                               @NotNull String yes, @NotNull String no, @NotNull String prefix, @NotNull String suffix) {
}
```

`VanishPlaceholders.java`:

```java
package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import java.util.Locale;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The answers to {@code %vanish_<name>%}. Null means "not ours", which PlaceholderAPI leaves as typed. */
public final class VanishPlaceholders {

    private VanishPlaceholders() {
    }

    public static @Nullable String resolve(@NotNull String name, @NotNull PlaceholderFacts facts) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "isvanished", "isinvisible", "vanished", "invisible" -> facts.vanished() ? facts.yes() : facts.no();
            case "vanishprefix" -> facts.vanished() ? facts.prefix() : "";
            case "vanishsuffix" -> facts.vanished() ? facts.suffix() : "";
            case "vanishedplayers" -> String.join(", ", facts.visibleVanishedNames());
            case "playercount" -> Integer.toString(facts.visibleOnlineCount());
            case "uselevel" -> facts.useLevel() == null ? "" : facts.useLevel().toString();
            case "seelevel" -> facts.seeLevel() == null ? "" : facts.seeLevel().toString();
            default -> null;
        };
    }
}
```

`VanishExpansion.java`:

```java
package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** {@code %vanish_*%}. PlaceholderAPI asks on the main thread for chat and scoreboards. */
final class VanishExpansion extends PlaceholderExpansion {

    private final VanishPlugin plugin;

    VanishExpansion(@NotNull VanishPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "vanish";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Technofied";
    }

    @Override
    public @NotNull String getVersion() {
        return this.plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(@Nullable OfflinePlayer player, @NotNull String params) {
        return VanishPlaceholders.resolve(params, facts(player));
    }

    private @NotNull PlaceholderFacts facts(@Nullable OfflinePlayer player) {
        UUID id = player == null ? null : player.getUniqueId();
        Player online = player == null ? null : player.getPlayer();
        boolean hideInvisible = this.plugin.settings().get().layers().hideInvisibleInCommands();
        List<String> names = new ArrayList<>();
        int visibleOnline = 0;
        for (Player other : this.plugin.getServer().getOnlinePlayers()) {
            boolean vanished = this.plugin.vanishedPlayers().isVanished(other.getUniqueId());
            boolean seen = online == null ? !vanished : this.plugin.checker().canSee(online.getUniqueId(), other.getUniqueId());
            if (seen) {
                visibleOnline++;
            }
            if (vanished && (!hideInvisible || seen)) {
                names.add(other.getName());
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        Session session = id == null ? null : this.plugin.sessions().get(id);
        return new PlaceholderFacts(id != null && this.plugin.vanishedPlayers().isVanished(id),
                session == null ? null : session.access().useLevel(),
                session == null ? null : session.access().viewer().seeLevel(),
                names, visibleOnline, legacy(MessageKeys.INTEGRATION_PLACEHOLDER_YES), legacy(MessageKeys.INTEGRATION_PLACEHOLDER_NO),
                legacy(MessageKeys.INTEGRATION_PLACEHOLDER_PREFIX), legacy(MessageKeys.INTEGRATION_PLACEHOLDER_SUFFIX));
    }

    /** PlaceholderAPI's callers expect legacy colour codes. */
    private @NotNull String legacy(@NotNull String key) {
        return LegacyComponentSerializer.legacySection().serialize(this.plugin.messages().messageFor(key));
    }
}
```

`PlaceholderApiBinding.java`:

```java
package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.jetbrains.annotations.NotNull;

/** The only class that names PlaceholderAPI types. */
final class PlaceholderApiBinding {

    private static final String OWNER = "placeholderapi-adapter";

    private PlaceholderApiBinding() {
    }

    /** @return an action that undoes everything registered here */
    static @NotNull Runnable register(@NotNull VanishPlugin plugin) {
        VanishExpansion expansion = new VanishExpansion(plugin);
        expansion.register();
        plugin.messageTags().register(OWNER, subject -> TagResolver.resolver("papi", (arguments, context) -> {
            String name = arguments.popOr("<papi> needs a placeholder name, such as <papi:player_name>").value();
            String value = PlaceholderAPI.setPlaceholders(subject, "%" + name + "%");
            // A placeholder's value may be chosen by a player, so it is never parsed as MiniMessage.
            return Tag.selfClosingInserting(LegacyComponentSerializer.legacySection().deserialize(value));
        }));
        return () -> {
            plugin.messageTags().unregister(OWNER);
            expansion.unregister();
        };
    }
}
```

`PlaceholderApiModule.java`:

```java
package com.minecraftcitiesnetwork.vanish.adapter.placeholderapi;

import com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.nio.file.Path;
import java.util.logging.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Names no PlaceholderAPI type, so it loads even when PlaceholderAPI is missing. */
public final class PlaceholderApiModule extends SimplePluginModule<VanishPlugin> {

    private @Nullable Runnable unregister;

    public PlaceholderApiModule() {
    }

    @Override
    public void initialize(@NotNull VanishPlugin plugin, @NotNull Path dataFolder) {
        super.initialize(plugin, dataFolder);
        if (!plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            plugin.getLogger().info("PlaceholderAPI is not installed; placeholderapi-adapter does nothing.");
            return;
        }
        try {
            this.unregister = PlaceholderApiBinding.register(plugin);
            plugin.getLogger().info("Hooked into PlaceholderAPI.");
        } catch (LinkageError error) {
            plugin.getLogger().log(Level.SEVERE, "PlaceholderAPI is enabled but its classes are not reachable.", error);
        }
    }

    @Override
    public void shutdown(@NotNull VanishPlugin plugin) {
        if (this.unregister != null) {
            this.unregister.run();
            this.unregister = null;
        }
        unregisterListeners();
        super.shutdown(plugin);
    }
}
```

- [ ] Run the same command and expect PASS, 6 tests. Run `./gradlew build`; check `javap -v` on the module jar's `PlaceholderApiModule` names its superclass under `com/minecraftcitiesnetwork/vanish/libraries/com/minecraftcitiesnetwork/pluginInfrastructure/`.
- [ ] Commit: `Add placeholderapi-adapter`

---

## Task 6: `vault-adapter`

**Files:** as Task 5's shape, under `platform/adapters/vault-adapter/`: `VaultModule.java`, `VaultBinding.java`, `LegacyText.java`; test `LegacyTextTest.java`. Catalog `vault-api = { module = "com.github.MilkBowl:VaultAPI", version = "1.7.1" }` with version key `vault = "1.7.1"`; repository `https://jitpack.io`. Vault's API depends on an old Bukkit; exclude its transitive dependencies: `compileOnly(libs.vault.api) { isTransitive = false }`.

- [ ] Write the failing test:

```java
package com.minecraftcitiesnetwork.vanish.adapter.vault;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class LegacyTextTest {

    @Test
    void legacyColourCodesBecomeComponents() {
        Component prefix = LegacyText.component("§c[Admin] ");
        Assertions.assertEquals("[Admin] ", PlainTextComponentSerializer.plainText().serialize(prefix));
        Assertions.assertEquals(NamedTextColor.RED, prefix.color() != null ? prefix.color() : prefix.children().getFirst().color());
    }

    @Test
    void ampersandCodesAreUnderstoodToo() {
        Assertions.assertEquals("[Mod]", PlainTextComponentSerializer.plainText().serialize(LegacyText.component("&9[Mod]")));
    }

    @Test
    void aMissingValueIsEmpty() {
        Assertions.assertEquals(Component.empty(), LegacyText.component(null));
    }

    @Test
    void miniMessageInAValueIsNotParsed() {
        Assertions.assertEquals("<click:run_command:/op me>x", PlainTextComponentSerializer.plainText()
                .serialize(LegacyText.component("<click:run_command:/op me>x")));
    }
}
```

- [ ] Run its tests; expect FAIL.
- [ ] Implement `LegacyText.java`:

```java
package com.minecraftcitiesnetwork.vanish.adapter.vault;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Permission plugins store prefixes as legacy text, with either § or & codes. */
final class LegacyText {

    private LegacyText() {
    }

    static @NotNull Component component(@Nullable String text) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        return LegacyComponentSerializer.legacySection().deserialize(text.replace('&', LegacyComponentSerializer.SECTION_CHAR));
    }
}
```

`VaultBinding.java`:

```java
package com.minecraftcitiesnetwork.vanish.adapter.vault;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.milkbowl.vault.chat.Chat;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The only class that names Vault types. */
final class VaultBinding {

    private static final String OWNER = "vault-adapter";

    private VaultBinding() {
    }

    /** @return an action that undoes the registration, or null if no Vault chat provider is installed */
    static @Nullable Runnable register(@NotNull VanishPlugin plugin) {
        RegisteredServiceProvider<Chat> registration = plugin.getServer().getServicesManager().getRegistration(Chat.class);
        if (registration == null) {
            plugin.getLogger().info("Vault has no chat provider; vault-adapter does nothing.");
            return null;
        }
        Chat chat = registration.getProvider();
        plugin.messageTags().register(OWNER, subject -> TagResolver.resolver(
                MessageContainer.markup("vault_group", LegacyText.component(chat.getPrimaryGroup(subject))),
                MessageContainer.markup("vault_prefix", LegacyText.component(chat.getPlayerPrefix(subject))),
                MessageContainer.markup("vault_suffix", LegacyText.component(chat.getPlayerSuffix(subject)))));
        return () -> plugin.messageTags().unregister(OWNER);
    }
}
```

`VaultModule.java`: as `PlaceholderApiModule`, checking `isPluginEnabled("Vault")`, calling `VaultBinding.register(plugin)`, logging `Hooked into Vault.` when it returns non-null. Module name `vault-adapter`.

- [ ] Run its tests; expect PASS, 4 tests. Run `./gradlew build`.
- [ ] Commit: `Add vault-adapter`

---

## Task 7: `namebook-adapter`

**Files:** under `platform/adapters/namebook-adapter/`: `NamebookModule.java`, `NamebookBinding.java`, `NamebookPlayerNames.java`; test `NamebookPlayerNamesTest.java`. Catalog `namebook-api = { module = "com.minecraftcitiesnetwork:namebook-api", version = "1.0.1-SNAPSHOT" }` with version key `namebook = "1.0.1-SNAPSHOT"`.

- [ ] Write the failing test, using a hand-written fake of Namebook's `Namebook` interface:

```java
package com.minecraftcitiesnetwork.vanish.adapter.namebook;

import com.minecraftcitiesnetwork.namebook.api.Namebook;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class NamebookPlayerNamesTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");

    /** Knows one player, as Namebook's database would. */
    private static final class FakeNamebook implements Namebook {

        int lookups;

        @Override
        public CompletableFuture<Optional<String>> nameOf(UUID player) {
            this.lookups++;
            return CompletableFuture.completedFuture(ALEX.equals(player) ? Optional.of("Alex") : Optional.empty());
        }

        @Override
        public CompletableFuture<Optional<UUID>> uuidOf(String name) {
            this.lookups++;
            return CompletableFuture.completedFuture("alex".equalsIgnoreCase(name) ? Optional.of(ALEX) : Optional.empty());
        }

        @Override
        public CompletableFuture<Map<UUID, Optional<String>>> namesOf(Collection<UUID> players) {
            this.lookups++;
            Map<UUID, Optional<String>> names = new LinkedHashMap<>();
            for (UUID player : players) {
                names.put(player, ALEX.equals(player) ? Optional.of("Alex") : Optional.empty());
            }
            return CompletableFuture.completedFuture(names);
        }

        @Override
        public CompletableFuture<Map<String, Optional<UUID>>> uuidsOf(Collection<String> names) {
            throw new UnsupportedOperationException();
        }
    }

    @Test
    void lookupsGoToNamebook() {
        NamebookPlayerNames names = new NamebookPlayerNames(new FakeNamebook());
        Assertions.assertEquals(Optional.of("Alex"), names.nameOf(ALEX).join());
        Assertions.assertEquals(Optional.of(ALEX), names.uuidOf("ALEX").join());
        Assertions.assertEquals(Optional.of("Alex"), names.namesOf(List.of(ALEX)).join().get(ALEX));
    }

    @Test
    void aBlankNameIsUnknownWithoutAskingNamebook() {
        FakeNamebook namebook = new FakeNamebook();
        Assertions.assertEquals(Optional.empty(), new NamebookPlayerNames(namebook).uuidOf(" ").join());
        Assertions.assertEquals(0, namebook.lookups);
    }
}
```

Match the fake's signatures to `namebook-api` 1.0.1's `Namebook` interface (spec section 3 quotes it: nullable parameters, futures that never fail) if they differ, recording the change.
- [ ] Run its tests; expect FAIL.
- [ ] Implement `NamebookPlayerNames.java`:

```java
package com.minecraftcitiesnetwork.vanish.adapter.namebook;

import com.minecraftcitiesnetwork.namebook.api.Namebook;
import com.minecraftcitiesnetwork.vanish.paper.names.PlayerNames;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/** Vanish's name lookups answered by Namebook. Namebook's futures never fail and complete on its own thread. */
final class NamebookPlayerNames implements PlayerNames {

    private final Namebook namebook;

    NamebookPlayerNames(@NotNull Namebook namebook) {
        this.namebook = namebook;
    }

    @Override
    public @NotNull CompletableFuture<Optional<String>> nameOf(@NotNull UUID player) {
        return this.namebook.nameOf(player);
    }

    @Override
    public @NotNull CompletableFuture<Optional<UUID>> uuidOf(@NotNull String name) {
        if (name.isBlank()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return this.namebook.uuidOf(name);
    }

    @Override
    public @NotNull CompletableFuture<Map<UUID, Optional<String>>> namesOf(@NotNull Collection<UUID> players) {
        return this.namebook.namesOf(players);
    }
}
```

`NamebookBinding.java`:

```java
package com.minecraftcitiesnetwork.vanish.adapter.namebook;

import com.minecraftcitiesnetwork.namebook.api.Namebook;
import com.minecraftcitiesnetwork.namebook.api.NamebookFinder;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.names.ServerCachePlayerNames;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The only class that names Namebook types. */
final class NamebookBinding {

    private NamebookBinding() {
    }

    /** @return an action that restores the server-cache lookups, or null if Namebook registered no service */
    static @Nullable Runnable install(@NotNull VanishPlugin plugin) {
        Optional<Namebook> namebook = NamebookFinder.find(plugin.getServer().getServicesManager());
        if (namebook.isEmpty()) {
            plugin.getLogger().info("Namebook is installed but has not registered its service; namebook-adapter does nothing.");
            return null;
        }
        plugin.playerNames().set(new NamebookPlayerNames(namebook.get()));
        return () -> plugin.playerNames().set(ServerCachePlayerNames.forServer(plugin.getServer()));
    }
}
```

`NamebookModule.java`: as the others, checking `isPluginEnabled("Namebook")`, calling `NamebookBinding.install`, logging `Hooked into Namebook.`.
- [ ] Run its tests; expect PASS, 2 tests. Run `./gradlew build`.
- [ ] Commit: `Add namebook-adapter`

---

## Task 8: Live tests

**Files:** create `live-tests/src/test/java/.../live/ModuleLiveTest.java` and `.../live/PlaceholderLiveTest.java`; add a checksum-verified `downloadPlaceholderApi` task (`https://cdn.modrinth.com/data/lKEzGugV/versions/pIvQcXW8/PlaceholderAPI-2.12.3.jar`, SHA-512 `f048d55b633fd816c08e2e4472bd54a75fc4d13534682e6e7745408253d2f393706efdc389d12ca2cf28d4dc035a9afdda3eed9ecde51c7e332831391d9b6479`) whose path is passed as `vanish.live.placeholderapi`.

- [ ] `ModuleLiveTest`: with every module installed and none of their plugins, the server logs `PlaceholderAPI is not installed; placeholderapi-adapter does nothing.`, the same for Vault and Namebook, and no Vanish warning or error. Vanishing still works: a client vanishes and another stops seeing them.
- [ ] `PlaceholderLiveTest` (PlaceholderAPI installed): the log shows `Hooked into PlaceholderAPI.`; console `papi parse X1Alex %vanish_isvanished%` logs `No`; after `X1Alex` vanishes, the same command logs `Yes`; `papi parse X1Alex %vanish_playercount%` logs the online count minus the vanished player.
- [ ] Run `./gradlew :live-tests:liveTest`; expect every test to pass.
- [ ] Prove the new tests can fail: make `VanishPlaceholders.resolve` return null for everything and see `PlaceholderLiveTest` fail; restore.
- [ ] Commit: `Add live tests for modules and PlaceholderAPI`

---

## Task 9: Docs

- [ ] `CLAUDE.md`: the adapter modules (`platform/adapters/*`, `paper-adapter` convention, module jars go in `plugins/Vanish/modules/`), the host interfaces modules use (`messageTags()`, `playerNames()`, `silentChests()`), and the rule that an entry class and its fields name no partner types.
- [ ] Record changes made while building.
- [ ] Run `./gradlew build` and `./gradlew :live-tests:liveTest`.
- [ ] Commit: `Document message tags and modules`
