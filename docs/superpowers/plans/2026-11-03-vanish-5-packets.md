# Vanish Plan 5: Packet filters

**Goal:** `PacketGate` and the packet filters of spec section 8, each proven on a live server by sending it the exact packet it exists to stop.
**Spec:** [docs/superpowers/specs/2026-11-01-vanish-paper-plugin-design.md](../specs/2026-11-01-vanish-paper-plugin-design.md), section 8.
**Builds on:** [plan 4](2026-11-03-vanish-4-features.md), merged to `main` as `208b274`.

## Series, revised again

| Plan | Scope |
|---|---|
| 1 to 4 | Done |
| **5. Packet filters** (this plan) | `PacketGate`, entity, player-info, suggestion, team, sound, particle and sleep-message filters, position snapshots, test companion |
| 6. Spy tools | Spectator marking, silent chests, double-shift switching, night vision |
| 7. Modules | The seven adapter jars |
| 8. Remaining live tests | Checks not covered earlier |

## What reading Paper's source changed

- **The filters are safety nets, as the spec says.** Paper already skips viewers who cannot see the source for server-wide broadcasts, block-break effects, latency updates and a sending player's sounds (`ServerLevel` and `PlayerList` patches check `canSee`). What gets through is what another plugin sends straight to a client. So each live test sends such a packet itself, through a test companion plugin, and checks the client never receives it while a visible control player's copy does arrive.
- **The sleep message needs both numbers corrected.** `setSleepingIgnored(true)` sets vanilla's `fauxSleeping`, so a vanished player counts as present and asleep. The message is "sleeping / needed". The filter subtracts the hidden players in the viewer's world from both when `set-sleeping-ignored` is on, and from "needed" only when it is off. This is exact for vanilla's default rule that everyone must sleep; with a lower `playersSleepingPercentage` the "needed" number can be off by the hidden players' share. Recorded under the spec's known limitations.
- **Filters read a position snapshot, never Bukkit.** The sound, particle and sleep filters need to know where hidden players are and which world a viewer is in. A `PlayerPositions` map, written on the main thread by move, teleport, join and world-change listeners, is what they read.
- **The suggestion packet filter honours the whitelist by remembering requests.** A client's suggestion request carries the typed text and a transaction ID; the server's answer carries only the ID. The filter records the text per request and looks it up when the answer goes out.

## Conventions

`code-style`, `implement`, `testing`, `threading` (every filter runs on a network thread).

## Changes made while building

None: every filter compiled against PacketEvents 2.14.0 as written, and the companion's constructors matched. Disabling each filter failed exactly its own live test.

## Baseline

`main` at `208b274`: 204 unit tests and 13 live tests, all passing.

---

## Task 1: PacketEvents and the companion module in the build

**Files:**
- Modify: `gradle/libs.versions.toml`, `buildSrc/src/main/kotlin/vanish-conventions.gradle.kts`, `platform/paper-plugin/build.gradle.kts`, `settings.gradle.kts`, `live-tests/build.gradle.kts`
- Create: `platform/test-companion/build.gradle.kts`, `platform/test-companion/src/main/resources/paper-plugin.yml`, `platform/test-companion/src/main/java/com/minecraftcitiesnetwork/vanish/companion/CompanionPlugin.java`

- [ ] Catalog: version `packetevents = "2.14.0"`; library `packetevents-spigot = { module = "com.github.retrooper:packetevents-spigot", version.ref = "packetevents" }`.
- [ ] Conventions: add the CodeMC repository after the Minecraft Cities Network one:

```kotlin
    maven {
        name = "codemc-releases"
        url = uri("https://repo.codemc.io/repository/maven-releases/")
    }
```

- [ ] `platform/paper-plugin/build.gradle.kts`: add `compileOnly(libs.packetevents.spigot)`. PacketEvents is a separate plugin on the server, so it is never shaded.
- [ ] `settings.gradle.kts`: add `include("platform:test-companion")`.
- [ ] `platform/test-companion/build.gradle.kts`:

```kotlin
plugins {
    java
    id("vanish-conventions")
}

// A test-only plugin the live tests install. Never shipped.
dependencies {
    compileOnly(libs.paper.api)
    compileOnly(libs.packetevents.spigot)
}

tasks.processResources {
    val projectVersion = version
    inputs.property("version", projectVersion)
    filesMatching("paper-plugin.yml") {
        expand("version" to projectVersion)
    }
}
```

- [ ] `platform/test-companion/src/main/resources/paper-plugin.yml`:

```yaml
name: VanishTestCompanion
version: "${version}"
main: com.minecraftcitiesnetwork.vanish.companion.CompanionPlugin
api-version: "26.3"
description: Test-only helpers for Vanish's live tests. Never install on a real server.
dependencies:
  server:
    packetevents: { load: BEFORE, required: true, join-classpath: true }
```

- [ ] `CompanionPlugin.java`, empty for now:

```java
package com.minecraftcitiesnetwork.vanish.companion;

import org.bukkit.plugin.java.JavaPlugin;

/** Test-only. Task 5 adds its command. */
public final class CompanionPlugin extends JavaPlugin {
}
```

- [ ] `live-tests/build.gradle.kts`: make `liveTest` depend on `":platform:test-companion:jar"`, and add the companion jar to `vanish.live.plugins`:

```kotlin
val companionJar = project(":platform:test-companion").layout.buildDirectory.file("libs/test-companion-${project.version}.jar")
```

and append `companionJar.get().asFile.absolutePath` to the `listOf(...)` passed as `vanish.live.plugins`.
- [ ] Run `./gradlew build`, then `./gradlew :live-tests:liveTest` to check the companion loads beside Vanish. Expect `BUILD SUCCESSFUL` and 13 live tests passing.
- [ ] Commit: `Add PacketEvents to the build and a test companion plugin`

---

## Task 2: Position snapshots and packet rules

**Files:**
- Create in `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/packet/`: `Position.java`, `PlayerPositions.java`, `PacketRules.java`, `SleepCount.java`
- Test: `core/src/test/java/.../core/packet/PlayerPositionsTest.java`, `.../packet/PacketRulesTest.java`, `.../packet/SleepCountTest.java`

**Interfaces:**
- `record Position(String world, double x, double y, double z)` with `double distanceSquared(Position other)` (`Double.POSITIVE_INFINITY` across worlds)
- `PlayerPositions`: `update(UUID, Position)`, `@Nullable Position of(UUID)`, `remove(UUID)`
- `static boolean PacketRules.nearAny(Position point, Collection<Position> others, double radiusSquared)`
- `static List<String> PacketRules.withoutHiddenNames(Collection<String> names, Set<String> hiddenLowerCaseNames)`
- `record SleepCount(int sleeping, int needed)`, `static SleepCount SleepCount.adjust(int sleeping, int needed, int hidden, boolean hiddenCountAsSleeping)`

- [ ] Write the failing tests.

`PlayerPositionsTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.packet;

import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PlayerPositionsTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void aPositionIsStoredReplacedAndRemoved() {
        PlayerPositions positions = new PlayerPositions();
        positions.update(ALEX, new Position("world", 1, 2, 3));
        positions.update(ALEX, new Position("world", 4, 5, 6));
        Assertions.assertEquals(new Position("world", 4, 5, 6), positions.of(ALEX));
        positions.remove(ALEX);
        Assertions.assertNull(positions.of(ALEX));
    }

    @Test
    void distanceIsInfiniteAcrossWorlds() {
        Assertions.assertEquals(Double.POSITIVE_INFINITY,
                new Position("world", 0, 0, 0).distanceSquared(new Position("world_nether", 0, 0, 0)));
        Assertions.assertEquals(3, new Position("world", 0, 0, 0).distanceSquared(new Position("world", 1, 1, 1)));
    }
}
```

`PacketRulesTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.packet;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PacketRulesTest {

    @Test
    void aPointWithinTheRadiusIsNear() {
        Position sound = new Position("world", 10, 64, 10);
        Assertions.assertTrue(PacketRules.nearAny(sound, List.of(new Position("world", 11, 64, 10)), 2));
        Assertions.assertFalse(PacketRules.nearAny(sound, List.of(new Position("world", 12, 64, 10)), 2));
    }

    @Test
    void anotherWorldIsNeverNear() {
        Position sound = new Position("world", 10, 64, 10);
        Assertions.assertFalse(PacketRules.nearAny(sound, List.of(new Position("world_nether", 10, 64, 10)), 2));
    }

    @Test
    void hiddenNamesAreRemovedIgnoringCase() {
        Assertions.assertEquals(List.of("Lee"), PacketRules.withoutHiddenNames(List.of("Alex", "Lee"), Set.of("alex")));
        Assertions.assertEquals(List.of("Alex", "Lee"), PacketRules.withoutHiddenNames(List.of("Alex", "Lee"), Set.of()));
    }
}
```

`SleepCountTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.packet;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SleepCountTest {

    @Test
    void hiddenSleepingIgnoredPlayersLeaveBothNumbers() {
        // One real sleeper and one vanished, sleeping-ignored player: vanilla shows 2/2.
        Assertions.assertEquals(new SleepCount(1, 1), SleepCount.adjust(2, 2, 1, true));
    }

    @Test
    void hiddenAwakePlayersLeaveOnlyTheNeededNumber() {
        Assertions.assertEquals(new SleepCount(1, 1), SleepCount.adjust(1, 2, 1, false));
    }

    @Test
    void numbersNeverDropBelowTheirFloor() {
        Assertions.assertEquals(new SleepCount(0, 1), SleepCount.adjust(1, 1, 3, true));
    }

    @Test
    void nobodyHiddenChangesNothing() {
        Assertions.assertEquals(new SleepCount(2, 3), SleepCount.adjust(2, 3, 0, true));
    }
}
```

- [ ] Run `./gradlew :core:test --tests "*.packet.*"`. Expect FAIL: the classes do not exist.
- [ ] Implement.

`Position.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.packet;

import org.jetbrains.annotations.NotNull;

/** A player's world and coordinates, as last seen on the main thread. */
public record Position(@NotNull String world, double x, double y, double z) {

    /** Squared distance, or {@link Double#POSITIVE_INFINITY} in another world. */
    public double distanceSquared(@NotNull Position other) {
        if (!this.world.equals(other.world)) {
            return Double.POSITIVE_INFINITY;
        }
        double dx = this.x - other.x;
        double dy = this.y - other.y;
        double dz = this.z - other.z;
        return dx * dx + dy * dy + dz * dz;
    }
}
```

`PlayerPositions.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.packet;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Where players are, for packet filters on network threads, which must not read Bukkit state. Written on
 * the main thread: every player's world on join and world change, and vanished players' positions on move.
 */
public final class PlayerPositions {

    private final Map<UUID, Position> positions = new ConcurrentHashMap<>();

    public void update(@NotNull UUID player, @NotNull Position position) {
        this.positions.put(player, position);
    }

    public @Nullable Position of(@NotNull UUID player) {
        return this.positions.get(player);
    }

    public void remove(@NotNull UUID player) {
        this.positions.remove(player);
    }
}
```

`PacketRules.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.packet;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/** Pure checks the packet filters share. */
public final class PacketRules {

    private PacketRules() {
    }

    public static boolean nearAny(@NotNull Position point, @NotNull Collection<Position> others, double radiusSquared) {
        for (Position other : others) {
            if (point.distanceSquared(other) <= radiusSquared) {
                return true;
            }
        }
        return false;
    }

    public static @NotNull List<String> withoutHiddenNames(@NotNull Collection<String> names,
                                                           @NotNull Set<String> hiddenLowerCaseNames) {
        return names.stream().filter(name -> !hiddenLowerCaseNames.contains(name.toLowerCase(Locale.ROOT))).toList();
    }
}
```

`SleepCount.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.packet;

import org.jetbrains.annotations.NotNull;

/**
 * The numbers in vanilla's "sleeping / needed" message, with hidden players taken out. A sleeping-ignored
 * player counts as asleep in vanilla, so with {@code hiddenCountAsSleeping} they leave both numbers.
 * Exact when everyone must sleep (vanilla's default); approximate for a lower sleep percentage.
 */
public record SleepCount(int sleeping, int needed) {

    public static @NotNull SleepCount adjust(int sleeping, int needed, int hidden, boolean hiddenCountAsSleeping) {
        int adjustedSleeping = hiddenCountAsSleeping ? Math.max(0, sleeping - hidden) : sleeping;
        return new SleepCount(adjustedSleeping, Math.max(1, needed - hidden));
    }
}
```

- [ ] Run the same command and expect PASS, 9 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add position snapshots and packet rules`

---

## Task 3: The packet filters

Server-only glue: they read PacketEvents wrappers on network threads and call the rules from Task 2, `SuggestionNameFilter` and `VisibilityRegistry`. Their behaviour is proven on a live server in Task 5. Report as not covered by unit tests.

**Files:** create in `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/packet/`:
- `PacketFilter.java`, `PacketGate.java`, `EntityPacketFilter.java`, `PlayerInfoFilter.java`, `SuggestionPacketFilter.java`, `TeamPacketFilter.java`, `SoundFilter.java`, `HiddenPositions.java`, `ParticleFilter.java`, `SleepMessageFilter.java`, `PositionListener.java`, `Packets.java`

**Interfaces:**
- `interface PacketFilter`: `boolean handles(PacketTypeCommon type)`, `void apply(PacketSendEvent event, UUID viewer)`
- `static PacketListenerCommon Packets.register(VanishPlugin plugin)`; `onDisable` unregisters the returned listener
- `VanishPlugin` gains a `PlayerPositions positions` field and `positions()` accessor

- [ ] Implement `PacketFilter.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** One leak channel. Runs on a network thread, so it reads only thread-safe Vanish state, never Bukkit. */
public interface PacketFilter {

    boolean handles(@NotNull PacketTypeCommon type);

    void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer);
}
```

- [ ] Implement `PacketGate.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;

/**
 * Vanish's one PacketEvents listener. When nobody is hidden it returns at once. A filter that throws lets
 * the packet through: the server keeps working, and the first error per filter is logged.
 */
public final class PacketGate implements PacketListener {

    private final VisibilityRegistry registry;
    private final List<PacketFilter> filters;
    private final SuggestionPacketFilter suggestions;
    private final Logger logger;
    private final Map<Class<?>, Boolean> errorLogged = new ConcurrentHashMap<>();

    public PacketGate(@NotNull VisibilityRegistry registry, @NotNull List<PacketFilter> filters,
                      @NotNull SuggestionPacketFilter suggestions, @NotNull Logger logger) {
        this.registry = registry;
        this.filters = List.copyOf(filters);
        this.suggestions = suggestions;
        this.logger = logger;
    }

    @Override
    public void onPacketSend(@NotNull PacketSendEvent event) {
        if (this.registry.nobodyHidden()) {
            return;
        }
        UUID viewer = event.getUser().getUUID();
        if (viewer == null) {
            return;
        }
        for (PacketFilter filter : this.filters) {
            if (event.isCancelled()) {
                return;
            }
            if (!filter.handles(event.getPacketType())) {
                continue;
            }
            try {
                filter.apply(event, viewer);
            } catch (RuntimeException ex) {
                if (this.errorLogged.putIfAbsent(filter.getClass(), Boolean.TRUE) == null) {
                    this.logger.log(Level.SEVERE, filter.getClass().getSimpleName()
                            + " failed; the packet was sent unfiltered. Further errors from it are not logged.", ex);
                }
            }
        }
    }

    @Override
    public void onPacketReceive(@NotNull PacketReceiveEvent event) {
        this.suggestions.recordRequest(event);
    }
}
```

- [ ] Implement `EntityPacketFilter.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerAttachEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockBreakAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCollectItem;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDamageEvent;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityPositionSync;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMoveAndRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityStatus;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityVelocity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerHurtAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerRemoveEntityEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateAttributes;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Drops packets about a hidden player's entity. Destroy packets are never touched (spec section 5). */
public final class EntityPacketFilter implements PacketFilter {

    private static final Set<PacketTypeCommon> TYPES = Set.of(
            PacketType.Play.Server.SPAWN_ENTITY, PacketType.Play.Server.ENTITY_EQUIPMENT,
            PacketType.Play.Server.ENTITY_ANIMATION, PacketType.Play.Server.ATTACH_ENTITY,
            PacketType.Play.Server.SET_PASSENGERS, PacketType.Play.Server.COLLECT_ITEM,
            PacketType.Play.Server.BLOCK_BREAK_ANIMATION, PacketType.Play.Server.ENTITY_RELATIVE_MOVE,
            PacketType.Play.Server.ENTITY_RELATIVE_MOVE_AND_ROTATION, PacketType.Play.Server.ENTITY_ROTATION,
            PacketType.Play.Server.ENTITY_TELEPORT, PacketType.Play.Server.ENTITY_POSITION_SYNC,
            PacketType.Play.Server.ENTITY_STATUS, PacketType.Play.Server.ENTITY_EFFECT,
            PacketType.Play.Server.REMOVE_ENTITY_EFFECT, PacketType.Play.Server.ENTITY_VELOCITY,
            PacketType.Play.Server.ENTITY_HEAD_LOOK, PacketType.Play.Server.ENTITY_METADATA,
            PacketType.Play.Server.UPDATE_ATTRIBUTES, PacketType.Play.Server.HURT_ANIMATION,
            PacketType.Play.Server.DAMAGE_EVENT);

    private final VisibilityRegistry registry;

    public EntityPacketFilter(@NotNull VisibilityRegistry registry) {
        this.registry = registry;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return TYPES.contains(type);
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Server.SET_PASSENGERS) {
            applyToPassengers(event, viewer);
            return;
        }
        for (int entityId : entityIds(event, type)) {
            if (hidden(viewer, entityId)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private void applyToPassengers(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        WrapperPlayServerSetPassengers packet = new WrapperPlayServerSetPassengers(event);
        if (hidden(viewer, packet.getEntityId())) {
            event.setCancelled(true);
            return;
        }
        int[] passengers = packet.getPassengers();
        int[] visible = Arrays.stream(passengers).filter(id -> !hidden(viewer, id)).toArray();
        if (visible.length != passengers.length) {
            packet.setPassengers(visible);
            event.markForReEncode(true);
        }
    }

    private boolean hidden(@NotNull UUID viewer, int entityId) {
        UUID player = this.registry.playerForEntity(entityId);
        return player != null && this.registry.isHidden(viewer, player);
    }

    private static int @NotNull [] entityIds(@NotNull PacketSendEvent event, @NotNull PacketTypeCommon type) {
        if (type == PacketType.Play.Server.ATTACH_ENTITY) {
            WrapperPlayServerAttachEntity packet = new WrapperPlayServerAttachEntity(event);
            return new int[] {packet.getAttachedId(), packet.getHoldingId()};
        }
        if (type == PacketType.Play.Server.COLLECT_ITEM) {
            return new int[] {new WrapperPlayServerCollectItem(event).getCollectorEntityId()};
        }
        return new int[] {singleEntityId(event, type)};
    }

    private static int singleEntityId(@NotNull PacketSendEvent event, @NotNull PacketTypeCommon type) {
        if (type == PacketType.Play.Server.SPAWN_ENTITY) {
            return new WrapperPlayServerSpawnEntity(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_EQUIPMENT) {
            return new WrapperPlayServerEntityEquipment(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_ANIMATION) {
            return new WrapperPlayServerEntityAnimation(event).getEntityId();
        } else if (type == PacketType.Play.Server.BLOCK_BREAK_ANIMATION) {
            return new WrapperPlayServerBlockBreakAnimation(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_RELATIVE_MOVE) {
            return new WrapperPlayServerEntityRelativeMove(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_RELATIVE_MOVE_AND_ROTATION) {
            return new WrapperPlayServerEntityRelativeMoveAndRotation(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_ROTATION) {
            return new WrapperPlayServerEntityRotation(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_TELEPORT) {
            return new WrapperPlayServerEntityTeleport(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_POSITION_SYNC) {
            return new WrapperPlayServerEntityPositionSync(event).getId();
        } else if (type == PacketType.Play.Server.ENTITY_STATUS) {
            return new WrapperPlayServerEntityStatus(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_EFFECT) {
            return new WrapperPlayServerEntityEffect(event).getEntityId();
        } else if (type == PacketType.Play.Server.REMOVE_ENTITY_EFFECT) {
            return new WrapperPlayServerRemoveEntityEffect(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_VELOCITY) {
            return new WrapperPlayServerEntityVelocity(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_HEAD_LOOK) {
            return new WrapperPlayServerEntityHeadLook(event).getEntityId();
        } else if (type == PacketType.Play.Server.ENTITY_METADATA) {
            return new WrapperPlayServerEntityMetadata(event).getEntityId();
        } else if (type == PacketType.Play.Server.UPDATE_ATTRIBUTES) {
            return new WrapperPlayServerUpdateAttributes(event).getEntityId();
        } else if (type == PacketType.Play.Server.HURT_ANIMATION) {
            return new WrapperPlayServerHurtAnimation(event).getEntityId();
        }
        return new WrapperPlayServerDamageEvent(event).getEntityId();
    }
}
```

Each wrapper's ID accessor is confirmed against PacketEvents 2.14.0 when building; a different name (for example `getId()` on position sync) is fixed there and recorded.

- [ ] Implement `PlayerInfoFilter.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Removes hidden players' entries from tab-list updates. Removal packets are never touched. */
public final class PlayerInfoFilter implements PacketFilter {

    private final VisibilityRegistry registry;

    public PlayerInfoFilter(@NotNull VisibilityRegistry registry) {
        this.registry = registry;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.PLAYER_INFO_UPDATE;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        WrapperPlayServerPlayerInfoUpdate packet = new WrapperPlayServerPlayerInfoUpdate(event);
        List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> entries = packet.getEntries();
        List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> visible = entries.stream()
                .filter(entry -> !this.registry.isHidden(viewer, entry.getProfileId()))
                .toList();
        if (visible.size() == entries.size()) {
            return;
        }
        if (visible.isEmpty()) {
            event.setCancelled(true);
            return;
        }
        packet.setEntries(visible);
        event.markForReEncode(true);
    }
}
```

- [ ] Implement `SuggestionPacketFilter.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientTabComplete;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTabComplete;
import com.minecraftcitiesnetwork.vanish.core.suggestion.SuggestionNameFilter;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

/**
 * The backstop for suggestion packets sent around Paper's event. It remembers each request's text by
 * transaction ID, so the whitelist applies as it does in the event filter.
 */
public final class SuggestionPacketFilter implements PacketFilter {

    private final VisibilityRegistry registry;
    private final AtomicReference<VanishSettings> settings;
    private final Map<UUID, Map<Integer, String>> requests = new ConcurrentHashMap<>();

    public SuggestionPacketFilter(@NotNull VisibilityRegistry registry, @NotNull AtomicReference<VanishSettings> settings) {
        this.registry = registry;
        this.settings = settings;
    }

    void recordRequest(@NotNull PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.TAB_COMPLETE) {
            return;
        }
        UUID player = event.getUser().getUUID();
        if (player == null) {
            return;
        }
        WrapperPlayClientTabComplete request = new WrapperPlayClientTabComplete(event);
        request.getTransactionId().ifPresent(id ->
                this.requests.computeIfAbsent(player, key -> new ConcurrentHashMap<>()).put(id, request.getText()));
    }

    void forget(@NotNull UUID player) {
        this.requests.remove(player);
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.TAB_COMPLETE;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        Set<String> hidden = this.registry.hiddenNamesFor(viewer);
        if (hidden.isEmpty()) {
            return;
        }
        WrapperPlayServerTabComplete packet = new WrapperPlayServerTabComplete(event);
        Map<Integer, String> pending = this.requests.get(viewer);
        String buffer = packet.getTransactionId().map(id -> pending == null ? null : pending.remove(id)).orElse(null);
        if (buffer != null && this.settings.get().compatibility().whitelist().matches(buffer)) {
            return;
        }
        List<WrapperPlayServerTabComplete.CommandMatch> matches = packet.getCommandMatches();
        List<WrapperPlayServerTabComplete.CommandMatch> kept = matches.stream()
                .filter(match -> !SuggestionNameFilter.mentionsHiddenName(match.getText(), hidden)
                        && !SuggestionNameFilter.mentionsHiddenName(plain(match.getTooltip()), hidden))
                .toList();
        if (kept.size() != matches.size()) {
            packet.setCommandMatches(kept);
            event.markForReEncode(true);
        }
    }

    private static @NotNull String plain(@NotNull Optional<Component> tooltip) {
        return tooltip.map(component -> PlainTextComponentSerializer.plainText().serialize(component)).orElse("");
    }
}
```

- [ ] Implement `TeamPacketFilter.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.minecraftcitiesnetwork.vanish.core.packet.PacketRules;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Removes hidden names from team packets, so team membership cannot reveal a vanished player. */
public final class TeamPacketFilter implements PacketFilter {

    private static final Set<WrapperPlayServerTeams.TeamMode> MODES = Set.of(WrapperPlayServerTeams.TeamMode.CREATE,
            WrapperPlayServerTeams.TeamMode.ADD_ENTITIES, WrapperPlayServerTeams.TeamMode.REMOVE_ENTITIES);

    private final VisibilityRegistry registry;

    public TeamPacketFilter(@NotNull VisibilityRegistry registry) {
        this.registry = registry;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.TEAMS;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        Set<String> hidden = this.registry.hiddenNamesFor(viewer);
        if (hidden.isEmpty()) {
            return;
        }
        WrapperPlayServerTeams packet = new WrapperPlayServerTeams(event);
        if (!MODES.contains(packet.getTeamMode())) {
            return;
        }
        Collection<String> players = packet.getPlayers();
        List<String> visible = PacketRules.withoutHiddenNames(players, hidden);
        if (visible.size() != players.size()) {
            packet.setPlayers(visible);
            event.markForReEncode(true);
        }
    }
}
```

- [ ] Implement `SoundFilter.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.sound.SoundCategory;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntitySoundEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSoundEffect;
import com.minecraftcitiesnetwork.vanish.core.packet.PacketRules;
import com.minecraftcitiesnetwork.vanish.core.packet.PlayerPositions;
import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Drops player sounds next to a hidden player, and sounds keyed to a hidden player's entity. */
public final class SoundFilter implements PacketFilter {

    private static final double RADIUS_SQUARED = 2;

    private final VisibilityRegistry registry;
    private final PlayerPositions positions;

    public SoundFilter(@NotNull VisibilityRegistry registry, @NotNull PlayerPositions positions) {
        this.registry = registry;
        this.positions = positions;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.SOUND_EFFECT || type == PacketType.Play.Server.ENTITY_SOUND_EFFECT;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_SOUND_EFFECT) {
            UUID source = this.registry.playerForEntity(new WrapperPlayServerEntitySoundEffect(event).getEntityId());
            if (source != null && this.registry.isHidden(viewer, source)) {
                event.setCancelled(true);
            }
            return;
        }
        WrapperPlayServerSoundEffect packet = new WrapperPlayServerSoundEffect(event);
        Position viewerPosition = this.positions.of(viewer);
        if (packet.getSoundCategory() != SoundCategory.PLAYER || viewerPosition == null) {
            return;
        }
        Vector3d at = packet.getPosition();
        Position sound = new Position(viewerPosition.world(), at.getX(), at.getY(), at.getZ());
        if (PacketRules.nearAny(sound, HiddenPositions.of(this.registry, this.positions, viewer), RADIUS_SQUARED)) {
            event.setCancelled(true);
        }
    }
}
```

- [ ] Implement `HiddenPositions.java` in the same package, shared by the sound, particle and sleep filters:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.minecraftcitiesnetwork.vanish.core.packet.PlayerPositions;
import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** The last known positions of the players hidden from one viewer. */
final class HiddenPositions {

    private HiddenPositions() {
    }

    static @NotNull List<Position> of(@NotNull VisibilityRegistry registry, @NotNull PlayerPositions positions,
                                      @NotNull UUID viewer) {
        List<Position> hidden = new ArrayList<>();
        for (UUID target : registry.hiddenFrom(viewer)) {
            Position position = positions.of(target);
            if (position != null) {
                hidden.add(position);
            }
        }
        return hidden;
    }
}
```

- [ ] Implement `ParticleFilter.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleType;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerParticle;
import com.minecraftcitiesnetwork.vanish.core.packet.PacketRules;
import com.minecraftcitiesnetwork.vanish.core.packet.PlayerPositions;
import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Drops block and falling-dust particles next to a hidden player: the dust of their footsteps or digging. */
public final class ParticleFilter implements PacketFilter {

    private static final double RADIUS_SQUARED = 3;

    private final VisibilityRegistry registry;
    private final PlayerPositions positions;

    public ParticleFilter(@NotNull VisibilityRegistry registry, @NotNull PlayerPositions positions) {
        this.registry = registry;
        this.positions = positions;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.PARTICLE;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        WrapperPlayServerParticle packet = new WrapperPlayServerParticle(event);
        ParticleType<?> type = packet.getParticle().getType();
        Position viewerPosition = this.positions.of(viewer);
        if ((type != ParticleTypes.BLOCK && type != ParticleTypes.FALLING_DUST) || viewerPosition == null) {
            return;
        }
        Vector3d at = packet.getPosition();
        Position particle = new Position(viewerPosition.world(), at.getX(), at.getY(), at.getZ());
        if (PacketRules.nearAny(particle, HiddenPositions.of(this.registry, this.positions, viewer), RADIUS_SQUARED)) {
            event.setCancelled(true);
        }
    }
}
```

- [ ] Implement `SleepMessageFilter.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import com.minecraftcitiesnetwork.vanish.core.packet.PlayerPositions;
import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import com.minecraftcitiesnetwork.vanish.core.packet.SleepCount;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import org.jetbrains.annotations.NotNull;

/** Takes players hidden from the viewer out of vanilla's "sleeping / needed" message. */
public final class SleepMessageFilter implements PacketFilter {

    private static final String KEY = "sleep.players_sleeping";

    private final VisibilityRegistry registry;
    private final PlayerPositions positions;
    private final AtomicReference<VanishSettings> settings;

    public SleepMessageFilter(@NotNull VisibilityRegistry registry, @NotNull PlayerPositions positions,
                              @NotNull AtomicReference<VanishSettings> settings) {
        this.registry = registry;
        this.positions = positions;
        this.settings = settings;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.SYSTEM_CHAT_MESSAGE;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        WrapperPlayServerSystemChatMessage packet = new WrapperPlayServerSystemChatMessage(event);
        if (!(packet.getMessage() instanceof TranslatableComponent message) || !KEY.equals(message.key())
                || message.arguments().size() != 2) {
            return;
        }
        Position viewerPosition = this.positions.of(viewer);
        if (viewerPosition == null) {
            return;
        }
        int hidden = (int) HiddenPositions.of(this.registry, this.positions, viewer).stream()
                .filter(position -> position.world().equals(viewerPosition.world()))
                .count();
        OptionalInt sleeping = number(message.arguments().get(0));
        OptionalInt needed = number(message.arguments().get(1));
        if (hidden == 0 || sleeping.isEmpty() || needed.isEmpty()) {
            return;
        }
        SleepCount adjusted = SleepCount.adjust(sleeping.getAsInt(), needed.getAsInt(), hidden,
                this.settings.get().invisibility().setSleepingIgnored());
        packet.setMessage(message.arguments(List.of(TranslationArgument.numeric(adjusted.sleeping()),
                TranslationArgument.numeric(adjusted.needed()))));
        event.markForReEncode(true);
    }

    private static @NotNull OptionalInt number(@NotNull TranslationArgument argument) {
        if (argument.value() instanceof Number number) {
            return OptionalInt.of(number.intValue());
        }
        Component component = argument.asComponent();
        if (component instanceof TextComponent text) {
            try {
                return OptionalInt.of(Integer.parseInt(text.content().strip()));
            } catch (NumberFormatException ex) {
                return OptionalInt.empty();
            }
        }
        return OptionalInt.empty();
    }
}
```

- [ ] Implement `PositionListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.core.packet.PlayerPositions;
import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

/** Keeps {@link PlayerPositions} current: every player's world, and vanished players' coordinates as they move. */
public final class PositionListener implements Listener {

    private final PlayerPositions positions;
    private final VanishedPlayers vanished;
    private final SuggestionPacketFilter suggestions;

    public PositionListener(@NotNull PlayerPositions positions, @NotNull VanishedPlayers vanished,
                            @NotNull SuggestionPacketFilter suggestions) {
        this.positions = positions;
        this.vanished = vanished;
        this.suggestions = suggestions;
    }

    public static @NotNull Position of(@NotNull Location location) {
        return new Position(location.getWorld().getName(), location.getX(), location.getY(), location.getZ());
    }

    public void record(@NotNull Player player) {
        this.positions.update(player.getUniqueId(), of(player.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        record(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(@NotNull PlayerMoveEvent event) {
        if (this.vanished.isVanished(event.getPlayer().getUniqueId()) && event.hasChangedPosition()) {
            this.positions.update(event.getPlayer().getUniqueId(), of(event.getTo()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(@NotNull PlayerTeleportEvent event) {
        this.positions.update(event.getPlayer().getUniqueId(), of(event.getTo()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(@NotNull PlayerChangedWorldEvent event) {
        record(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(@NotNull PlayerRespawnEvent event) {
        this.positions.update(event.getPlayer().getUniqueId(), of(event.getRespawnLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVanish(@NotNull PostPlayerHideEvent event) {
        record(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        this.positions.remove(event.getPlayer().getUniqueId());
        this.suggestions.forget(event.getPlayer().getUniqueId());
    }
}
```

- [ ] Implement `Packets.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.util.List;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Registers the position listener and the one PacketEvents listener. */
public final class Packets {

    private Packets() {
    }

    /** @return the PacketEvents listener, for {@code onDisable} to unregister */
    public static @NotNull PacketListenerCommon register(@NotNull VanishPlugin plugin) {
        SuggestionPacketFilter suggestions = new SuggestionPacketFilter(plugin.registry(), plugin.settings());
        PositionListener positionListener = new PositionListener(plugin.positions(), plugin.vanishedPlayers(), suggestions);
        plugin.getServer().getPluginManager().registerEvents(positionListener, plugin);
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            positionListener.record(player);
        }
        PacketGate gate = new PacketGate(plugin.registry(), List.of(
                new EntityPacketFilter(plugin.registry()),
                new PlayerInfoFilter(plugin.registry()),
                suggestions,
                new TeamPacketFilter(plugin.registry()),
                new SoundFilter(plugin.registry(), plugin.positions()),
                new ParticleFilter(plugin.registry(), plugin.positions()),
                new SleepMessageFilter(plugin.registry(), plugin.positions(), plugin.settings())),
                suggestions, plugin.getLogger());
        return PacketEvents.getAPI().getEventManager().registerListener(gate, PacketListenerPriority.HIGH);
    }
}
```

- [ ] In `VanishPlugin`: add `private final PlayerPositions positions = new PlayerPositions();` with a `positions()` accessor, and `private @Nullable PacketListenerCommon packetListener;`. In `onEnable`, after `Features.register(this);`, add `this.packetListener = Packets.register(this);`. At the start of `onDisable`, before the services are unregistered, add:

```java
        if (this.packetListener != null) {
            PacketEvents.getAPI().getEventManager().unregisterListener(this.packetListener);
        }
```

with imports for `PacketEvents`, `PacketListenerCommon`, `PlayerPositions` and `Packets`.
- [ ] Run `./gradlew build`. Fix any PacketEvents accessor whose name differs from this plan against the 2.14.0 sources, and record each fix under "Changes made while building". Expect `BUILD SUCCESSFUL` with no warnings.
- [ ] Commit: `Add PacketGate and the packet filters`

---

## Task 4: The test companion's leak command

**Files:**
- Modify: `platform/test-companion/src/main/java/com/minecraftcitiesnetwork/vanish/companion/CompanionPlugin.java`
- Create: `platform/test-companion/src/main/java/com/minecraftcitiesnetwork/vanish/companion/LeakCommand.java`

`/vtest <kind> <viewer> <target> [numbers]` sends `viewer` one crafted packet about `target`, through PacketEvents' normal (not silent) send, so Vanish's filters see it. It logs `vtest sent <kind> <target> <entityId>` so a test can read the target's entity ID. Kinds: `move`, `info`, `team`, `sound`, `particle`, `suggest`, and `sleep <sleeping> <needed>` (the target is ignored).

- [ ] Implement `LeakCommand.java`:

```java
package com.minecraftcitiesnetwork.vanish.companion;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.particle.Particle;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleBlockStateData;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleTypes;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.sound.SoundCategory;
import com.github.retrooper.packetevents.protocol.sound.Sounds;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerParticle;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSoundEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTabComplete;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.EnumSet;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Sends one crafted packet the way a careless plugin would, for Vanish's live tests. */
@SuppressWarnings("UnstableApiUsage")
final class LeakCommand implements BasicCommand {

    private final Plugin plugin;

    LeakCommand(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(@NotNull CommandSourceStack source, @NotNull String @NotNull [] args) {
        Player viewer = args.length > 1 ? this.plugin.getServer().getPlayerExact(args[1]) : null;
        Player target = args.length > 2 ? this.plugin.getServer().getPlayerExact(args[2]) : null;
        if (viewer == null || (target == null && !args[0].equals("sleep"))) {
            source.getSender().sendMessage("usage: /vtest <kind> <viewer> <target> [sleeping needed]");
            return;
        }
        PacketWrapper<?> packet = switch (args[0]) {
            case "move" -> new WrapperPlayServerEntityRelativeMove(target.getEntityId(), 0, 0.1, 0, true);
            case "info" -> info(target);
            case "team" -> new WrapperPlayServerTeams("vtest", WrapperPlayServerTeams.TeamMode.ADD_ENTITIES,
                    (WrapperPlayServerTeams.ScoreBoardTeamInfo) null, List.of(target.getName()));
            case "sound" -> sound(target.getLocation());
            case "particle" -> particle(target.getLocation());
            case "suggest" -> new WrapperPlayServerTabComplete(999, new WrapperPlayServerTabComplete.CommandRange(0, 0),
                    List.of(new WrapperPlayServerTabComplete.CommandMatch(target.getName(), null)));
            case "sleep" -> new WrapperPlayServerSystemChatMessage(true, Component.translatable("sleep.players_sleeping",
                    Component.text(args[3]), Component.text(args[4])));
            default -> null;
        };
        if (packet == null) {
            source.getSender().sendMessage("unknown kind " + args[0]);
            return;
        }
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, packet);
        this.plugin.getLogger().info("vtest sent " + args[0] + " " + (target == null ? "-" : target.getName() + " "
                + target.getEntityId()));
    }

    private static @NotNull PacketWrapper<?> info(@NotNull Player target) {
        WrapperPlayServerPlayerInfoUpdate.PlayerInfo entry =
                new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(new UserProfile(target.getUniqueId(), target.getName()));
        entry.setListed(true);
        return new WrapperPlayServerPlayerInfoUpdate(EnumSet.of(WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER,
                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED), entry);
    }

    private static @NotNull PacketWrapper<?> sound(@NotNull Location at) {
        WrapperPlayServerSoundEffect packet = new WrapperPlayServerSoundEffect(Sounds.ENTITY_PLAYER_HURT, SoundCategory.PLAYER,
                new Vector3i(at.getBlockX() * 8, at.getBlockY() * 8, at.getBlockZ() * 8), 1, 1);
        packet.setPosition(new Vector3d(at.getX(), at.getY(), at.getZ()));
        return packet;
    }

    private static @NotNull PacketWrapper<?> particle(@NotNull Location at) {
        return new WrapperPlayServerParticle(new Particle<>(ParticleTypes.BLOCK,
                new ParticleBlockStateData(WrappedBlockState.getDefaultState(StateTypes.STONE))), false,
                new Vector3d(at.getX(), at.getY(), at.getZ()), new Vector3f(0, 0, 0), 0, 1);
    }
}
```

- [ ] Rewrite `CompanionPlugin.java`:

```java
package com.minecraftcitiesnetwork.vanish.companion;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

/** Test-only helpers for Vanish's live tests. Never install on a real server. */
public final class CompanionPlugin extends JavaPlugin {

    @Override
    @SuppressWarnings("UnstableApiUsage")
    public void onEnable() {
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                event -> event.registrar().register("vtest", "Vanish live-test helpers", new LeakCommand(this)));
    }
}
```

- [ ] Run `./gradlew build`. Fix any PacketEvents constructor that differs from this plan against the 2.14.0 sources, recording each fix.
- [ ] Commit: `Add the test companion's leak command`

---

## Task 5: Live tests for every filter

**Files:**
- Modify: `live-tests/src/test/java/com/minecraftcitiesnetwork/vanish/live/TestClient.java`
- Modify: `live-tests/src/test/java/com/minecraftcitiesnetwork/vanish/live/LiveServer.java` (add `lastLogged(String prefix)`)
- Create: `live-tests/src/test/java/com/minecraftcitiesnetwork/vanish/live/PacketLiveTest.java`

**Each test has a control.** The same packet about a visible player must arrive, which proves the companion sent it and the client recorded it. Only then does the missing copy about the vanished player prove the filter.

- [ ] Extend `TestClient` to record, with a case each in `receive`:
  - `ClientboundMoveEntityPosPacket`: entity IDs into a `Set<Integer> movedEntities`, read through `movedEntity(int)`
  - `ClientboundSetPlayerTeamPacket`: every name in `getPlayers()` into a `Set<String> teamMembers`, read through `toldOfTeamMember(String)`
  - `ClientboundSoundPacket` with category `PLAYER`: a count, read through `playerSounds()`
  - `ClientboundLevelParticlesPacket`: a count, read through `particles()`
  - `ClientboundCommandSuggestionsPacket`: every match into a `Set<String> anySuggestion`, read through `wasEverSuggested(String)`; the existing pending-request handling stays
  - `ClientboundAddEntityPacket` for players: also record `Map<UUID, Integer> entityIdOf`, read through `entityIdOf(TestClient)`

  Overlay system chat is already recorded by `chat`, so the sleep message is read with `received(...)`.
- [ ] Add to `LiveServer`:

```java
    /** The most recent log line containing {@code text}, or an empty string. */
    @NotNull String lastLogged(@NotNull String text) {
        for (int index = this.log.size() - 1; index >= 0; index--) {
            if (this.log.get(index).contains(text)) {
                return this.log.get(index);
            }
        }
        return "";
    }
```

- [ ] Write `PacketLiveTest.java`:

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

/**
 * Spec section 8 and test L1. The companion sends each packet straight to a client, around Paper's own
 * visibility checks, as another plugin might. A visible player's copy must arrive; a vanished player's must not.
 */
class PacketLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(1);

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of("L1Alex", "L2Alex", "L3Alex", "L4Alex", "L5Alex", "L6Alex", "L7Alex"), Map.of());
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    /** Pat watches; Alex vanishes; Lee stays visible as the control. */
    private record Scene(TestClient alex, TestClient pat, TestClient lee) implements AutoCloseable {

        static Scene start(String prefix) {
            TestClient alex = TestClient.connect(prefix + "Alex", server.port());
            TestClient pat = TestClient.connect(prefix + "Pat", server.port());
            TestClient lee = TestClient.connect(prefix + "Lee", server.port());
            Await.until("Pat sees Lee", () -> pat.sees(lee));
            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            return new Scene(alex, pat, lee);
        }

        void leak(String kind, TestClient target) {
            server.console("vtest " + kind + " " + this.pat.name() + " " + target.name());
            server.awaitLog("vtest sent " + kind + " " + target.name(), Await.TIMEOUT);
            Await.pause(SETTLE);
        }

        @Override
        public void close() {
            this.alex.close();
            this.pat.close();
            this.lee.close();
        }
    }

    @Test
    void entityPacketsAboutAHiddenPlayerAreDropped() {
        try (Scene scene = Scene.start("L1")) {
            scene.leak("move", scene.lee());
            Await.until("the control move arrives", () -> scene.pat().movedEntity(scene.pat().entityIdOf(scene.lee())));
            scene.leak("move", scene.alex());
            String sent = server.lastLogged("vtest sent move L1Alex");
            int alexEntity = Integer.parseInt(sent.substring(sent.lastIndexOf(' ') + 1));
            Assertions.assertFalse(scene.pat().movedEntity(alexEntity), "a move for the vanished player arrived");
        }
    }

    @Test
    void tabEntriesForAHiddenPlayerAreDropped() {
        try (Scene scene = Scene.start("L2")) {
            scene.pat().forget(scene.lee().id());
            scene.leak("info", scene.lee());
            Await.until("the control entry arrives", () -> scene.pat().wasEverToldAbout(scene.lee().id()));
            scene.pat().forget(scene.alex().id());
            scene.leak("info", scene.alex());
            Assertions.assertFalse(scene.pat().wasEverToldAbout(scene.alex().id()), "a tab entry for the vanished player arrived");
        }
    }

    @Test
    void hiddenNamesAreRemovedFromTeamPackets() {
        try (Scene scene = Scene.start("L3")) {
            scene.leak("team", scene.lee());
            Await.until("the control team member arrives", () -> scene.pat().toldOfTeamMember("L3Lee"));
            scene.leak("team", scene.alex());
            Assertions.assertFalse(scene.pat().toldOfTeamMember("L3Alex"), "a team packet named the vanished player");
        }
    }

    @Test
    void playerSoundsNextToAHiddenPlayerAreDropped() {
        try (Scene scene = Scene.start("L4")) {
            int before = scene.pat().playerSounds();
            scene.leak("sound", scene.lee());
            Await.until("the control sound arrives", () -> scene.pat().playerSounds() == before + 1);
            scene.leak("sound", scene.alex());
            Assertions.assertEquals(before + 1, scene.pat().playerSounds(), "a sound next to the vanished player arrived");
        }
    }

    @Test
    void blockParticlesNextToAHiddenPlayerAreDropped() {
        try (Scene scene = Scene.start("L5")) {
            int before = scene.pat().particles();
            scene.leak("particle", scene.lee());
            Await.until("the control particle arrives", () -> scene.pat().particles() == before + 1);
            scene.leak("particle", scene.alex());
            Assertions.assertEquals(before + 1, scene.pat().particles(), "dust next to the vanished player arrived");
        }
    }

    @Test
    void hiddenNamesAreRemovedFromSuggestionPackets() {
        try (Scene scene = Scene.start("L6")) {
            scene.leak("suggest", scene.lee());
            Await.until("the control suggestion arrives", () -> scene.pat().wasEverSuggested("L6Lee"));
            scene.leak("suggest", scene.alex());
            Assertions.assertFalse(scene.pat().wasEverSuggested("L6Alex"), "a suggestion named the vanished player");
        }
    }

    @Test
    void theSleepMessageLeavesOutAHiddenPlayer() {
        try (Scene scene = Scene.start("L7")) {
            // Alex is hidden from Pat, in Pat's world, and sleeping-ignored by default: vanilla counts Alex asleep.
            server.console("vtest sleep " + scene.pat().name() + " - 2 2");
            Await.until("the adjusted count arrives", () -> scene.pat().received("sleep.players_sleeping 1 1"));
            Assertions.assertFalse(scene.pat().received("sleep.players_sleeping 2 2"), "the unadjusted count arrived");
        }
    }
}
```

The sleep test sends `-` as its target; `LeakCommand` ignores the target for `sleep`, and reads the numbers from the fourth and fifth arguments.
- [ ] Run `./gradlew :live-tests:liveTest`. Expect PASS: 13 earlier tests and 7 new ones.
- [ ] Prove each new test can fail: make each filter's `apply` return at its first line, one at a time, rebuild, run `PacketLiveTest`, see that filter's test fail, and restore it. Seven runs.
- [ ] Commit: `Add live tests for every packet filter`

---

## Task 6: Docs

- [ ] Spec, section 8: replace "Packet names are confirmed against PacketEvents 2.14.0 when building." with a sentence that every filter has a live test which sends the packet around Paper and checks a visible control. Add to section 13: "The sleep message's 'needed' number is exact only when everyone must sleep; with a lower `playersSleepingPercentage` it can be off by the hidden players' share", with the reason that the filter cannot read the gamerule on a network thread, and revisit "if anyone runs a lower sleep percentage".
- [ ] `CLAUDE.md`: add the `packet` package and the `test-companion` module; add to "Traps": packet filters must never read Bukkit state (use `PlayerPositions` and `VisibilityRegistry`), and every filter needs a live test with a visible control.
- [ ] Record changes made while building in this plan.
- [ ] Run `./gradlew build` and `./gradlew :live-tests:liveTest`.
- [ ] Commit: `Document packet filters`

---

## Self-check

| Spec requirement | Task |
|---|---|
| One listener, fast path when nobody is hidden, a throwing filter lets the packet through (section 8) | 3 |
| Entity packets, destroy packets untouched (sections 5, 8) | 3, 5 |
| Player-info entries, removal packets untouched, empty packets cancelled (section 8) | 3, 5 |
| Suggestion packets with the whitelist (section 8.1) | 3, 5 |
| Team packet names (section 8) | 3, 5 |
| Player sounds and entity sounds (section 8) | 3, 5 |
| Block and falling-dust particles (section 8) | 3, 5 |
| Sleep message (section 8) | 2, 3, 5 |
| Filters never touch Bukkit state (section 2, threads) | 2, 3 |
