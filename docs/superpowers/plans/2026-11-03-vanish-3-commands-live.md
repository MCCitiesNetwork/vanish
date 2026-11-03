# Vanish Plan 3: Commands and live tests

**Goal:** the `/vanish` commands on Cloud, and a live-test module where real Minecraft 26.3 clients prove that one player disappears for another.
**Spec:** [docs/superpowers/specs/2026-11-01-vanish-paper-plugin-design.md](../specs/2026-11-01-vanish-paper-plugin-design.md), sections 4 (commands) and 11 (testing).
**Builds on:** [plan 2](2026-11-03-vanish-2-engine.md), merged to `main` as `cf6a191`.

## Why the live tests are not plugwright

The playbook's live-server skill uses plugwright, whose bots are mineflayer bots. A spike run while writing this plan found that they cannot test a 26.3 server:

- **Native:** mineflayer's protocol data (`minecraft-data` 3.119.0) stops at 26.1, and plugwright gives bots the server's own version, so a bot asks for 26.3 and fails.
- **Through ViaVersion 5.12.2:** bots joining as 26.1 were kicked straight away with "Invalid move player packet received", with physics on or off.

MCProtocolLib, the client library GeyserMC maintains, has spoken 26.3 natively (protocol 777) since 2026-10-14, and is published as `org.geysermc.mcprotocollib:protocol:26.3-2`. The spike connected two MCProtocolLib clients to a real Paper 26.3 server running Vanish. With auto-vanish on, the ordinary client never received the vanished player's tab entry or entity, and the staff client saw everyone. With it off, the control, both clients saw each other. So live tests are JUnit tests on MCProtocolLib clients, in a separate module that `build` never runs. They also see exactly the packets a player receives, which the spec's packet-level checks (J1, L1) need.

## Conventions

| Area | Skill |
|---|---|
| Commands, Cloud, permissions | `commands` |
| All Java | `code-style` |
| Rules and tests | `implement`, `testing` |
| Text a player reads | `localisation` |
| Hops to the main thread | `threading` |
| Live tests | `testing`, `live-server-testing` (with the tool changed, as above) |

## Command design settled here

- **Cloud's `greedyFlagYieldingStringParser` for the player in `on` and `off`.** It stops at the first flag, so `/vanish on -s` and `/vanish on Bob -s` both parse, with `-s` read as the flag rather than a player name. A plain word parser would read `-s` as a player.
- **`/vanish` and `/vanish <player>` take no flag,** as in spec section 4. A flag on the bare root would make Cloud's root node hold two variable children: the flag and the player.
- **`ToggleCommand` registers several commands,** not one. The playbook's Cloud pattern is one record per command, but one toggle covers four forms that share every rule.
- **One new message key, `common.internal-error`,** for an exception thrown inside a command. The cause is logged.
- **A subcommand name beats a player name,** as the spec says: Cloud tries literals before the player argument. A player named `list` is reached with `/vanish on list`.

## Changes made while building

- **Task 3** has 12 tests, not 10.
- **Task 5:** in a Gradle Kotlin script `java` names the Java extension, so `java.net.URI` does not resolve. The build script imports `URI` and `MessageDigest` instead.
- **Task 6, product bug:** `/vanish on -s` failed. Cloud's flag-yielding parser reports the optional player as present but empty when a flag follows straight on, and Paper's `getOfflinePlayerIfCached("")` throws. The command now treats a blank player as absent, `TargetResolver` answers `Unknown` for blank input without a lookup, and `ServerCachePlayerNames` never passes a blank name to Paper. Each has a unit test.
- **Task 6, test bug:** J1 counted Alex's first, visible join as a leaked join message. The client clears its chat before the rejoin.
- **Task 6, sensitivity:** breaking `hideFromViewersWhoCannotSee` fails V1, J1, the staff and console tests; J2 passes, because a late joiner is hidden by `applyJoin`. Breaking `applyJoin`'s hide fails J2. Both were restored.

## Baseline

`main` at `cf6a191`: 158 tests, all passing.

---

## Task 1: Cloud in the build

**Files:**
- Modify: `gradle/libs.versions.toml`, `platform/paper-plugin/build.gradle.kts`, `buildSrc/src/main/kotlin/vanish-shared-relocation.gradle.kts`

- [ ] Add to the catalog: version `cloud = "2.0.1"` and library `cloud-paper = { module = "org.incendo:cloud-paper", version.ref = "cloud" }`.
- [ ] Add `implementation(libs.cloud.paper)` to `platform/paper-plugin/build.gradle.kts`.
- [ ] Add `"org.incendo.cloud",` to the relocation list, with the comment `// Cloud is shaded; another plugin may ship a different version.`
- [ ] Run `./gradlew build`, then list what sits outside our package in the jar:

```sh
jar tf platform/paper-plugin/build/libs/vanish-paper-0.1.0-SNAPSHOT.jar \
  | grep -v '^com/minecraftcitiesnetwork/vanish/' \
  | grep -vE '^(META-INF|sql/|settings.yml|messages.yml|paper-plugin.yml|sqlite-jdbc.properties)' | cut -d/ -f1-3 | sort -u
```

Expect only `com/` and `com/minecraftcitiesnetwork/`. Any other package Cloud brought in (for example `org/apiguardian`) is added to the relocation list, with the same comment, and the check is run again.
- [ ] Commit: `Add Cloud to the build`

---

## Task 2: Command rules

**Files:**
- Create in `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/command/`: `ToggleAccess.java`, `ToggleCheck.java`, `SetLevelResult.java`, `SetLevelRule.java`
- Create: `core/.../core/format/DurationText.java`
- Test: `core/src/test/java/.../core/command/ToggleCheckTest.java`, `.../core/command/SetLevelRuleTest.java`, `.../core/format/DurationTextTest.java`

**Interfaces:**
- `sealed interface ToggleAccess` with `Allowed`, `Protected`, `Hidden`
- `static ToggleAccess ToggleCheck.check(boolean senderIsConsole, boolean senderIsTarget, boolean targetProtected, boolean hideInvisibleInCommands, boolean senderCanSeeTarget)`
- `sealed interface SetLevelResult` with `Accepted(int level)`, `LayersDisabled()`, `NotVanished()`, `Invalid(int maxLevel)`, `Denied(int level)`
- `static SetLevelResult SetLevelRule.check(boolean layersEnabled, boolean vanished, int level, int maxLevel, boolean strict, IntPredicate holdsLevelPermission)`
- `static String DurationText.ago(Duration elapsed)`: `2d 3h`, `3h 4m` or `4m`

- [ ] Write the failing tests.

`ToggleCheckTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ToggleCheckTest {

    @Test
    void anOrdinaryTargetCanBeToggled() {
        Assertions.assertInstanceOf(ToggleAccess.Allowed.class, ToggleCheck.check(false, false, false, false, true));
    }

    @Test
    void aProtectedTargetIsRefusedToOtherPlayers() {
        Assertions.assertInstanceOf(ToggleAccess.Protected.class, ToggleCheck.check(false, false, true, false, true));
    }

    @Test
    void theConsoleIgnoresProtection() {
        Assertions.assertInstanceOf(ToggleAccess.Allowed.class, ToggleCheck.check(true, false, true, true, false));
    }

    @Test
    void aPlayerCanAlwaysToggleThemselves() {
        Assertions.assertInstanceOf(ToggleAccess.Allowed.class, ToggleCheck.check(false, true, true, true, false));
    }

    @Test
    void aTargetTheSenderCannotSeeIsHiddenWhenConfigured() {
        Assertions.assertInstanceOf(ToggleAccess.Hidden.class, ToggleCheck.check(false, false, false, true, false));
        Assertions.assertInstanceOf(ToggleAccess.Allowed.class, ToggleCheck.check(false, false, false, false, false));
    }

    @Test
    void hidingWinsOverProtectionSoAHiddenTargetIsNotRevealed() {
        Assertions.assertInstanceOf(ToggleAccess.Hidden.class, ToggleCheck.check(false, false, true, true, false));
    }
}
```

`SetLevelRuleTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SetLevelRuleTest {

    @Test
    void aLevelInRangeIsAccepted() {
        Assertions.assertEquals(new SetLevelResult.Accepted(5), SetLevelRule.check(true, true, 5, 100, false, level -> false));
    }

    @Test
    void layersMustBeOn() {
        Assertions.assertEquals(new SetLevelResult.LayersDisabled(), SetLevelRule.check(false, true, 5, 100, false, level -> true));
    }

    @Test
    void thePlayerMustBeVanished() {
        Assertions.assertEquals(new SetLevelResult.NotVanished(), SetLevelRule.check(true, false, 5, 100, false, level -> true));
    }

    @Test
    void levelsOutsideOneToTheMaximumAreInvalid() {
        Assertions.assertEquals(new SetLevelResult.Invalid(100), SetLevelRule.check(true, true, 0, 100, false, level -> true));
        Assertions.assertEquals(new SetLevelResult.Invalid(100), SetLevelRule.check(true, true, 101, 100, false, level -> true));
        Assertions.assertEquals(new SetLevelResult.Accepted(100), SetLevelRule.check(true, true, 100, 100, false, level -> true));
    }

    @Test
    void strictModeNeedsThePermissionForThatLevel() {
        Assertions.assertEquals(new SetLevelResult.Denied(7), SetLevelRule.check(true, true, 7, 100, true, level -> level == 6));
        Assertions.assertEquals(new SetLevelResult.Accepted(6), SetLevelRule.check(true, true, 6, 100, true, level -> level == 6));
    }
}
```

`DurationTextTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.format;

import java.time.Duration;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class DurationTextTest {

    @Test
    void daysShowDaysAndHours() {
        Assertions.assertEquals("2d 3h", DurationText.ago(Duration.ofDays(2).plusHours(3).plusMinutes(4)));
    }

    @Test
    void hoursShowHoursAndMinutes() {
        Assertions.assertEquals("3h 4m", DurationText.ago(Duration.ofHours(3).plusMinutes(4)));
    }

    @Test
    void shortSpansShowMinutesOnly() {
        Assertions.assertEquals("4m", DurationText.ago(Duration.ofMinutes(4).plusSeconds(30)));
        Assertions.assertEquals("0m", DurationText.ago(Duration.ofSeconds(10)));
    }

    @Test
    void aNegativeSpanFromClockSkewShowsZero() {
        Assertions.assertEquals("0m", DurationText.ago(Duration.ofMinutes(-5)));
    }
}
```

- [ ] Run `./gradlew :core:test --tests "*ToggleCheckTest" --tests "*SetLevelRuleTest" --tests "*DurationTextTest"`. Expect FAIL: the classes do not exist.
- [ ] Implement.

`ToggleAccess.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

/** Whether a sender may change another player's vanish state. */
public sealed interface ToggleAccess {

    record Allowed() implements ToggleAccess {
    }

    /** The target holds {@code vanish.toggle.protected}. */
    record Protected() implements ToggleAccess {
    }

    /** The sender cannot see the target and commands hide such players, so it reads as "not found". */
    record Hidden() implements ToggleAccess {
    }
}
```

`ToggleCheck.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

import org.jetbrains.annotations.NotNull;

/** Spec section 4: protection applies to other players only; hiding is checked first, so it reveals nothing. */
public final class ToggleCheck {

    private ToggleCheck() {
    }

    public static @NotNull ToggleAccess check(boolean senderIsConsole, boolean senderIsTarget, boolean targetProtected,
                                              boolean hideInvisibleInCommands, boolean senderCanSeeTarget) {
        if (senderIsConsole || senderIsTarget) {
            return new ToggleAccess.Allowed();
        }
        if (hideInvisibleInCommands && !senderCanSeeTarget) {
            return new ToggleAccess.Hidden();
        }
        return targetProtected ? new ToggleAccess.Protected() : new ToggleAccess.Allowed();
    }
}
```

`SetLevelResult.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

/** The outcome of {@code /vanish setlevel}. */
public sealed interface SetLevelResult {

    record Accepted(int level) implements SetLevelResult {
    }

    record LayersDisabled() implements SetLevelResult {
    }

    record NotVanished() implements SetLevelResult {
    }

    record Invalid(int maxLevel) implements SetLevelResult {
    }

    record Denied(int level) implements SetLevelResult {
    }
}
```

`SetLevelRule.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.function.IntPredicate;
import org.jetbrains.annotations.NotNull;

/** Spec section 4, {@code setlevel}. */
public final class SetLevelRule {

    private SetLevelRule() {
    }

    public static @NotNull SetLevelResult check(boolean layersEnabled, boolean vanished, int level, int maxLevel,
                                                boolean strict, @NotNull IntPredicate holdsLevelPermission) {
        if (!layersEnabled) {
            return new SetLevelResult.LayersDisabled();
        }
        if (!vanished) {
            return new SetLevelResult.NotVanished();
        }
        if (level < 1 || level > maxLevel) {
            return new SetLevelResult.Invalid(maxLevel);
        }
        if (strict && !holdsLevelPermission.test(level)) {
            return new SetLevelResult.Denied(level);
        }
        return new SetLevelResult.Accepted(level);
    }
}
```

`DurationText.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.format;

import java.time.Duration;
import org.jetbrains.annotations.NotNull;

/** How long ago something happened, in the two largest units: {@code 2d 3h}, {@code 3h 4m} or {@code 4m}. */
public final class DurationText {

    private DurationText() {
    }

    public static @NotNull String ago(@NotNull Duration elapsed) {
        Duration span = elapsed.isNegative() ? Duration.ZERO : elapsed;
        long days = span.toDays();
        if (days > 0) {
            return days + "d " + span.toHoursPart() + "h";
        }
        long hours = span.toHours();
        if (hours > 0) {
            return hours + "h " + span.toMinutesPart() + "m";
        }
        return span.toMinutes() + "m";
    }
}
```

- [ ] Run the same command and expect PASS, 15 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add command rules: toggle access, setlevel and durations`

---

## Task 3: Targets, replies and suggestions

**Files:**
- Create in `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/command/`: `Target.java`, `TargetResolver.java`, `ToggleReplies.java`, `OnlineName.java`, `PlayerSuggestions.java`, `ListEntry.java`, `ListOrder.java`
- Modify: `platform/paper-plugin/src/main/resources/messages.yml`, `.../paper/message/MessageKeys.java` (add `common.internal-error`)
- Test: `platform/paper-plugin/src/test/java/.../paper/command/TargetResolverTest.java`, `.../command/ToggleRepliesTest.java`, `.../command/PlayerSuggestionsTest.java`, `.../command/ListOrderTest.java`

**Interfaces:**
- `sealed interface Target` with `Online(UUID id, String name)`, `Offline(UUID id, String name)`, `Unknown(String input)`
- `TargetResolver(Function<String, Optional<Target.Online>> onlineByName, Function<UUID, Optional<Target.Online>> onlineById, Supplier<PlayerNames> names)`, `CompletableFuture<Target> resolve(String input)`
- `static @Nullable String ToggleReplies.self(VanishChange, boolean vanishing)` and `actor(VanishChange, boolean vanishing)`: a `MessageKeys` key or null for "say nothing"
- `record OnlineName(UUID id, String name)`; `static List<String> PlayerSuggestions.names(Collection<OnlineName> online, Predicate<UUID> senderCanSee, Collection<String> offlineVanishedNames)`
- `record ListEntry(UUID id, String name, boolean online, @Nullable Instant lastSeen)`; `static List<ListEntry> ListOrder.sorted(Collection<ListEntry>)`: online first, then by name ignoring case

All run on the main thread except `resolve`'s future, which may complete on a name-lookup thread; commands hop back with `thenAcceptAsync(..., mainThread)`.

- [ ] Write the failing tests.

`TargetResolverTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.vanish.paper.names.ServerCachePlayerNames;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class TargetResolverTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID CASEY = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private final ServerCachePlayerNames names = new ServerCachePlayerNames(
            name -> name.equalsIgnoreCase("Casey") ? Optional.of(CASEY) : Optional.empty(),
            id -> id.equals(CASEY) ? Optional.of("Casey") : Optional.empty());
    private final TargetResolver resolver = new TargetResolver(
            name -> name.equalsIgnoreCase("Alex") ? Optional.of(new Target.Online(ALEX, "Alex")) : Optional.empty(),
            id -> id.equals(ALEX) ? Optional.of(new Target.Online(ALEX, "Alex")) : Optional.empty(),
            () -> this.names);

    @Test
    void anOnlinePlayerIsFoundByName() {
        Assertions.assertEquals(new Target.Online(ALEX, "Alex"), this.resolver.resolve("alex").join());
    }

    @Test
    void anOfflinePlayerIsFoundThroughTheNameLookup() {
        Assertions.assertEquals(new Target.Offline(CASEY, "Casey"), this.resolver.resolve("Casey").join());
    }

    @Test
    void aFullUuidFindsAnOfflinePlayerAndTheirName() {
        Assertions.assertEquals(new Target.Offline(CASEY, "Casey"), this.resolver.resolve(CASEY.toString()).join());
    }

    @Test
    void aFullUuidOfAnOnlinePlayerFindsThemOnline() {
        Assertions.assertEquals(new Target.Online(ALEX, "Alex"), this.resolver.resolve(ALEX.toString()).join());
    }

    @Test
    void anUnknownNameIsReported() {
        Assertions.assertEquals(new Target.Unknown("Nobody"), this.resolver.resolve("Nobody").join());
    }
}
```

`ToggleRepliesTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ToggleRepliesTest {

    @Test
    void theServiceAlreadyToldThePlayerAboutTheirOwnChange() {
        Assertions.assertNull(ToggleReplies.self(new VanishChange.Changed(), true));
        Assertions.assertNull(ToggleReplies.self(new VanishChange.StorageFailed(), true));
        Assertions.assertNull(ToggleReplies.self(new VanishChange.Cancelled(), false));
    }

    @Test
    void aSelfChangeToTheCurrentStateSaysSo() {
        Assertions.assertEquals(MessageKeys.VANISH_ALREADY_VANISHED, ToggleReplies.self(new VanishChange.AlreadyInState(), true));
        Assertions.assertEquals(MessageKeys.VANISH_NOT_VANISHED, ToggleReplies.self(new VanishChange.AlreadyInState(), false));
    }

    @Test
    void theActorIsToldTheOutcomeForAnotherPlayer() {
        Assertions.assertEquals(MessageKeys.VANISH_OTHER_ON, ToggleReplies.actor(new VanishChange.Changed(), true));
        Assertions.assertEquals(MessageKeys.VANISH_OTHER_OFF, ToggleReplies.actor(new VanishChange.Changed(), false));
        Assertions.assertEquals(MessageKeys.VANISH_ALREADY_INVISIBLE, ToggleReplies.actor(new VanishChange.AlreadyInState(), true));
        Assertions.assertEquals(MessageKeys.VANISH_ALREADY_VISIBLE, ToggleReplies.actor(new VanishChange.AlreadyInState(), false));
        Assertions.assertEquals(MessageKeys.COMMON_STORAGE_ERROR, ToggleReplies.actor(new VanishChange.StorageFailed(), true));
        Assertions.assertNull(ToggleReplies.actor(new VanishChange.Cancelled(), true));
    }
}
```

`PlayerSuggestionsTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PlayerSuggestionsTest {

    private static final OnlineName ALEX = new OnlineName(UUID.fromString("00000000-0000-0000-0000-000000000001"), "Alex");
    private static final OnlineName BOB = new OnlineName(UUID.fromString("00000000-0000-0000-0000-000000000002"), "bob");

    @Test
    void onlinePlayersTheSenderCanSeeAreSuggestedInOrder() {
        Assertions.assertEquals(List.of("Alex", "bob"), PlayerSuggestions.names(List.of(BOB, ALEX), id -> true, List.of()));
    }

    @Test
    void playersTheSenderCannotSeeAreLeftOut() {
        Assertions.assertEquals(List.of("bob"), PlayerSuggestions.names(List.of(BOB, ALEX), id -> !id.equals(ALEX.id()), List.of()));
    }

    @Test
    void offlineVanishedNamesAreAddedWithoutDuplicates() {
        Assertions.assertEquals(List.of("Alex", "Casey"),
                PlayerSuggestions.names(List.of(ALEX), id -> true, List.of("Casey", "alex")));
    }
}
```

`ListOrderTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ListOrderTest {

    private static ListEntry entry(String name, boolean online) {
        return new ListEntry(UUID.nameUUIDFromBytes(name.getBytes()), name, online, online ? null : Instant.EPOCH);
    }

    @Test
    void onlinePlayersComeFirstThenNamesIgnoringCase() {
        List<ListEntry> sorted = ListOrder.sorted(List.of(entry("zed", false), entry("Bea", true), entry("amy", false), entry("Cat", true)));
        Assertions.assertEquals(List.of("Bea", "Cat", "amy", "zed"), sorted.stream().map(ListEntry::name).toList());
    }
}
```

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*TargetResolverTest" --tests "*ToggleRepliesTest" --tests "*PlayerSuggestionsTest" --tests "*ListOrderTest"`. Expect FAIL: the classes do not exist.
- [ ] Add to `messages.yml` under `common:`, after `reload-failed`:

```yaml
  internal-error: '<prefix> <red>Something went wrong running that command. <gray>Tell an administrator.'
```

and to `MessageKeys.java`, after `COMMON_RELOAD_FAILED`:

```java
    public static final String COMMON_INTERNAL_ERROR = "common.internal-error";
```

- [ ] Implement.

`Target.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Who a command names. */
public sealed interface Target {

    record Online(@NotNull UUID id, @NotNull String name) implements Target {
    }

    record Offline(@NotNull UUID id, @NotNull String name) implements Target {
    }

    record Unknown(@NotNull String input) implements Target {
    }
}
```

`TargetResolver.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.vanish.paper.names.PlayerNames;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/**
 * Finds a command's target: an online player by name, then a full UUID, then a name through
 * {@link PlayerNames}. Call on the main thread; the future may complete on another thread.
 */
public final class TargetResolver {

    private final Function<String, Optional<Target.Online>> onlineByName;
    private final Function<UUID, Optional<Target.Online>> onlineById;
    private final Supplier<PlayerNames> names;

    public TargetResolver(@NotNull Function<String, Optional<Target.Online>> onlineByName,
                          @NotNull Function<UUID, Optional<Target.Online>> onlineById,
                          @NotNull Supplier<PlayerNames> names) {
        this.onlineByName = onlineByName;
        this.onlineById = onlineById;
        this.names = names;
    }

    public @NotNull CompletableFuture<Target> resolve(@NotNull String input) {
        Optional<Target.Online> online = this.onlineByName.apply(input);
        if (online.isPresent()) {
            return CompletableFuture.completedFuture(online.get());
        }
        Optional<UUID> id = parseUuid(input);
        if (id.isPresent()) {
            Optional<Target.Online> onlineWithId = this.onlineById.apply(id.get());
            if (onlineWithId.isPresent()) {
                return CompletableFuture.completedFuture(onlineWithId.get());
            }
            return this.names.get().nameOf(id.get())
                    .thenApply(name -> new Target.Offline(id.get(), name.orElse(input)));
        }
        return this.names.get().uuidOf(input)
                .thenApply(found -> found.<Target>map(uuid -> new Target.Offline(uuid, input))
                        .orElseGet(() -> new Target.Unknown(input)));
    }

    private static @NotNull Optional<UUID> parseUuid(@NotNull String input) {
        try {
            return Optional.of(UUID.fromString(input));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
```

`ToggleReplies.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Which message a toggle sends, or null when the vanish service has already said everything. */
public final class ToggleReplies {

    private ToggleReplies() {
    }

    /** For a player changing their own state. The service tells them of a change or a storage failure. */
    public static @Nullable String self(@NotNull VanishChange change, boolean vanishing) {
        return switch (change) {
            case VanishChange.AlreadyInState _ -> vanishing ? MessageKeys.VANISH_ALREADY_VANISHED : MessageKeys.VANISH_NOT_VANISHED;
            case VanishChange.Changed _, VanishChange.Cancelled _, VanishChange.StorageFailed _ -> null;
        };
    }

    /** For a sender changing another player's state; the message has a {@code <player>} slot. */
    public static @Nullable String actor(@NotNull VanishChange change, boolean vanishing) {
        return switch (change) {
            case VanishChange.Changed _ -> vanishing ? MessageKeys.VANISH_OTHER_ON : MessageKeys.VANISH_OTHER_OFF;
            case VanishChange.AlreadyInState _ -> vanishing ? MessageKeys.VANISH_ALREADY_INVISIBLE : MessageKeys.VANISH_ALREADY_VISIBLE;
            case VanishChange.StorageFailed _ -> MessageKeys.COMMON_STORAGE_ERROR;
            case VanishChange.Cancelled _ -> null;
        };
    }
}
```

`OnlineName.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;

public record OnlineName(@NotNull UUID id, @NotNull String name) {
}
```

`PlayerSuggestions.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.jetbrains.annotations.NotNull;

/** Names offered for a player argument: online players the sender can see, plus offline vanished players. */
public final class PlayerSuggestions {

    private PlayerSuggestions() {
    }

    public static @NotNull List<String> names(@NotNull Collection<OnlineName> online, @NotNull Predicate<UUID> senderCanSee,
                                             @NotNull Collection<String> offlineVanishedNames) {
        List<String> names = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (OnlineName player : online) {
            if (senderCanSee.test(player.id()) && seen.add(player.name().toLowerCase(Locale.ROOT))) {
                names.add(player.name());
            }
        }
        for (String name : offlineVanishedNames) {
            if (seen.add(name.toLowerCase(Locale.ROOT))) {
                names.add(name);
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return List.copyOf(names);
    }
}
```

`ListEntry.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import java.time.Instant;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** One row of {@code /vanish list}. {@code lastSeen} is null for online players and unknown players. */
public record ListEntry(@NotNull UUID id, @NotNull String name, boolean online, @Nullable Instant lastSeen) {
}
```

`ListOrder.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** The order of {@code /vanish list}: online players first, then names ignoring case. */
public final class ListOrder {

    private static final Comparator<ListEntry> ORDER = Comparator.comparing((ListEntry entry) -> !entry.online())
            .thenComparing(ListEntry::name, String.CASE_INSENSITIVE_ORDER);

    private ListOrder() {
    }

    public static @NotNull List<ListEntry> sorted(@NotNull Collection<ListEntry> entries) {
        return entries.stream().sorted(ORDER).toList();
    }
}
```

- [ ] Run the same command and expect PASS, 10 tests. Run `MessageKeysTest` too and expect it to pass with the new key.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add command targets, replies, suggestions and list order`

---

## Task 4: The commands

This task's classes run only on a server: they register with Cloud and talk to `Player`s. Their rules are tested in Tasks 2 and 3, and their behaviour by the live tests in Task 6. Report them as not covered by unit tests.

**Files:** create in `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/command/`:
- `VanishCommands.java` (manager, exception handlers, shared suggestion provider, registration)
- `ToggleCommand.java`, `ListCommand.java`, `HelpCommand.java`, `ReloadCommand.java`, `PickupsCommand.java`, `SetLevelCommand.java`

Modify: `.../paper/VanishPlugin.java` (call `VanishCommands.register` at the end of `onEnable`, before the API is registered).

**Interfaces:** `static void VanishCommands.register(VanishPlugin plugin)`.

- [ ] Implement `VanishCommands.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Server;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.exception.ArgumentParseException;
import org.incendo.cloud.exception.CommandExecutionException;
import org.incendo.cloud.exception.InvalidCommandSenderException;
import org.incendo.cloud.exception.InvalidSyntaxException;
import org.incendo.cloud.exception.NoPermissionException;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.PaperSimpleSenderMapper;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.suggestion.Suggestion;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;

/** Builds the Cloud manager and registers every command. Main thread, during onEnable. */
public final class VanishCommands {

    public static final String ROOT = "vanish";
    public static final String ROOT_ALIAS = "v";
    public static final String LIST_SHORTCUT = "vlist";

    private VanishCommands() {
    }

    @SuppressWarnings("UnstableApiUsage")
    public static void register(@NotNull VanishPlugin plugin) {
        PaperCommandManager<Source> manager = PaperCommandManager.builder(PaperSimpleSenderMapper.simpleSenderMapper())
                .executionCoordinator(ExecutionCoordinator.simpleCoordinator())
                .buildOnEnable(plugin);
        registerExceptionHandlers(manager, plugin);

        Server server = plugin.getServer();
        TargetResolver targets = new TargetResolver(
                name -> Optional.ofNullable(server.getPlayerExact(name)).map(player -> new Target.Online(player.getUniqueId(), player.getName())),
                id -> Optional.ofNullable(server.getPlayer(id)).map(player -> new Target.Online(player.getUniqueId(), player.getName())),
                plugin.playerNames()::get);
        SuggestionProvider<Source> players = playerSuggestions(plugin);
        Command.Builder<Source> root = manager.commandBuilder(ROOT, ROOT_ALIAS);

        new ToggleCommand(plugin, targets).register(manager, root, players);
        new ListCommand(plugin).register(manager, root, manager.commandBuilder(LIST_SHORTCUT));
        new HelpCommand(plugin).register(manager, root);
        new ReloadCommand(plugin).register(manager, root);
        new PickupsCommand(plugin).register(manager, root);
        new SetLevelCommand(plugin).register(manager, root);
    }

    private static void registerExceptionHandlers(@NotNull PaperCommandManager<Source> manager, @NotNull VanishPlugin plugin) {
        MessageContainer messages = plugin.messages();
        manager.exceptionController()
                .registerHandler(InvalidSyntaxException.class,
                        context -> reply(context.context().sender().source(), messages, MessageKeys.COMMON_INVALID_USAGE))
                .registerHandler(ArgumentParseException.class,
                        context -> reply(context.context().sender().source(), messages, MessageKeys.COMMON_INVALID_USAGE))
                .registerHandler(NoPermissionException.class,
                        context -> reply(context.context().sender().source(), messages, MessageKeys.COMMON_NO_PERMISSION))
                .registerHandler(InvalidCommandSenderException.class,
                        context -> reply(context.context().sender().source(), messages, MessageKeys.COMMON_PLAYERS_ONLY))
                .registerHandler(CommandExecutionException.class, context -> {
                    plugin.getLogger().log(Level.SEVERE, "A Vanish command failed.", context.exception().getCause());
                    reply(context.context().sender().source(), messages, MessageKeys.COMMON_INTERNAL_ERROR);
                });
    }

    /** Online players the sender can see, plus offline vanished players for senders who may toggle others. */
    private static @NotNull SuggestionProvider<Source> playerSuggestions(@NotNull VanishPlugin plugin) {
        return (context, input) -> {
            CommandSender sender = context.sender().source();
            List<OnlineName> online = new ArrayList<>();
            Set<UUID> onlineIds = new HashSet<>();
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                online.add(new OnlineName(player.getUniqueId(), player.getName()));
                onlineIds.add(player.getUniqueId());
            }
            Set<UUID> offlineVanished = new HashSet<>();
            if (sender.hasPermission(Permissions.COMMAND_TOGGLE_OTHERS)) {
                for (UUID id : plugin.vanishedPlayers().all()) {
                    if (!onlineIds.contains(id)) {
                        offlineVanished.add(id);
                    }
                }
            }
            return plugin.playerNames().get().namesOf(offlineVanished).thenApply(names -> {
                List<String> offlineNames = names.values().stream().flatMap(Optional::stream).toList();
                return PlayerSuggestions.names(online,
                        id -> !(sender instanceof Player viewer) || plugin.checker().canSee(viewer.getUniqueId(), id),
                        offlineNames).stream().map(Suggestion::suggestion).toList();
            });
        };
    }

    static void reply(@NotNull CommandSender sender, @NotNull MessageContainer messages, @NotNull String key) {
        sender.sendMessage(messages.messageFor(key));
    }
}
```

- [ ] Implement `ToggleCommand.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.core.command.ToggleAccess;
import com.minecraftcitiesnetwork.vanish.core.command.ToggleCheck;
import com.minecraftcitiesnetwork.vanish.core.permission.AccessResolver;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.LayerSettings;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.PlayerSource;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.permission.PredicatePermission;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** {@code /vanish}, {@code /vanish <player>}, and {@code /vanish on|off [player] [--silent]}. */
public record ToggleCommand(@NotNull VanishPlugin plugin, @NotNull TargetResolver targets) {

    private static final String PLAYER = "player";
    private static final String SILENT = "silent";

    @SuppressWarnings("UnstableApiUsage")
    public void register(@NotNull PaperCommandManager<Source> manager, Command.@NotNull Builder<Source> root,
                         @NotNull SuggestionProvider<Source> players) {
        PredicatePermission<Source> mayVanish = PredicatePermission.of(source -> mayVanish(source.source()));
        manager.command(root.permission(mayVanish)
                .senderType(PlayerSource.class)
                .handler(context -> toggleSelf(context.sender().source(), null, false)));
        manager.command(root.required(PLAYER, StringParser.stringParser(), players)
                .permission(Permissions.COMMAND_TOGGLE_OTHERS)
                .handler(context -> toggleOther(context.sender().source(), context.get(PLAYER), null, false)));
        for (boolean vanishing : new boolean[] {true, false}) {
            manager.command(root.literal(vanishing ? "on" : "off")
                    .optional(PLAYER, StringParser.greedyFlagYieldingStringParser(), players)
                    .flag(manager.flagBuilder(SILENT).withAliases("s").withPermission(Permissions.COMMAND_TOGGLE_SILENT))
                    .permission(mayVanish)
                    .handler(context -> {
                        boolean silent = context.flags().isPresent(SILENT);
                        CommandSender sender = context.sender().source();
                        Optional<String> player = context.optional(PLAYER);
                        if (player.isPresent()) {
                            if (!sender.hasPermission(Permissions.COMMAND_TOGGLE_OTHERS)) {
                                VanishCommands.reply(sender, messages(), MessageKeys.COMMON_NO_PERMISSION);
                                return;
                            }
                            toggleOther(sender, player.get().strip(), vanishing, silent);
                        } else if (sender instanceof Player self) {
                            toggleSelf(self, vanishing, silent);
                        } else {
                            VanishCommands.reply(sender, messages(), MessageKeys.COMMON_PLAYERS_ONLY);
                        }
                    }));
        }
    }

    private boolean mayVanish(@NotNull CommandSender sender) {
        LayerSettings layers = this.plugin.settings().get().layers();
        return AccessResolver.resolve(sender::hasPermission, layers.enabled(), layers.maxLevel()).mayVanish();
    }

    /** @param forced true to vanish, false to reappear, null to toggle */
    private void toggleSelf(@NotNull Player player, @Nullable Boolean forced, boolean silent) {
        UUID id = player.getUniqueId();
        boolean vanishing = forced != null ? forced : !this.plugin.vanishedPlayers().isVanished(id);
        CompletableFuture<VanishChange> change = vanishing
                ? this.plugin.vanishService().vanish(id, null, silent)
                : this.plugin.vanishService().reappear(id, null, silent);
        change.thenAccept(result -> {
            String key = ToggleReplies.self(result, vanishing);
            if (key != null) {
                player.sendMessage(messages().messageFor(key));
            }
        });
    }

    private void toggleOther(@NotNull CommandSender sender, @NotNull String input, @Nullable Boolean forced, boolean silent) {
        this.targets.resolve(input).thenAcceptAsync(target -> applyToOther(sender, target, forced, silent),
                this.plugin.mainThreadExecutor());
    }

    private void applyToOther(@NotNull CommandSender sender, @NotNull Target target, @Nullable Boolean forced, boolean silent) {
        switch (target) {
            case Target.Unknown unknown -> notFound(sender, unknown.input());
            case Target.Online online -> {
                Player targetPlayer = this.plugin.getServer().getPlayer(online.id());
                if (targetPlayer == null) {
                    applyToOther(sender, new Target.Offline(online.id(), online.name()), forced, silent);
                    return;
                }
                if (sender instanceof Player self && self.getUniqueId().equals(online.id())) {
                    toggleSelf(self, forced, silent);
                    return;
                }
                ToggleAccess access = check(sender, online.id(), targetPlayer.hasPermission(Permissions.TOGGLE_PROTECTED));
                switch (access) {
                    case ToggleAccess.Hidden _ -> notFound(sender, online.name());
                    case ToggleAccess.Protected _ -> sender.sendMessage(messages().messageFor(MessageKeys.VANISH_CANNOT_TOGGLE,
                            MessageContainer.value("player", online.name())));
                    case ToggleAccess.Allowed _ -> {
                        boolean vanishing = forced != null ? forced : !this.plugin.vanishedPlayers().isVanished(online.id());
                        CompletableFuture<VanishChange> change = vanishing
                                ? this.plugin.vanishService().vanish(online.id(), sender.getName(), silent)
                                : this.plugin.vanishService().reappear(online.id(), sender.getName(), silent);
                        change.thenAccept(result -> replyToActor(sender, result, vanishing, online.name()));
                    }
                }
            }
            case Target.Offline offline -> {
                // An offline player's permissions are unknown, so protection cannot apply to them.
                if (check(sender, offline.id(), false) instanceof ToggleAccess.Hidden) {
                    notFound(sender, offline.name());
                    return;
                }
                boolean vanishing = forced != null ? forced : !this.plugin.vanishedPlayers().isVanished(offline.id());
                this.plugin.vanishService().setOffline(offline.id(), offline.name(), vanishing, sender.getName())
                        .thenAccept(result -> replyToActor(sender, result, vanishing, offline.name()));
            }
        }
    }

    private @NotNull ToggleAccess check(@NotNull CommandSender sender, @NotNull UUID target, boolean targetProtected) {
        boolean console = sender instanceof ConsoleCommandSender;
        boolean self = sender instanceof Player player && player.getUniqueId().equals(target);
        boolean canSee = !(sender instanceof Player player) || this.plugin.checker().canSee(player.getUniqueId(), target);
        boolean hideInvisible = this.plugin.settings().get().layers().hideInvisibleInCommands();
        return ToggleCheck.check(console, self, targetProtected, hideInvisible, canSee);
    }

    private void replyToActor(@NotNull CommandSender sender, @NotNull VanishChange result, boolean vanishing, @NotNull String name) {
        String key = ToggleReplies.actor(result, vanishing);
        if (key != null) {
            sender.sendMessage(messages().messageFor(key, MessageContainer.value("player", name)));
        }
    }

    private void notFound(@NotNull CommandSender sender, @NotNull String name) {
        sender.sendMessage(messages().messageFor(MessageKeys.COMMON_PLAYER_NOT_FOUND, MessageContainer.value("player", name)));
    }

    private @NotNull MessageContainer messages() {
        return this.plugin.messages();
    }
}
```

- [ ] Implement `ListCommand.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.format.DurationText;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

/** {@code /vanish list} and {@code /vlist}. */
public record ListCommand(@NotNull VanishPlugin plugin) {

    public void register(@NotNull PaperCommandManager<Source> manager, Command.@NotNull Builder<Source> root,
                         Command.@NotNull Builder<Source> shortcut) {
        manager.command(root.literal("list").permission(Permissions.COMMAND_LIST).handler(context -> run(context.sender().source())));
        manager.command(shortcut.permission(Permissions.COMMAND_LIST).handler(context -> run(context.sender().source())));
    }

    private void run(@NotNull CommandSender sender) {
        Set<UUID> shown = new HashSet<>();
        boolean hideInvisible = this.plugin.settings().get().layers().hideInvisibleInCommands();
        for (UUID id : this.plugin.vanishedPlayers().all()) {
            if (!hideInvisible || !(sender instanceof Player viewer) || this.plugin.checker().canSee(viewer.getUniqueId(), id)) {
                shown.add(id);
            }
        }
        this.plugin.playerNames().get().namesOf(shown)
                .thenAcceptAsync(names -> send(sender, entries(names)), this.plugin.mainThreadExecutor());
    }

    private @NotNull List<ListEntry> entries(@NotNull Map<UUID, Optional<String>> names) {
        List<ListEntry> entries = new ArrayList<>();
        for (Map.Entry<UUID, Optional<String>> name : names.entrySet()) {
            UUID id = name.getKey();
            Player online = this.plugin.getServer().getPlayer(id);
            if (online != null) {
                entries.add(new ListEntry(id, online.getName(), true, null));
            } else {
                long lastSeen = this.plugin.getServer().getOfflinePlayer(id).getLastSeen();
                entries.add(new ListEntry(id, name.getValue().orElse(id.toString()), false,
                        lastSeen > 0 ? Instant.ofEpochMilli(lastSeen) : null));
            }
        }
        return ListOrder.sorted(entries);
    }

    private void send(@NotNull CommandSender sender, @NotNull List<ListEntry> entries) {
        MessageContainer messages = this.plugin.messages();
        if (entries.isEmpty()) {
            sender.sendMessage(messages.messageFor(MessageKeys.LIST_EMPTY));
            return;
        }
        sender.sendMessage(messages.messageFor(MessageKeys.LIST_HEADER, MessageContainer.value("count", Integer.toString(entries.size()))));
        for (ListEntry entry : entries) {
            if (!(sender instanceof Player)) {
                String key = entry.online() ? MessageKeys.LIST_ROW_PLAIN : MessageKeys.LIST_ROW_PLAIN_OFFLINE;
                sender.sendMessage(messages.messageFor(key, MessageContainer.value("player", entry.name())));
                continue;
            }
            String key = entry.online() ? MessageKeys.LIST_ROW_ONLINE : MessageKeys.LIST_ROW_OFFLINE;
            Component row = messages.messageFor(key, MessageContainer.value("player", entry.name()));
            boolean clickable = clickable(sender, entry);
            row = row.hoverEvent(HoverEvent.showText(hover(entry, clickable)));
            if (clickable) {
                row = row.clickEvent(ClickEvent.runCommand("/" + VanishCommands.ROOT + " off " + entry.name()));
            }
            sender.sendMessage(row);
        }
    }

    private boolean clickable(@NotNull CommandSender sender, @NotNull ListEntry entry) {
        if (!sender.hasPermission(Permissions.COMMAND_TOGGLE_OTHERS)) {
            return false;
        }
        Player target = this.plugin.getServer().getPlayer(entry.id());
        return target == null || !target.hasPermission(Permissions.TOGGLE_PROTECTED);
    }

    private @NotNull Component hover(@NotNull ListEntry entry, boolean clickable) {
        MessageContainer messages = this.plugin.messages();
        TextComponent.Builder hover = Component.text();
        hover.append(messages.messageFor(entry.online() ? MessageKeys.LIST_HOVER_ONLINE_HERE : MessageKeys.LIST_HOVER_ONLINE_ELSEWHERE));
        if (entry.lastSeen() != null) {
            String ago = DurationText.ago(Duration.between(entry.lastSeen(), Instant.now()));
            hover.append(Component.newline()).append(messages.messageFor(MessageKeys.LIST_HOVER_LAST_PLAYED, MessageContainer.value("time", ago)));
        }
        if (clickable) {
            hover.append(Component.newline()).append(messages.messageFor(MessageKeys.LIST_HOVER_CLICK));
        }
        return hover.build();
    }
}
```

- [ ] Implement `HelpCommand.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

/** {@code /vanish help}: the commands the sender can run, then every declared permission. */
public record HelpCommand(@NotNull VanishPlugin plugin) {

    private record Entry(@NotNull String usage, @NotNull String permission, boolean console,
                         @NotNull String shortKey, @NotNull String longKey) {
    }

    private static final List<Entry> ENTRIES = List.of(
            new Entry("/vanish [on|off] [--silent]", Permissions.COMMAND_TOGGLE, false, MessageKeys.HELP_TOGGLE_SHORT, MessageKeys.HELP_TOGGLE_LONG),
            new Entry("/vanish [on|off] <player> [--silent]", Permissions.COMMAND_TOGGLE_OTHERS, true,
                    MessageKeys.HELP_TOGGLE_OTHERS_SHORT, MessageKeys.HELP_TOGGLE_OTHERS_LONG),
            new Entry("/vanish list", Permissions.COMMAND_LIST, true, MessageKeys.HELP_LIST_SHORT, MessageKeys.HELP_LIST_LONG),
            new Entry("/vanish help", Permissions.COMMAND_HELP, true, MessageKeys.HELP_HELP_SHORT, MessageKeys.HELP_HELP_LONG),
            new Entry("/vanish reload", Permissions.COMMAND_RELOAD, true, MessageKeys.HELP_RELOAD_SHORT, MessageKeys.HELP_RELOAD_LONG),
            new Entry("/vanish pickups", Permissions.COMMAND_PICKUPS, false, MessageKeys.HELP_PICKUPS_SHORT, MessageKeys.HELP_PICKUPS_LONG),
            new Entry("/vanish setlevel <level>", Permissions.COMMAND_SETLEVEL, false, MessageKeys.HELP_SETLEVEL_SHORT, MessageKeys.HELP_SETLEVEL_LONG));

    public void register(@NotNull PaperCommandManager<Source> manager, Command.@NotNull Builder<Source> root) {
        manager.command(root.literal("help").permission(Permissions.COMMAND_HELP).handler(context -> run(context.sender().source())));
    }

    @SuppressWarnings("UnstableApiUsage")
    private void run(@NotNull CommandSender sender) {
        MessageContainer messages = this.plugin.messages();
        boolean player = sender instanceof Player;
        sender.sendMessage(messages.messageFor(MessageKeys.HELP_HEADER));
        sender.sendMessage(messages.messageFor(MessageKeys.HELP_VERSION,
                MessageContainer.value("version", this.plugin.getPluginMeta().getVersion())));
        for (Entry entry : ENTRIES) {
            if (!sender.hasPermission(entry.permission()) || (!player && !entry.console())) {
                continue;
            }
            Component row = messages.messageFor(MessageKeys.HELP_ROW, MessageContainer.value("usage", entry.usage()),
                    MessageContainer.markup("description", messages.messageFor(entry.shortKey())));
            if (player) {
                row = row.hoverEvent(HoverEvent.showText(messages.messageFor(MessageKeys.HELP_HOVER,
                        MessageContainer.markup("description", messages.messageFor(entry.longKey())),
                        MessageContainer.value("permission", entry.permission()),
                        MessageContainer.markup("console", messages.messageFor(entry.console()
                                ? MessageKeys.HELP_CONSOLE_YES : MessageKeys.HELP_CONSOLE_NO)))));
            }
            sender.sendMessage(row);
        }
        sender.sendMessage(messages.messageFor(MessageKeys.HELP_PERMISSIONS_HEADER));
        for (Permission permission : this.plugin.getPluginMeta().getPermissions()) {
            sender.sendMessage(messages.messageFor(MessageKeys.HELP_PERMISSION_ROW,
                    MessageContainer.value("permission", permission.getName()),
                    MessageContainer.value("description", permission.getDescription())));
        }
    }
}
```

- [ ] Implement `ReloadCommand.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.reload.ReloadResult;
import org.bukkit.command.CommandSender;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

/** {@code /vanish reload} and {@code /vanish rl}. */
public record ReloadCommand(@NotNull VanishPlugin plugin) {

    public void register(@NotNull PaperCommandManager<Source> manager, Command.@NotNull Builder<Source> root) {
        manager.command(root.literal("reload", "rl").permission(Permissions.COMMAND_RELOAD)
                .handler(context -> run(context.sender().source())));
    }

    private void run(@NotNull CommandSender sender) {
        MessageContainer messages = this.plugin.messages();
        this.plugin.reloadService().reload().thenAccept(result -> sender.sendMessage(switch (result) {
            case ReloadResult.Reloaded reloaded -> messages.messageFor(MessageKeys.COMMON_RELOAD_SUCCESS,
                    MessageContainer.value("time", Long.toString(reloaded.millis())));
            case ReloadResult.Failed _ -> messages.messageFor(MessageKeys.COMMON_RELOAD_FAILED);
        }));
    }
}
```

- [ ] Implement `PickupsCommand.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.PlayerSource;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

/** {@code /vanish pickups}: whether the player picks up items while vanished. */
public record PickupsCommand(@NotNull VanishPlugin plugin) {

    public void register(@NotNull PaperCommandManager<Source> manager, Command.@NotNull Builder<Source> root) {
        manager.command(root.literal("pickups").permission(Permissions.COMMAND_PICKUPS)
                .senderType(PlayerSource.class)
                .handler(context -> run(context.sender().source())));
    }

    private void run(@NotNull Player player) {
        UUID id = player.getUniqueId();
        Session session = this.plugin.sessions().get(id);
        if (session == null) {
            return;
        }
        boolean next = !session.itemPickups();
        this.plugin.sessions().update(id, current -> current.withItemPickups(next));
        this.plugin.stateStore().saveItemPickups(id, next, this.plugin.vanishedPlayers().isVanished(id))
                .whenCompleteAsync((ignored, failure) -> {
                    if (failure != null) {
                        this.plugin.getLogger().log(Level.SEVERE, "Could not save " + player.getName() + "'s pickup setting.", failure);
                        this.plugin.sessions().update(id, current -> current.withItemPickups(!next));
                        player.sendMessage(this.plugin.messages().messageFor(MessageKeys.COMMON_STORAGE_ERROR));
                        return;
                    }
                    player.sendMessage(this.plugin.messages().messageFor(next ? MessageKeys.PICKUPS_ENABLED : MessageKeys.PICKUPS_DISABLED));
                }, this.plugin.mainThreadExecutor());
    }
}
```

- [ ] Implement `SetLevelCommand.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.command.SetLevelResult;
import com.minecraftcitiesnetwork.vanish.core.command.SetLevelRule;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.LayerSettings;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.PlayerSource;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.IntegerParser;
import org.jetbrains.annotations.NotNull;

/** {@code /vanish setlevel <level>}: the player's use level until they rejoin or Vanish reloads. */
public record SetLevelCommand(@NotNull VanishPlugin plugin) {

    private static final String LEVEL = "level";

    public void register(@NotNull PaperCommandManager<Source> manager, Command.@NotNull Builder<Source> root) {
        manager.command(root.literal("setlevel").required(LEVEL, IntegerParser.integerParser())
                .permission(Permissions.COMMAND_SETLEVEL)
                .senderType(PlayerSource.class)
                .handler(context -> run(context.sender().source(), context.<Integer>get(LEVEL))));
    }

    private void run(@NotNull Player player, int level) {
        UUID id = player.getUniqueId();
        LayerSettings layers = this.plugin.settings().get().layers();
        SetLevelResult result = SetLevelRule.check(layers.enabled(), this.plugin.vanishedPlayers().isVanished(id), level,
                layers.maxLevel(), layers.strictSetlevelPermissions(),
                candidate -> player.hasPermission(Permissions.SETLEVEL_LEVEL_PREFIX + candidate));
        MessageContainer messages = this.plugin.messages();
        player.sendMessage(switch (result) {
            case SetLevelResult.Accepted accepted -> {
                this.plugin.sessions().update(id, session -> session.withUseLevel(accepted.level()));
                this.plugin.vanishService().recheckTarget(id);
                yield messages.messageFor(MessageKeys.LEVEL_CHANGED, MessageContainer.value("level", Integer.toString(accepted.level())));
            }
            case SetLevelResult.LayersDisabled _ -> messages.messageFor(MessageKeys.LEVEL_LAYERS_DISABLED);
            case SetLevelResult.NotVanished _ -> messages.messageFor(MessageKeys.VANISH_NOT_VANISHED);
            case SetLevelResult.Invalid invalid -> messages.messageFor(MessageKeys.LEVEL_INVALID,
                    MessageContainer.value("max", Integer.toString(invalid.maxLevel())));
            case SetLevelResult.Denied denied -> messages.messageFor(MessageKeys.LEVEL_DENIED,
                    MessageContainer.value("level", Integer.toString(denied.level())));
        });
    }
}
```

- [ ] In `VanishPlugin.onEnable`, after the players-already-online loop and before the API is registered, add:

```java
        VanishCommands.register(this);
```

with `import com.minecraftcitiesnetwork.vanish.paper.command.VanishCommands;`.

- [ ] Run `./gradlew build`. Expect `BUILD SUCCESSFUL` with no warnings. A compile error against a Cloud signature is fixed against Cloud's source, and the fix is noted in this plan's "Changes made while building".
- [ ] Commit: `Add the vanish commands on Cloud`

---

## Task 5: The live-test module

**Files:**
- Modify: `settings.gradle.kts` (`include("live-tests")`), `gradle/libs.versions.toml`
- Create: `live-tests/build.gradle.kts`
- Create in `live-tests/src/test/java/com/minecraftcitiesnetwork/vanish/live/`: `LiveServer.java`, `TestClient.java`, `PlainText.java`, `Await.java`

**Catalog additions:**

```toml
[versions]
mcprotocollib = "26.3-2"
slf4j = "2.0.9"
paper-server-url = "https://fill-data.papermc.io/v1/objects/989f93c29d5b61fe52804f834ea6b3a0a5775d05412e238ec78107197a6b5be6/paper-26.3-238.jar"
paper-server-sha256 = "989f93c29d5b61fe52804f834ea6b3a0a5775d05412e238ec78107197a6b5be6"
packetevents-plugin-url = "https://cdn.modrinth.com/data/HYKaKraK/versions/m78nFxYg/packetevents-spigot-2.14.0.jar"
packetevents-plugin-sha512 = "18a942cb55f64783a63b28deea2cebbbe782e5d6a1089f6700430e183bfbce0a45398a640ed0dff4361b55190dcf47017f2ca7788f4a5c8c9efad1f549a63fe3"

[libraries]
mcprotocollib = { module = "org.geysermc.mcprotocollib:protocol", version.ref = "mcprotocollib" }
slf4j-nop = { module = "org.slf4j:slf4j-nop", version.ref = "slf4j" }
```

**Why pinned:** Paper build 238 and PacketEvents 2.14.0 are the versions the spike and plans 1 and 2 ran against. Both downloads are checked against their published checksums, so a changed file fails loudly.

- [ ] Write `live-tests/build.gradle.kts`:

```kotlin
import java.net.URI
import java.security.MessageDigest

plugins {
    java
    id("vanish-conventions")
}

repositories {
    maven {
        name = "opencollab"
        url = uri("https://repo.opencollab.dev/main/")
    }
}

dependencies {
    testImplementation(libs.mcprotocollib)
    // MCProtocolLib logs through SLF4J; without a provider SLF4J prints a warning on every run.
    testRuntimeOnly(libs.slf4j.nop)
}

/** Downloads a file once and checks it against its published checksum. */
abstract class DownloadFile : DefaultTask() {
    @get:Input abstract val url: Property<String>
    @get:Input abstract val algorithm: Property<String>
    @get:Input abstract val checksum: Property<String>
    @get:OutputFile abstract val destination: RegularFileProperty

    @TaskAction
    fun download() {
        val target = destination.get().asFile
        target.parentFile.mkdirs()
        URI(url.get()).toURL().openStream().use { input -> target.outputStream().use { input.copyTo(it) } }
        val actual = MessageDigest.getInstance(algorithm.get()).digest(target.readBytes())
            .joinToString("") { "%02x".format(it) }
        if (actual != checksum.get()) {
            target.delete()
            throw GradleException("Checksum mismatch for ${url.get()}: expected ${checksum.get()}, got $actual")
        }
    }
}

val downloadPaper by tasks.registering(DownloadFile::class) {
    url.set(libs.versions.paper.server.url)
    algorithm.set("SHA-256")
    checksum.set(libs.versions.paper.server.sha256)
    destination.set(layout.buildDirectory.file("downloads/paper.jar"))
}

val downloadPacketEvents by tasks.registering(DownloadFile::class) {
    url.set(libs.versions.packetevents.plugin.url)
    algorithm.set("SHA-512")
    checksum.set(libs.versions.packetevents.plugin.sha512)
    destination.set(layout.buildDirectory.file("downloads/packetevents.jar"))
}

val vanishJar = project(":platform:paper-plugin").layout.buildDirectory.file("libs/vanish-paper-${project.version}.jar")

// Live tests start a real Paper server, so they never run as part of test, check or build.
tasks.test {
    enabled = false
}

val liveTest by tasks.registering(Test::class) {
    description = "Runs the live-server tests against Paper 26.3 with real protocol-777 clients."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform()
    dependsOn(downloadPaper, downloadPacketEvents, ":platform:paper-plugin:shadowJar")
    systemProperty("vanish.live.paperJar", downloadPaper.get().destination.get().asFile.absolutePath)
    systemProperty("vanish.live.plugins", listOf(
        downloadPacketEvents.get().destination.get().asFile.absolutePath,
        vanishJar.get().asFile.absolutePath,
    ).joinToString(File.pathSeparator))
    systemProperty("vanish.live.settings",
        project(":platform:paper-plugin").layout.projectDirectory.file("src/main/resources/settings.yml").asFile.absolutePath)
    systemProperty("vanish.live.runDir", layout.buildDirectory.dir("live-server").get().asFile.absolutePath)
    // One server per test class; classes run one after another.
    maxParallelForks = 1
    outputs.upToDateWhen { false }
}
```

- [ ] Write `Await.java`:

```java
package com.minecraftcitiesnetwork.vanish.live;

import java.time.Duration;
import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Assertions;

/** Polls a condition, because packets arrive on network threads after a command returns. */
final class Await {

    static final Duration TIMEOUT = Duration.ofSeconds(10);

    private Await() {
    }

    static void until(@NotNull String what, @NotNull BooleanSupplier condition) {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                Assertions.fail("Timed out after " + TIMEOUT.toSeconds() + "s waiting until " + what);
            }
            pause(Duration.ofMillis(50));
        }
    }

    /** Waits a fixed time, for checks that something does not happen. */
    static void pause(@NotNull Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            Assertions.fail("Interrupted");
        }
    }
}
```

- [ ] Write `PlainText.java`:

```java
package com.minecraftcitiesnetwork.vanish.live;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import org.jetbrains.annotations.NotNull;

/**
 * Flattens a chat component to text. Text components give their content; translatable ones (vanilla's
 * join and leave lines) give their key, so a test can check for {@code multiplayer.player.joined}.
 */
final class PlainText {

    private PlainText() {
    }

    static @NotNull String of(@NotNull Component component) {
        StringBuilder text = new StringBuilder();
        append(component, text);
        return text.toString();
    }

    private static void append(@NotNull Component component, @NotNull StringBuilder text) {
        if (component instanceof TextComponent textComponent) {
            text.append(textComponent.content());
        } else if (component instanceof TranslatableComponent translatable) {
            text.append(translatable.key());
            for (TranslationArgument argument : translatable.arguments()) {
                text.append(' ');
                append(argument.asComponent(), text);
            }
        }
        for (Component child : component.children()) {
            append(child, text);
        }
    }
}
```

- [ ] Write `TestClient.java`:

```java
package com.minecraftcitiesnetwork.vanish.live;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.Component;
import org.geysermc.mcprotocollib.network.ClientSession;
import org.geysermc.mcprotocollib.network.Session;
import org.geysermc.mcprotocollib.network.event.session.SessionAdapter;
import org.geysermc.mcprotocollib.network.factory.ClientNetworkSessionFactory;
import org.geysermc.mcprotocollib.network.packet.Packet;
import org.geysermc.mcprotocollib.protocol.MinecraftProtocol;
import org.geysermc.mcprotocollib.protocol.data.game.PlayerListEntry;
import org.geysermc.mcprotocollib.protocol.data.game.PlayerListEntryAction;
import org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundLoginPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerInfoRemovePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerInfoUpdatePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundSystemChatPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundAddEntityPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundRemoveEntitiesPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.player.ClientboundPlayerPositionPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.ServerboundChatCommandPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.level.ServerboundAcceptTeleportationPacket;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Assertions;

/**
 * A real 26.3 client. It records what the server tells it about other players: the tab list, the player
 * entities it was sent, and every player it was ever told about, so a test can prove something never arrived.
 */
final class TestClient implements AutoCloseable {

    private final String name;
    private final ClientSession session;
    private final CountDownLatch inGame = new CountDownLatch(1);
    private final Set<UUID> tab = ConcurrentHashMap.newKeySet();
    private final Map<Integer, UUID> playerEntities = new ConcurrentHashMap<>();
    private final Set<UUID> everTold = ConcurrentHashMap.newKeySet();
    private final List<String> chat = new CopyOnWriteArrayList<>();

    private TestClient(@NotNull String name, int port) {
        this.name = name;
        this.session = ClientNetworkSessionFactory.factory()
                .setRemoteSocketAddress(new InetSocketAddress("127.0.0.1", port))
                .setProtocol(new MinecraftProtocol(name))
                .create();
        this.session.addListener(new SessionAdapter() {
            @Override
            public void packetReceived(Session session, Packet packet) {
                receive(packet);
            }
        });
    }

    static @NotNull TestClient connect(@NotNull String name, int port) {
        TestClient client = new TestClient(name, port);
        client.session.connect();
        try {
            Assertions.assertTrue(client.inGame.await(30, TimeUnit.SECONDS), name + " did not reach the game");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            Assertions.fail("Interrupted while " + name + " joined");
        }
        return client;
    }

    static @NotNull UUID offlineUuid(@NotNull String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private void receive(@NotNull Packet packet) {
        switch (packet) {
            case ClientboundLoginPacket _ -> this.inGame.countDown();
            case ClientboundPlayerPositionPacket position -> this.session.send(new ServerboundAcceptTeleportationPacket(
                    position.getId(), position.getPosition().getX(), position.getPosition().getY(),
                    position.getPosition().getZ(), position.getYRot(), position.getXRot()));
            case ClientboundPlayerInfoUpdatePacket update when update.getActions().contains(PlayerListEntryAction.ADD_PLAYER) -> {
                for (PlayerListEntry entry : update.getEntries()) {
                    this.tab.add(entry.getProfileId());
                    this.everTold.add(entry.getProfileId());
                }
            }
            case ClientboundPlayerInfoRemovePacket remove -> this.tab.removeAll(remove.getProfileIds());
            case ClientboundAddEntityPacket add when add.getType() == EntityType.PLAYER -> {
                this.playerEntities.put(add.getEntityId(), add.getUuid());
                this.everTold.add(add.getUuid());
            }
            case ClientboundRemoveEntitiesPacket remove -> {
                for (int id : remove.getEntityIds()) {
                    this.playerEntities.remove(id);
                }
            }
            case ClientboundSystemChatPacket message -> this.chat.add(PlainText.of(message.getContent()));
            default -> {
                // Other packets are not tracked.
            }
        }
    }

    @NotNull String name() {
        return this.name;
    }

    @NotNull UUID id() {
        return offlineUuid(this.name);
    }

    boolean seesInTab(@NotNull TestClient other) {
        return this.tab.contains(other.id());
    }

    boolean seesEntity(@NotNull TestClient other) {
        return this.playerEntities.containsValue(other.id());
    }

    boolean sees(@NotNull TestClient other) {
        return seesInTab(other) && seesEntity(other);
    }

    boolean seesNothingOf(@NotNull TestClient other) {
        return !seesInTab(other) && !seesEntity(other);
    }

    /** Whether the server ever sent this client a tab entry or entity for the other player. */
    boolean wasEverToldAbout(@NotNull UUID other) {
        return this.everTold.contains(other);
    }

    void forget(@NotNull UUID other) {
        this.everTold.remove(other);
    }

    boolean received(@NotNull String text) {
        return this.chat.stream().anyMatch(line -> line.contains(text));
    }

    void command(@NotNull String command) {
        this.session.send(new ServerboundChatCommandPacket(command));
    }

    @Override
    public void close() {
        this.session.disconnect(Component.text("Test finished"));
    }
}
```

- [ ] Write `LiveServer.java`:

```java
package com.minecraftcitiesnetwork.vanish.live;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.jetbrains.annotations.NotNull;

/**
 * A real Paper 26.3 server with PacketEvents and the built Vanish jar, started from the paths the
 * {@code liveTest} task passes in. Offline mode, so test clients need no accounts; whitelist off, because
 * 26.3 turns it on by default. Vanish's data is wiped on every start, so each test class begins clean.
 */
final class LiveServer implements AutoCloseable {

    private static final Duration START_TIMEOUT = Duration.ofMinutes(3);

    private final Process process;
    private final OutputStream console;
    private final List<String> log = new CopyOnWriteArrayList<>();
    private final int port;

    private LiveServer(@NotNull Process process, int port) {
        this.process = process;
        this.console = process.getOutputStream();
        this.port = port;
        Thread reader = new Thread(() -> {
            try (BufferedReader lines = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = lines.readLine()) != null) {
                    this.log.add(line);
                }
            } catch (IOException ignored) {
                // The server stopped.
            }
        }, "live-server-log");
        reader.setDaemon(true);
        reader.start();
    }

    /**
     * @param ops                names to make operators, who hold every Vanish permission by default
     * @param settingReplacements pairs of exact lines in the bundled settings.yml and their replacements
     */
    static @NotNull LiveServer start(@NotNull List<String> ops, @NotNull Map<String, String> settingReplacements) throws IOException {
        Path runDir = Path.of(System.getProperty("vanish.live.runDir"));
        Path plugins = runDir.resolve("plugins");
        Files.createDirectories(plugins);
        try (Stream<Path> old = Files.list(plugins)) {
            for (Path file : old.filter(path -> path.toString().endsWith(".jar")).toList()) {
                Files.delete(file);
            }
        }
        deleteRecursively(plugins.resolve("Vanish"));
        for (String jar : System.getProperty("vanish.live.plugins").split(File.pathSeparator)) {
            Path source = Path.of(jar);
            Files.copy(source, plugins.resolve(source.getFileName()));
        }
        String settings = Files.readString(Path.of(System.getProperty("vanish.live.settings")), StandardCharsets.UTF_8);
        for (Map.Entry<String, String> replacement : settingReplacements.entrySet()) {
            if (!settings.contains(replacement.getKey())) {
                throw new IllegalArgumentException("settings.yml has no line '" + replacement.getKey() + "'");
            }
            settings = settings.replace(replacement.getKey(), replacement.getValue());
        }
        Files.createDirectories(plugins.resolve("Vanish"));
        Files.writeString(plugins.resolve("Vanish").resolve("settings.yml"), settings, StandardCharsets.UTF_8);

        int port = freePort();
        Files.writeString(runDir.resolve("eula.txt"), "eula=true\n", StandardCharsets.UTF_8);
        Files.writeString(runDir.resolve("server.properties"), String.join("\n",
                "online-mode=false", "white-list=false", "enforce-whitelist=false", "server-port=" + port,
                "spawn-protection=0", "view-distance=4", "simulation-distance=4", "spawn-monsters=false", ""),
                StandardCharsets.UTF_8);
        List<String> opEntries = new ArrayList<>();
        for (String op : ops) {
            opEntries.add("{\"uuid\":\"" + TestClient.offlineUuid(op) + "\",\"name\":\"" + op
                    + "\",\"level\":4,\"bypassesPlayerLimit\":false}");
        }
        Files.writeString(runDir.resolve("ops.json"), "[" + String.join(",", opEntries) + "]", StandardCharsets.UTF_8);

        String java = ProcessHandle.current().info().command().orElse("java");
        Process process = new ProcessBuilder(java, "-Xmx1G", "-jar", System.getProperty("vanish.live.paperJar"), "--nogui")
                .directory(runDir.toFile())
                .redirectErrorStream(true)
                .start();
        LiveServer server = new LiveServer(process, port);
        server.awaitLog("Done (", START_TIMEOUT);
        return server;
    }

    int port() {
        return this.port;
    }

    void console(@NotNull String command) {
        try {
            this.console.write((command + "\n").getBytes(StandardCharsets.UTF_8));
            this.console.flush();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    boolean logged(@NotNull String text) {
        return this.log.stream().anyMatch(line -> line.contains(text));
    }

    void awaitLog(@NotNull String text, @NotNull Duration timeout) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (!logged(text)) {
            if (!this.process.isAlive()) {
                throw new IllegalStateException("The server stopped before logging '" + text + "'. Last lines:\n" + tail());
            }
            if (System.nanoTime() > deadline) {
                throw new IllegalStateException("Timed out waiting for '" + text + "'. Last lines:\n" + tail());
            }
            Await.pause(Duration.ofMillis(100));
        }
    }

    /** Lines that mention Vanish at WARN or ERROR, which a passing run must not have. */
    @NotNull List<String> vanishProblems() {
        return this.log.stream()
                .filter(line -> line.contains("WARN") || line.contains("ERROR"))
                .filter(line -> line.contains("Vanish") || line.contains("minecraftcitiesnetwork"))
                .toList();
    }

    private @NotNull String tail() {
        return String.join("\n", this.log.subList(Math.max(0, this.log.size() - 30), this.log.size()));
    }

    @Override
    public void close() throws InterruptedException {
        console("stop");
        if (!this.process.waitFor(60, TimeUnit.SECONDS)) {
            this.process.destroyForcibly();
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static void deleteRecursively(@NotNull Path path) throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        try (Stream<Path> files = Files.walk(path)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(file);
            }
        }
    }
}
```

- [ ] Run `./gradlew build`. Expect `BUILD SUCCESSFUL`: the module compiles, and its tests do not run.
- [ ] Commit: `Add the live-test module: real 26.3 server and clients`

---

## Task 6: Live tests

**Files:**
- Create: `live-tests/src/test/java/com/minecraftcitiesnetwork/vanish/live/VanishLiveTest.java`

Each test uses its own names, because vanish state persists in the database across the tests of a class. The `everTold` record is what turns "the client cannot see X" into "the server never sent X", which is what J1 and J2 require.

- [ ] Write the tests. They are written before the module's first run, but the engine and commands they test already exist, so they are expected to pass on their first run; each test is checked to fail once by breaking the behaviour it covers (last step).

```java
package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Spec section 11: V1, V2, J1, J2, and the commands, against a real server and real clients. */
class VanishLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(2);
    private static final List<String> STAFF = List.of("V1Alex", "V1Staff", "V2Alex", "J1Alex", "J2Alex", "C1Staff", "C2Staff",
            "C3Alex", "C4Staff", "C5Staff");

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(STAFF, Map.of());
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    private static TestClient join(String name) {
        return TestClient.connect(name, server.port());
    }

    @Test
    void v1VanishingHidesThePlayerFromOrdinaryPlayersButNotFromStaff() {
        try (TestClient alex = join("V1Alex"); TestClient staff = join("V1Staff"); TestClient pat = join("V1Pat")) {
            Await.until("Pat sees Alex", () -> pat.sees(alex));
            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            Await.until("Alex is told", () -> alex.received("You are now vanished."));
            Await.pause(SETTLE);
            Assertions.assertTrue(staff.sees(alex), "staff must still see a vanished player");
        }
    }

    @Test
    void v1ReappearingShowsThePlayerAgain() {
        try (TestClient alex = join("V2Alex"); TestClient pat = join("V2Pat")) {
            Await.until("Pat sees Alex", () -> pat.sees(alex));
            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            alex.command("vanish");
            Await.until("Pat sees Alex again", () -> pat.sees(alex));
            Await.until("Alex is told", () -> alex.received("You are visible again."));
        }
    }

    @Test
    void j1AVanishedPlayerWhoRejoinsIsNeverSentToOrdinaryPlayers() {
        try (TestClient pat = join("J1Pat")) {
            TestClient alex = join("J1Alex");
            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            alex.close();
            Await.pause(SETTLE);
            pat.forget(alex.id());
            try (TestClient rejoined = join("J1Alex")) {
                Await.pause(SETTLE);
                Assertions.assertFalse(pat.wasEverToldAbout(rejoined.id()), "Pat was sent a tab entry or entity for vanished Alex");
                Assertions.assertFalse(pat.received("multiplayer.player.joined J1Alex"), "Pat saw Alex's join message");
                Assertions.assertTrue(rejoined.received("You are still vanished."), "Alex is reminded on join");
            }
        }
    }

    @Test
    void j2AViewerWhoJoinsLaterIsNeverSentTheVanishedPlayer() {
        try (TestClient alex = join("J2Alex")) {
            alex.command("vanish");
            Await.until("Alex is told", () -> alex.received("You are now vanished."));
            try (TestClient pat = join("J2Pat")) {
                Await.pause(SETTLE);
                Assertions.assertFalse(pat.wasEverToldAbout(alex.id()), "a late viewer was sent the vanished player");
            }
        }
    }

    @Test
    void staffCanVanishAnotherPlayerAndAreTold() {
        try (TestClient staff = join("C1Staff"); TestClient pat = join("C1Pat"); TestClient lee = join("C1Lee")) {
            Await.until("Lee sees Pat", () -> lee.sees(pat));
            staff.command("vanish C1Pat");
            Await.until("staff is told", () -> staff.received("C1Pat is now vanished."));
            Await.until("Lee sees nothing of Pat", () -> lee.seesNothingOf(pat));
            Await.until("Pat is told who did it", () -> pat.received("C1Staff vanished you."));
        }
    }

    @Test
    void theSilentFlagParsesWithAndWithoutAPlayer() {
        try (TestClient staff = join("C2Staff"); TestClient pat = join("C2Pat")) {
            staff.command("vanish on -s");
            Await.until("staff vanishes silently", () -> staff.received("Silent: nobody else was told."));
            staff.command("vanish on C2Pat --silent");
            Await.until("Pat vanishes", () -> staff.received("C2Pat is now vanished."));
            Await.until("Pat is told it was silent", () -> pat.received("Silent: nobody else was told."));
        }
    }

    @Test
    void theConsoleCanVanishAnOfflinePlayerWhoThenJoinsVanished() {
        TestClient first = join("C3Alex");
        first.close();
        Await.pause(SETTLE);
        server.console("vanish on C3Alex");
        server.awaitLog("C3Alex is now vanished.", Await.TIMEOUT);
        try (TestClient pat = join("C3Pat"); TestClient alex = join("C3Alex")) {
            Await.pause(SETTLE);
            Assertions.assertFalse(pat.wasEverToldAbout(alex.id()), "the offline-vanished player was shown on join");
        }
    }

    @Test
    void ordinaryPlayersCannotVanish() {
        try (TestClient pat = join("C4Pat"); TestClient staff = join("C4Staff")) {
            Await.until("staff sees Pat", () -> staff.sees(pat));
            pat.command("vanish");
            Await.pause(SETTLE);
            Assertions.assertTrue(staff.sees(pat), "an ordinary player vanished");
            Assertions.assertFalse(pat.received("You are now vanished."));
        }
    }

    @Test
    void reloadAndListReply() {
        try (TestClient staff = join("C5Staff")) {
            staff.command("vanish reload");
            Await.until("reload replies", () -> staff.received("Reloaded in"));
            staff.command("vlist");
            Await.until("the list replies", () -> staff.received("Vanished players") || staff.received("Nobody is vanished."));
        }
    }
}
```

- [ ] Run `./gradlew :live-tests:liveTest`. Expect PASS, 9 tests, with no Vanish warnings or errors in the server log. The first run downloads Paper (about 50 MB).
- [ ] Prove the tests can fail: comment out the `this.steps.hide(viewer, target);` line in `VanishService.hideFromViewersWhoCannotSee`, rebuild, and run again. Expect V1, J1, J2, the staff-vanish and the console tests to fail. Restore the line and run again to PASS.
- [ ] Commit: `Add live tests: vanish, reappear, join, commands`

---

## Task 7: Spec, plan and CLAUDE.md

- [ ] In the spec, section 2's conventions table, change the tests row to `testing`, and add a sentence under "Live-server tests" in section 11: live tests use MCProtocolLib clients in the `live-tests` module, run with `./gradlew :live-tests:liveTest`, because plugwright's bots cannot speak 26.3 (the reasons in this plan). Remove the `test-companion` plan for J1, since the clients see packets directly; keep it for T1's Cloud test command.
- [ ] In the spec, section 9's keys table, add `internal-error` to `common`.
- [ ] In `CLAUDE.md`: add `live-tests` to the module table, add `./gradlew :live-tests:liveTest` to the build commands, and add to "Traps": Minecraft 26.3 turns the whitelist on by default, so a test server must turn it off; live tests wipe `plugins/Vanish` on every start; and a new vanish behaviour needs a live test that fails when the behaviour is removed.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Document live tests and commands`

---

## Self-check

| Spec requirement | Task |
|---|---|
| Every command form, alias and shortcut (section 4) | 4 |
| Permissions on every command, `--silent` and its permission (section 4) | 4 |
| Protection, hidden targets, offline targets (section 4) | 2, 3, 4 |
| List: order, hover, click, console plain text (section 4) | 3, 4 |
| Help: runnable commands and permissions (section 4) | 4 |
| Pickups and setlevel (section 4) | 2, 4 |
| Errors mapped to messages; command failures logged (section 4) | 4 |
| V1, V2, J1, J2 on a live server (section 11) | 6 |

Out of this plan: broadcasts, the action bar, protections, restrictions, spy tools, packet filters and tab completion (plan 4); modules (plan 5); L, T, R, S and M live tests (plan 6).
