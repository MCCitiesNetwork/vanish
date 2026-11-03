# Vanish Plan 2: Vanishing engine

**Goal:** the vanish and reappear sequences, join, quit, world change, reload and shutdown, and the `VanishApi` service, so that any caller can vanish a player and the right viewers stop seeing them.
**Spec:** [docs/superpowers/specs/2026-11-01-vanish-paper-plugin-design.md](../specs/2026-11-01-vanish-paper-plugin-design.md), sections 4 (permissions), 5 (core flows) and 10 (developer API).
**Builds on:** [plan 1](2026-11-03-vanish-1-foundation.md), merged to `main` as `6185460`.

## Plan series, revised

Plan 1's table split commands from live tests. They are joined here: bots are the only way to see one player disappear for another, and that needs a command to trigger it.

| Plan | Scope |
|---|---|
| 1. Foundation | Done |
| **2. Vanishing engine** (this plan) | API and events, registry, sessions, the vanish service, join, quit, world change, reload, shutdown |
| 3. Commands and first live tests | Cloud commands, plugwright, a test companion plugin, and live tests that two bots see the right thing |
| 4. Features and leak channels | Protections, restrictions, broadcasts, action bar, spy tools, PacketEvents filters, tab completion, server list |
| 5. Modules | The seven adapter jars |
| 6. Remaining live tests | Every check in spec section 11 not covered by plan 3 |

## Conventions

| Area | Skill |
|---|---|
| All Java | `code-style` |
| Tests | `implement`, `testing` |
| Permissions in `paper-plugin.yml` | `commands` |
| Database and main-thread hops | `threading` |
| Reload | `configuration` |
| Text a player reads | `localisation` |

## How the Bukkit side is tested

The playbook prefers fakes over Mockito, and MockBukkit is not used. So the vanish sequence, the part that must be exactly right, talks to the server only through `VanishSteps`, a small interface of named steps (hide this viewer from that target, apply effects, fire this event). Tests pass a `RecordingSteps` fake that records each step and checks that the registry was updated before every hide. `BukkitVanishSteps`, `PlayerEffects` and the listeners are thin glue that can only run on a server. Their decisions are pure functions tested in `core` (`JoinDecision`, `StateRules`, `AccessResolver`), and plan 3's live tests drive the glue with bots. This plan reports that glue as compiled and smoke-tested, not covered.

## Spec details settled here

- **`PlayerVanishStateChangeEvent` fires on reappear too.** The spec's reappear sequence did not list it, but the event carries a `vanishing` flag and is described as firing for state changes, so it fires before memory changes in both directions.
- **A rollback after a failed save fires no events.** The player is shown again directly. A listener could otherwise cancel the rollback and leave an unsaved vanish in place.
- **`VanishApi.setUseLevel` must be called on the main thread,** because it hides and shows players. It throws `IllegalStateException` otherwise.
- **A reload recomputes levels from permissions,** so a level set with `/vanish setlevel` resets on reload as well as on rejoin.
- **State changes made at join do not fire `PlayerVanishStateChangeEvent`.** Restoring, clearing or auto-vanishing at join happens before anyone can see the player, and a listener cancelling it would leave them in an unsaved state. Auto-vanish fires `PlayerAutoVanishOnJoinEvent` instead.
- **Players already online when Vanish enables** (after `/reload` or a plugin manager) are adopted: given a session and hidden from or shown to each other as if they had just joined, using the vanish state in memory.

## Baseline

`main` at `6185460`: 79 tests in 15 classes, all passing. Record the count again before Task 1.

---

## Task 1: API and events

**Files:**
- Modify: `api/build.gradle.kts`
- Create in `api/src/main/java/com/minecraftcitiesnetwork/vanish/api/`: `VanishApi.java`, `VanishChange.java`
- Create in `.../api/event/`: `PlayerHideEvent.java`, `PlayerShowEvent.java`, `PostPlayerHideEvent.java`, `PostPlayerShowEvent.java`, `PlayerVanishStateChangeEvent.java`, `PlayerAutoVanishOnJoinEvent.java`
- Test: `api/src/test/java/com/minecraftcitiesnetwork/vanish/api/event/VanishEventsTest.java`

**Interfaces:** `VanishApi` and `VanishChange` exactly as in spec section 10, with `setUseLevel` documented as main-thread only. Event accessors: `isSilent()`, `setSilent(boolean)` on the two cancellable player events; `isSilent()` on the post events; `playerId()`, `playerName()`, `isVanishing()`, `cause()` on `PlayerVanishStateChangeEvent`.

- [ ] Add `testCompileOnly(libs.paper.api)` to `api/build.gradle.kts`, below `compileOnlyApi`, because `testCompileOnly` does not inherit `compileOnly` and the test names Bukkit types.
- [ ] Write the failing test, `VanishEventsTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.api.event;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VanishEventsTest {

    // The events only store the player, so a test needs no server.
    private static final Player NO_PLAYER = null;

    @Test
    void aListenerCanMakeAHideSilentOrCancelIt() {
        PlayerHideEvent event = new PlayerHideEvent(NO_PLAYER, false);
        event.setSilent(true);
        event.setCancelled(true);
        Assertions.assertTrue(event.isSilent());
        Assertions.assertTrue(event.isCancelled());
    }

    @Test
    void aListenerCanMakeAShowSilentOrCancelIt() {
        PlayerShowEvent event = new PlayerShowEvent(NO_PLAYER, true);
        event.setSilent(false);
        event.setCancelled(true);
        Assertions.assertFalse(event.isSilent());
        Assertions.assertTrue(event.isCancelled());
    }

    @Test
    void theStateChangeEventCarriesItsDetails() {
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000001");
        PlayerVanishStateChangeEvent event = new PlayerVanishStateChangeEvent(id, "Alex", true, "Console");
        Assertions.assertEquals(id, event.playerId());
        Assertions.assertEquals("Alex", event.playerName());
        Assertions.assertTrue(event.isVanishing());
        Assertions.assertEquals("Console", event.cause());
        Assertions.assertFalse(event.isCancelled());
    }

    @Test
    void postEventsReportWhetherTheChangeWasSilent() {
        Assertions.assertTrue(new PostPlayerHideEvent(NO_PLAYER, true).isSilent());
        Assertions.assertFalse(new PostPlayerShowEvent(NO_PLAYER, false).isSilent());
    }

    @Test
    void everyEventHasTheStaticHandlerListBukkitRequires() throws NoSuchMethodException {
        List<Class<?>> events = List.of(PlayerHideEvent.class, PlayerShowEvent.class, PostPlayerHideEvent.class,
                PostPlayerShowEvent.class, PlayerVanishStateChangeEvent.class, PlayerAutoVanishOnJoinEvent.class);
        for (Class<?> event : events) {
            Method method = event.getMethod("getHandlerList");
            Assertions.assertTrue(Modifier.isStatic(method.getModifiers()), event.getSimpleName());
            Assertions.assertEquals(HandlerList.class, method.getReturnType(), event.getSimpleName());
        }
    }
}
```

- [ ] Run `./gradlew :api:test --tests "*VanishEventsTest"`. Expect FAIL: the event classes do not exist.
- [ ] Implement.

`VanishChange.java`:

```java
package com.minecraftcitiesnetwork.vanish.api;

/** The outcome of a vanish or reappear request. */
public sealed interface VanishChange {

    /** The state changed and was saved. */
    record Changed() implements VanishChange {
    }

    /** The player was already in the requested state. */
    record AlreadyInState() implements VanishChange {
    }

    /** A listener cancelled the change. */
    record Cancelled() implements VanishChange {
    }

    /**
     * The change could not be saved. A vanish is undone, so the player is visible; a reappear stays,
     * because staying visible is the safer failure.
     */
    record StorageFailed() implements VanishChange {
    }
}
```

`VanishApi.java`:

```java
package com.minecraftcitiesnetwork.vanish.api;

import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/**
 * Vanish's service, registered with Bukkit's {@code ServicesManager} while Vanish is enabled:
 * {@code Bukkit.getServicesManager().load(VanishApi.class)}.
 *
 * <p>Queries read memory only and are safe from any thread. {@link #vanish} and {@link #reappear} may be
 * called from any thread; they run on the main thread and their futures complete there.
 */
public interface VanishApi {

    /** Every vanished player, online or offline. */
    @NotNull Set<UUID> vanishedPlayers();

    /** Vanished players who are online on this server. */
    @NotNull Set<UUID> onlineVanishedPlayers();

    boolean isVanished(@NotNull UUID playerId);

    /**
     * Whether the viewer can see the target. True if the target is not vanished. False if the target is
     * vanished and the viewer is offline, because the viewer's permissions are unknown.
     */
    boolean canSee(@NotNull UUID viewerId, @NotNull UUID targetId);

    /** Empty if the player is offline, because levels come from live permissions. */
    @NotNull OptionalInt useLevel(@NotNull UUID playerId);

    /** Empty if the player is offline. */
    @NotNull OptionalInt seeLevel(@NotNull UUID playerId);

    /** Works for offline players too: only their saved state changes. */
    @NotNull CompletableFuture<VanishChange> vanish(@NotNull UUID playerId, boolean silent);

    @NotNull CompletableFuture<VanishChange> reappear(@NotNull UUID playerId, boolean silent);

    /**
     * Sets an online player's use level until they rejoin or Vanish reloads. Call on the main thread.
     *
     * @throws IllegalStateException if the player is offline or this is not the main thread
     * @throws IllegalArgumentException if {@code level} is below 1
     */
    void setUseLevel(@NotNull UUID playerId, int level);
}
```

`event/PlayerHideEvent.java`:

```java
package com.minecraftcitiesnetwork.vanish.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Fired before a player vanishes. Cancelling it stops the vanish; a listener may also make it silent. */
public final class PlayerHideEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private boolean silent;
    private boolean cancelled;

    public PlayerHideEvent(@NotNull Player player, boolean silent) {
        super(player);
        this.silent = silent;
    }

    public boolean isSilent() {
        return this.silent;
    }

    public void setSilent(boolean silent) {
        this.silent = silent;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
```

`event/PlayerShowEvent.java`: identical to `PlayerHideEvent` with the class name, the constructor name and the Javadoc changed to "Fired before a vanished player reappears. Cancelling it keeps them vanished; a listener may also make it silent."

`event/PostPlayerHideEvent.java`:

```java
package com.minecraftcitiesnetwork.vanish.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Fired after a player has vanished. */
public final class PostPlayerHideEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final boolean silent;

    public PostPlayerHideEvent(@NotNull Player player, boolean silent) {
        super(player);
        this.silent = silent;
    }

    public boolean isSilent() {
        return this.silent;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
```

`event/PostPlayerShowEvent.java`: identical to `PostPlayerHideEvent` with the names changed and the Javadoc "Fired after a vanished player has reappeared."

`event/PlayerVanishStateChangeEvent.java`:

```java
package com.minecraftcitiesnetwork.vanish.api.event;

import java.util.UUID;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Fired before a player's saved vanish state changes, in either direction, online or offline. A plain
 * {@link Event} rather than a player event, so it works for offline players.
 */
public final class PlayerVanishStateChangeEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerId;
    private final String playerName;
    private final boolean vanishing;
    private final @Nullable String cause;
    private boolean cancelled;

    /** @param cause the name of whoever made the change, or null when the player did it themselves */
    public PlayerVanishStateChangeEvent(@NotNull UUID playerId, @NotNull String playerName, boolean vanishing,
                                        @Nullable String cause) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.vanishing = vanishing;
        this.cause = cause;
    }

    public @NotNull UUID playerId() {
        return this.playerId;
    }

    public @NotNull String playerName() {
        return this.playerName;
    }

    public boolean isVanishing() {
        return this.vanishing;
    }

    public @Nullable String cause() {
        return this.cause;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
```

`event/PlayerAutoVanishOnJoinEvent.java`:

```java
package com.minecraftcitiesnetwork.vanish.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Fired when a player is vanished automatically on join because they hold {@code vanish.joinvanished}. */
public final class PlayerAutoVanishOnJoinEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public PlayerAutoVanishOnJoinEvent(@NotNull Player player) {
        super(player);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
```

- [ ] Run the same command and expect PASS, 5 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add VanishApi and its events`

---

## Task 2: Vanished players and the visibility registry

**Files:**
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/state/VanishedPlayers.java`
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/visibility/VisibilityRegistry.java`
- Test: `core/src/test/java/com/minecraftcitiesnetwork/vanish/core/state/VanishedPlayersTest.java`
- Test: `core/src/test/java/com/minecraftcitiesnetwork/vanish/core/visibility/VisibilityRegistryTest.java`

**Interfaces:**
- `VanishedPlayers`: `replaceAll(Collection<UUID>)`, `setVanished(UUID, boolean)`, `isVanished(UUID)`, `all()`, `markOnline(UUID)`, `markOffline(UUID)`, `onlineVanished()`
- `VisibilityRegistry`: `hide(UUID viewer, UUID target, String targetName)`, `show(UUID viewer, UUID target)`, `isHidden(UUID viewer, UUID target)`, `hiddenFrom(UUID viewer)`, `hiddenNamesFor(UUID viewer)`, `nobodyHidden()`, `forgetPlayer(UUID)`, `snapshot()`, `clear()`, `trackEntity(int, UUID)`, `untrackEntity(int)`, `playerForEntity(int)`

**Threads:** both are written on the main thread and read from any thread, including PacketEvents' network threads in plan 4. They use concurrent collections, and `nobodyHidden()` is one atomic read, so a packet filter can skip all work when nobody is hidden.

- [ ] Write the failing tests.

`VanishedPlayersTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.state;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VanishedPlayersTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SAM = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Test
    void theSavedSetIsLoadedWhole() {
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(SAM, true);
        players.replaceAll(List.of(ALEX));
        Assertions.assertEquals(Set.of(ALEX), players.all());
    }

    @Test
    void vanishingAndReappearingUpdateTheSet() {
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(ALEX, true);
        Assertions.assertTrue(players.isVanished(ALEX));
        players.setVanished(ALEX, false);
        Assertions.assertFalse(players.isVanished(ALEX));
    }

    @Test
    void onlyOnlineVanishedPlayersAreCountedAsOnline() {
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(ALEX, true);
        players.setVanished(SAM, true);
        players.markOnline(ALEX);
        Assertions.assertEquals(Set.of(ALEX), players.onlineVanished());
        players.markOffline(ALEX);
        Assertions.assertEquals(Set.of(), players.onlineVanished());
    }

    @Test
    void returnedSetsCannotChangeTheState() {
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(ALEX, true);
        Assertions.assertThrows(UnsupportedOperationException.class, () -> players.all().add(SAM));
    }
}
```

`VisibilityRegistryTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.visibility;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VisibilityRegistryTest {

    private static final UUID VIEWER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TARGET = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Test
    void anEmptyRegistryHidesNobody() {
        Assertions.assertTrue(new VisibilityRegistry().nobodyHidden());
    }

    @Test
    void hidingRecordsThePairAndTheLowerCaseName() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        Assertions.assertTrue(registry.isHidden(VIEWER, TARGET));
        Assertions.assertEquals(Set.of(TARGET), registry.hiddenFrom(VIEWER));
        Assertions.assertEquals(Set.of("steve"), registry.hiddenNamesFor(VIEWER));
        Assertions.assertFalse(registry.nobodyHidden());
    }

    @Test
    void pairsHaveADirection() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        Assertions.assertFalse(registry.isHidden(TARGET, VIEWER));
    }

    @Test
    void showingRemovesThePair() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        registry.show(VIEWER, TARGET);
        Assertions.assertFalse(registry.isHidden(VIEWER, TARGET));
        Assertions.assertTrue(registry.nobodyHidden());
    }

    @Test
    void hidingTwiceIsUndoneByOneShow() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        registry.hide(VIEWER, TARGET, "Steve");
        registry.show(VIEWER, TARGET);
        Assertions.assertTrue(registry.nobodyHidden());
    }

    @Test
    void forgettingAPlayerRemovesThemAsViewerAndAsTarget() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        registry.hide(TARGET, OTHER, "Olive");
        registry.forgetPlayer(TARGET);
        Assertions.assertFalse(registry.isHidden(VIEWER, TARGET));
        Assertions.assertEquals(Set.of(), registry.hiddenFrom(TARGET));
        Assertions.assertTrue(registry.nobodyHidden());
    }

    @Test
    void theSnapshotListsEveryPairAndClearEmptiesIt() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.hide(VIEWER, TARGET, "Steve");
        Assertions.assertEquals(Map.of(VIEWER, Set.of(TARGET)), registry.snapshot());
        registry.clear();
        Assertions.assertTrue(registry.nobodyHidden());
        Assertions.assertEquals(Map.of(), registry.snapshot());
    }

    @Test
    void anEntityResolvesToItsPlayerUntilUntracked() {
        VisibilityRegistry registry = new VisibilityRegistry();
        registry.trackEntity(42, TARGET);
        Assertions.assertEquals(TARGET, registry.playerForEntity(42));
        registry.untrackEntity(42);
        Assertions.assertNull(registry.playerForEntity(42));
    }
}
```

- [ ] Run `./gradlew :core:test --tests "*VanishedPlayersTest" --tests "*VisibilityRegistryTest"`. Expect FAIL: the classes do not exist.
- [ ] Implement.

`VanishedPlayers.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.state;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;

/** Who is vanished, online or offline, and which of them are online. Written on the main thread, read anywhere. */
public final class VanishedPlayers {

    private final Set<UUID> vanished = ConcurrentHashMap.newKeySet();
    private final Set<UUID> online = ConcurrentHashMap.newKeySet();

    /** Replaces the vanished set with the saved one, at start-up. */
    public void replaceAll(@NotNull Collection<UUID> players) {
        this.vanished.clear();
        this.vanished.addAll(players);
    }

    public void setVanished(@NotNull UUID player, boolean isVanished) {
        if (isVanished) {
            this.vanished.add(player);
        } else {
            this.vanished.remove(player);
        }
    }

    public boolean isVanished(@NotNull UUID player) {
        return this.vanished.contains(player);
    }

    public @NotNull Set<UUID> all() {
        return Set.copyOf(this.vanished);
    }

    public void markOnline(@NotNull UUID player) {
        this.online.add(player);
    }

    public void markOffline(@NotNull UUID player) {
        this.online.remove(player);
    }

    public @NotNull Set<UUID> onlineVanished() {
        Set<UUID> result = new HashSet<>();
        for (UUID player : this.vanished) {
            if (this.online.contains(player)) {
                result.add(player);
            }
        }
        return Set.copyOf(result);
    }
}
```

`VisibilityRegistry.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.visibility;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Which vanished player is hidden from which viewer, the hidden players' names for suggestion filtering,
 * and entity IDs for packet filtering. Written on the main thread; read from network threads, which is
 * why every collection is concurrent and {@link #nobodyHidden()} is a single atomic read.
 */
public final class VisibilityRegistry {

    private final Map<UUID, Set<UUID>> hiddenByViewer = new ConcurrentHashMap<>();
    private final Map<UUID, String> lowerCaseNames = new ConcurrentHashMap<>();
    private final Map<Integer, UUID> playersByEntity = new ConcurrentHashMap<>();
    private final AtomicInteger hiddenPairs = new AtomicInteger();

    public void hide(@NotNull UUID viewer, @NotNull UUID target, @NotNull String targetName) {
        this.lowerCaseNames.put(target, targetName.toLowerCase(Locale.ROOT));
        if (this.hiddenByViewer.computeIfAbsent(viewer, key -> ConcurrentHashMap.newKeySet()).add(target)) {
            this.hiddenPairs.incrementAndGet();
        }
    }

    public void show(@NotNull UUID viewer, @NotNull UUID target) {
        Set<UUID> targets = this.hiddenByViewer.get(viewer);
        if (targets != null && targets.remove(target)) {
            this.hiddenPairs.decrementAndGet();
        }
    }

    public boolean isHidden(@NotNull UUID viewer, @NotNull UUID target) {
        Set<UUID> targets = this.hiddenByViewer.get(viewer);
        return targets != null && targets.contains(target);
    }

    public @NotNull Set<UUID> hiddenFrom(@NotNull UUID viewer) {
        Set<UUID> targets = this.hiddenByViewer.get(viewer);
        return targets == null ? Set.of() : Set.copyOf(targets);
    }

    /** Lower-case names of the players hidden from this viewer. */
    public @NotNull Set<String> hiddenNamesFor(@NotNull UUID viewer) {
        Set<String> names = new HashSet<>();
        for (UUID target : hiddenFrom(viewer)) {
            String name = this.lowerCaseNames.get(target);
            if (name != null) {
                names.add(name);
            }
        }
        return Set.copyOf(names);
    }

    public boolean nobodyHidden() {
        return this.hiddenPairs.get() == 0;
    }

    /** Removes a player who left, both as a viewer and as a hidden target. */
    public void forgetPlayer(@NotNull UUID player) {
        Set<UUID> asViewer = this.hiddenByViewer.remove(player);
        if (asViewer != null) {
            this.hiddenPairs.addAndGet(-asViewer.size());
        }
        for (Set<UUID> targets : this.hiddenByViewer.values()) {
            if (targets.remove(player)) {
                this.hiddenPairs.decrementAndGet();
            }
        }
        this.lowerCaseNames.remove(player);
    }

    /** Every hidden pair, viewer to targets. */
    public @NotNull Map<UUID, Set<UUID>> snapshot() {
        Map<UUID, Set<UUID>> copy = new HashMap<>();
        this.hiddenByViewer.forEach((viewer, targets) -> {
            if (!targets.isEmpty()) {
                copy.put(viewer, Set.copyOf(targets));
            }
        });
        return Map.copyOf(copy);
    }

    public void clear() {
        this.hiddenByViewer.clear();
        this.lowerCaseNames.clear();
        this.hiddenPairs.set(0);
    }

    public void trackEntity(int entityId, @NotNull UUID player) {
        this.playersByEntity.put(entityId, player);
    }

    public void untrackEntity(int entityId) {
        this.playersByEntity.remove(entityId);
    }

    public @Nullable UUID playerForEntity(int entityId) {
        return this.playersByEntity.get(entityId);
    }
}
```

- [ ] Run the same command and expect PASS, 12 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add the vanished-player set and visibility registry`

---

## Task 3: Permissions, access and the visibility checker

**Files:**
- Create in `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/permission/`: `Permissions.java`, `PlayerAccess.java`, `AccessResolver.java`
- Create in `core/.../core/state/`: `Session.java`, `Sessions.java`
- Create: `core/.../core/visibility/VisibilityChecker.java`
- Modify: `platform/paper-plugin/src/main/resources/paper-plugin.yml` (the `permissions` block)
- Test: `core/src/test/java/.../core/permission/PermissionsTest.java`, `.../core/permission/AccessResolverTest.java`, `.../core/state/SessionsTest.java`, `.../core/visibility/VisibilityCheckerTest.java`
- Test: `platform/paper-plugin/src/test/java/com/minecraftcitiesnetwork/vanish/paper/PermissionsDeclaredTest.java`

**Interfaces:**
- `Permissions`: one constant per node in spec section 4, plus `USE_LEVEL_PREFIX`, `SEE_LEVEL_PREFIX`, `SETLEVEL_LEVEL_PREFIX` and `static List<String> levelNodes(int maxLevel)`
- `record PlayerAccess(boolean mayVanish, int useLevel, ViewerAccess viewer)`
- `static PlayerAccess AccessResolver.resolve(Predicate<String> holds, boolean layersEnabled, int maxLevel)`
- `record Session(PlayerAccess access, boolean itemPickups)` with `withUseLevel(int)` and `withItemPickups(boolean)`
- `Sessions`: `put`, `get` (nullable), `update(UUID, UnaryOperator<Session>)`, `remove`
- `VisibilityChecker(VanishedPlayers, Sessions, Supplier<VisibilityPolicy>)`, `boolean canSee(UUID viewer, UUID target)`

**Why `mayVanish`:** "lost permission to vanish" (spec section 5) means neither `vanish.command.toggle` nor, with layers on, any `vanish.use.levelN`. One field answers it for join, quit and world change.

- [ ] Write the failing tests.

`PermissionsTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.permission;

import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PermissionsTest {

    @Test
    void levelNodesCoverUseSeeAndSetlevelUpToTheMaximum() {
        Assertions.assertEquals(List.of(
                "vanish.use.level1", "vanish.use.level2",
                "vanish.see.level1", "vanish.see.level2",
                "vanish.command.setlevel.1", "vanish.command.setlevel.2"), Permissions.levelNodes(2));
    }
}
```

`AccessResolverTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.permission;

import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class AccessResolverTest {

    @Test
    void withLayersOffTheBarePermissionsDecide() {
        Set<String> held = Set.of(Permissions.COMMAND_TOGGLE, Permissions.SEE);
        Assertions.assertEquals(new PlayerAccess(true, 1, new ViewerAccess(true, 1)),
                AccessResolver.resolve(held::contains, false, 100));
    }

    @Test
    void withLayersOffHoldingNothingGivesNoAccess() {
        Assertions.assertEquals(new PlayerAccess(false, 0, new ViewerAccess(false, 0)),
                AccessResolver.resolve(node -> false, false, 100));
    }

    @Test
    void withLayersOnAUseLevelAloneLetsAPlayerVanish() {
        Set<String> held = Set.of("vanish.use.level5");
        PlayerAccess access = AccessResolver.resolve(held::contains, true, 100);
        Assertions.assertTrue(access.mayVanish());
        Assertions.assertEquals(5, access.useLevel());
    }

    @Test
    void withLayersOnASeeLevelSetsTheViewersLevel() {
        Set<String> held = Set.of("vanish.see.level7");
        Assertions.assertEquals(new ViewerAccess(false, 7), AccessResolver.resolve(held::contains, true, 100).viewer());
    }

    @Test
    void withLayersOnTheBareTogglePermissionIsUseLevelOne() {
        Set<String> held = Set.of(Permissions.COMMAND_TOGGLE);
        Assertions.assertEquals(1, AccessResolver.resolve(held::contains, true, 100).useLevel());
    }
}
```

`SessionsTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.state;

import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SessionsTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Session SESSION = new Session(new PlayerAccess(true, 1, new ViewerAccess(true, 1)), false);

    @Test
    void aSessionCanBeStoredUpdatedAndRemoved() {
        Sessions sessions = new Sessions();
        sessions.put(ALEX, SESSION);
        sessions.update(ALEX, session -> session.withUseLevel(4).withItemPickups(true));
        Session updated = sessions.get(ALEX);
        Assertions.assertNotNull(updated);
        Assertions.assertEquals(4, updated.access().useLevel());
        Assertions.assertTrue(updated.itemPickups());
        sessions.remove(ALEX);
        Assertions.assertNull(sessions.get(ALEX));
    }

    @Test
    void updatingAMissingSessionDoesNothing() {
        Sessions sessions = new Sessions();
        sessions.update(ALEX, session -> session.withUseLevel(4));
        Assertions.assertNull(sessions.get(ALEX));
    }
}
```

`VisibilityCheckerTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.visibility;

import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VisibilityCheckerTest {

    private static final UUID VIEWER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TARGET = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private final VanishedPlayers vanished = new VanishedPlayers();
    private final Sessions sessions = new Sessions();
    private final AtomicReference<VisibilityPolicy> policy = new AtomicReference<>(new VisibilityPolicy(false, true));
    private final VisibilityChecker checker = new VisibilityChecker(this.vanished, this.sessions, this.policy::get);

    private static Session session(boolean holdsSee, int seeLevel, int useLevel) {
        return new Session(new PlayerAccess(true, useLevel, new ViewerAccess(holdsSee, seeLevel)), false);
    }

    @BeforeEach
    void vanishTheTarget() {
        this.vanished.setVanished(TARGET, true);
    }

    @Test
    void aPlayerAlwaysSeesThemselves() {
        Assertions.assertTrue(this.checker.canSee(TARGET, TARGET));
    }

    @Test
    void aVisibleTargetIsSeenEvenByAnUnknownViewer() {
        this.vanished.setVanished(TARGET, false);
        Assertions.assertTrue(this.checker.canSee(VIEWER, TARGET));
    }

    @Test
    void aVanishedTargetIsHiddenFromAViewerWithNoSession() {
        Assertions.assertFalse(this.checker.canSee(VIEWER, TARGET));
    }

    @Test
    void aViewerHoldingSeeSeesAVanishedTarget() {
        this.sessions.put(VIEWER, session(true, 1, 0));
        Assertions.assertTrue(this.checker.canSee(VIEWER, TARGET));
    }

    @Test
    void withLayersTheViewersSeeLevelMustReachTheTargetsUseLevel() {
        this.policy.set(new VisibilityPolicy(true, true));
        this.sessions.put(VIEWER, session(true, 3, 0));
        this.sessions.put(TARGET, session(false, 0, 3));
        Assertions.assertTrue(this.checker.canSee(VIEWER, TARGET));
        this.sessions.put(TARGET, session(false, 0, 4));
        Assertions.assertFalse(this.checker.canSee(VIEWER, TARGET));
    }

    @Test
    void anOfflineVanishedTargetCountsAsLevelOne() {
        this.policy.set(new VisibilityPolicy(true, true));
        this.sessions.put(VIEWER, session(true, 1, 0));
        Assertions.assertTrue(this.checker.canSee(VIEWER, TARGET));
    }
}
```

`PermissionsDeclaredTest.java`. This guards the playbook's two-part change: a permission check and its declaration.

```java
package com.minecraftcitiesnetwork.vanish.paper;

import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.config.ConfigFiles;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

class PermissionsDeclaredTest {

    private static final int FEWEST_EXPECTED_NODES = 25;

    @Test
    void everyPermissionNodeIsDeclaredWithADescriptionAndDefault() throws IOException, IllegalAccessException {
        String text = ConfigFiles.bundledText("paper-plugin.yml");
        ConfigurationNode root = YamlConfigurationLoader.builder()
                .source(() -> new BufferedReader(new StringReader(text)))
                .build()
                .load();
        for (String node : nodes()) {
            ConfigurationNode declared = root.node("permissions", node);
            Assertions.assertFalse(declared.virtual(), node + " is checked but not declared in paper-plugin.yml");
            Assertions.assertNotNull(declared.node("description").getString(), node + " has no description");
            Assertions.assertNotNull(declared.node("default").getString(), node + " has no default");
        }
    }

    private static List<String> nodes() throws IllegalAccessException {
        List<String> nodes = new ArrayList<>();
        for (Field field : Permissions.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == String.class
                    && !field.getName().endsWith("_PREFIX")) {
                nodes.add((String) field.get(null));
            }
        }
        Assertions.assertTrue(nodes.size() >= FEWEST_EXPECTED_NODES, "reflection found " + nodes.size() + " nodes");
        return nodes;
    }
}
```

- [ ] Run `./gradlew :core:test :platform:paper-plugin:test --tests "*PermissionsTest" --tests "*AccessResolverTest" --tests "*SessionsTest" --tests "*VisibilityCheckerTest" --tests "*PermissionsDeclaredTest"`. Expect FAIL: the classes do not exist.
- [ ] Implement.

`Permissions.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.permission;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** Every permission node. Each constant is declared in paper-plugin.yml; {@code PermissionsDeclaredTest} checks it. */
public final class Permissions {

    public static final String COMMAND_TOGGLE = "vanish.command.toggle";
    public static final String COMMAND_TOGGLE_OTHERS = "vanish.command.toggle.others";
    public static final String COMMAND_TOGGLE_SILENT = "vanish.command.toggle.silent";
    public static final String COMMAND_LIST = "vanish.command.list";
    public static final String COMMAND_HELP = "vanish.command.help";
    public static final String COMMAND_RELOAD = "vanish.command.reload";
    public static final String COMMAND_PICKUPS = "vanish.command.pickups";
    public static final String COMMAND_SETLEVEL = "vanish.command.setlevel";

    public static final String SEE = "vanish.see";
    public static final String JOIN_VANISHED = "vanish.joinvanished";
    public static final String TOGGLE_PROTECTED = "vanish.toggle.protected";
    public static final String REAPPEAR_ON_QUIT_BYPASS = "vanish.reappear-on-quit.bypass";
    public static final String FLY = "vanish.fly";
    public static final String KEEP_FLY = "vanish.keepfly";
    public static final String GAMEMODE = "vanish.gamemode";
    public static final String SILENT_CHEST = "vanish.silentchest";
    public static final String SWITCH = "vanish.switch";

    public static final String DAMAGE_BYPASS = "vanish.restrictions.damage.bypass";
    public static final String DROP_BYPASS = "vanish.restrictions.drop.bypass";
    public static final String BREAK_BYPASS = "vanish.restrictions.break.bypass";
    public static final String PLACE_BYPASS = "vanish.restrictions.place.bypass";
    public static final String INTERACT_BYPASS = "vanish.restrictions.interact.bypass";
    public static final String OWN_INVENTORY_BYPASS = "vanish.restrictions.own-inventory.bypass";
    public static final String OTHER_INVENTORY_BYPASS = "vanish.restrictions.other-inventory.bypass";
    public static final String CREATIVE_BYPASS = "vanish.restrictions.creative.bypass";
    public static final String SPECTATOR_TELEPORT_BYPASS = "vanish.restrictions.spectator-teleport.bypass";
    public static final String COMMANDS_BYPASS = "vanish.restrictions.commands.bypass";

    /** Followed by a level number: {@code vanish.use.level5}. Registered at start-up from {@code max-level}. */
    public static final String USE_LEVEL_PREFIX = "vanish.use.level";
    public static final String SEE_LEVEL_PREFIX = "vanish.see.level";
    public static final String SETLEVEL_LEVEL_PREFIX = "vanish.command.setlevel.";

    private Permissions() {
    }

    /** The level nodes registered for levels 1 to {@code maxLevel}. */
    public static @NotNull List<String> levelNodes(int maxLevel) {
        List<String> nodes = new ArrayList<>();
        for (String prefix : List.of(USE_LEVEL_PREFIX, SEE_LEVEL_PREFIX, SETLEVEL_LEVEL_PREFIX)) {
            for (int level = 1; level <= maxLevel; level++) {
                nodes.add(prefix + level);
            }
        }
        return List.copyOf(nodes);
    }
}
```

`PlayerAccess.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.permission;

import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import org.jetbrains.annotations.NotNull;

/**
 * What a player's permissions allow, worked out when their session starts.
 *
 * @param mayVanish whether they may vanish at all: the toggle permission, or a use level with layers on
 * @param useLevel  their use level: who may see them while vanished
 * @param viewer    what they may see
 */
public record PlayerAccess(boolean mayVanish, int useLevel, @NotNull ViewerAccess viewer) {
}
```

`AccessResolver.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.permission;

import com.minecraftcitiesnetwork.vanish.core.visibility.LayerLevels;
import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import java.util.function.Predicate;
import org.jetbrains.annotations.NotNull;

/** Turns a player's permissions into their {@link PlayerAccess}. */
public final class AccessResolver {

    private AccessResolver() {
    }

    /** @param holds whether the player holds a permission node; production passes {@code player::hasPermission} */
    public static @NotNull PlayerAccess resolve(@NotNull Predicate<String> holds, boolean layersEnabled, int maxLevel) {
        boolean holdsToggle = holds.test(Permissions.COMMAND_TOGGLE);
        boolean holdsSee = holds.test(Permissions.SEE);
        if (!layersEnabled) {
            return new PlayerAccess(holdsToggle, holdsToggle ? 1 : 0, new ViewerAccess(holdsSee, holdsSee ? 1 : 0));
        }
        int useLevel = LayerLevels.highest(level -> holds.test(Permissions.USE_LEVEL_PREFIX + level), holdsToggle, maxLevel);
        int seeLevel = LayerLevels.highest(level -> holds.test(Permissions.SEE_LEVEL_PREFIX + level), holdsSee, maxLevel);
        return new PlayerAccess(useLevel > 0, useLevel, new ViewerAccess(holdsSee, seeLevel));
    }
}
```

`Session.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.state;

import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import org.jetbrains.annotations.NotNull;

/** An online player's runtime state, created on join and dropped after quit. */
public record Session(@NotNull PlayerAccess access, boolean itemPickups) {

    public @NotNull Session withUseLevel(int useLevel) {
        return new Session(new PlayerAccess(this.access.mayVanish(), useLevel, this.access.viewer()), this.itemPickups);
    }

    public @NotNull Session withItemPickups(boolean pickups) {
        return new Session(this.access, pickups);
    }
}
```

`Sessions.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.state;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Sessions of online players. Written on the main thread, read anywhere. */
public final class Sessions {

    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    public void put(@NotNull UUID player, @NotNull Session session) {
        this.sessions.put(player, session);
    }

    public @Nullable Session get(@NotNull UUID player) {
        return this.sessions.get(player);
    }

    /** Replaces an existing session; does nothing for a player with none. */
    public void update(@NotNull UUID player, @NotNull UnaryOperator<Session> change) {
        this.sessions.computeIfPresent(player, (key, session) -> change.apply(session));
    }

    public void remove(@NotNull UUID player) {
        this.sessions.remove(player);
    }
}
```

`VisibilityChecker.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.visibility;

import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import java.util.UUID;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/** Whether one player sees another, from vanish state and session levels. Safe from any thread. */
public final class VisibilityChecker {

    private final VanishedPlayers vanished;
    private final Sessions sessions;
    private final Supplier<VisibilityPolicy> policy;

    public VisibilityChecker(@NotNull VanishedPlayers vanished, @NotNull Sessions sessions,
                             @NotNull Supplier<VisibilityPolicy> policy) {
        this.vanished = vanished;
        this.sessions = sessions;
        this.policy = policy;
    }

    public boolean canSee(@NotNull UUID viewer, @NotNull UUID target) {
        if (viewer.equals(target) || !this.vanished.isVanished(target)) {
            return true;
        }
        Session viewerSession = this.sessions.get(viewer);
        if (viewerSession == null) {
            // An offline or not-yet-joined viewer's permissions are unknown, so they see nothing hidden.
            return false;
        }
        Session targetSession = this.sessions.get(target);
        int targetUseLevel = targetSession == null ? 0 : targetSession.access().useLevel();
        return VisibilityRules.canSee(this.policy.get(), viewerSession.access().viewer(), targetUseLevel);
    }
}
```

- [ ] Replace the `permissions: {}` block in `paper-plugin.yml`, including the comment above it:

```yaml
# Every node is declared here with a description and a default. Level nodes (vanish.use.levelN,
# vanish.see.levelN, vanish.command.setlevel.N) are registered at start-up from max-level.
permissions:
  vanish.command.toggle:
    description: Vanish and reappear with /vanish.
    default: op
  vanish.command.toggle.others:
    description: Vanish or reveal other players, online or offline.
    default: op
  vanish.command.toggle.silent:
    description: Vanish or reappear with --silent, so nobody is told.
    default: op
  vanish.command.list:
    description: List vanished players with /vanish list.
    default: op
  vanish.command.help:
    description: Show Vanish's commands with /vanish help.
    default: op
  vanish.command.reload:
    description: Reload settings.yml and messages.yml with /vanish reload.
    default: op
  vanish.command.pickups:
    description: Toggle item pickups while vanished with /vanish pickups.
    default: op
  vanish.command.setlevel:
    description: Change your vanish level with /vanish setlevel.
    default: op
  vanish.see:
    description: See vanished players.
    default: op
  vanish.joinvanished:
    description: Vanish automatically on join when auto-vanish-on-join is on.
    default: op
  vanish.toggle.protected:
    description: Other players cannot change this player's vanish state.
    default: op
  vanish.reappear-on-quit.bypass:
    description: Stay vanished on quit when reappear-on-quit is on.
    default: op
  vanish.fly:
    description: Allowed to fly while vanished.
    default: op
  vanish.keepfly:
    description: Keep flight when reappearing.
    default: op
  vanish.gamemode:
    description: Game mode changes on vanish and reappear apply, when require-permission is on.
    default: op
  vanish.silentchest:
    description: Open containers silently while vanished.
    default: op
  vanish.switch:
    description: Double-tap sneak to switch game mode while vanished.
    default: op
  vanish.restrictions.damage.bypass:
    description: Hit entities while vanished, when prevent-hitting-entities is on.
    default: op
  vanish.restrictions.drop.bypass:
    description: Drop items while vanished, when prevent-dropping-items is on.
    default: op
  vanish.restrictions.break.bypass:
    description: Break blocks while vanished, when prevent-block-breaking is on.
    default: op
  vanish.restrictions.place.bypass:
    description: Place blocks while vanished, when prevent-block-placing is on.
    default: op
  vanish.restrictions.interact.bypass:
    description: Interact while vanished, when prevent-interact is on.
    default: op
  vanish.restrictions.own-inventory.bypass:
    description: Change your own inventory while vanished, when prevent-own-inventory is on.
    default: op
  vanish.restrictions.other-inventory.bypass:
    description: Change other inventories while vanished, when prevent-other-inventory is on.
    default: op
  vanish.restrictions.creative.bypass:
    description: Take creative items while vanished, when prevent-creative-grab is on.
    default: op
  vanish.restrictions.spectator-teleport.bypass:
    description: Teleport through the spectator menu while vanished, when prevent-spectator-teleport is on.
    default: op
  vanish.restrictions.commands.bypass:
    description: Use commands on the vanished command list.
    default: op
```

- [ ] Run the same command and expect PASS, 15 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add permissions, access levels and the visibility checker`

---

## Task 4: Join, quit and world-change decisions

**Files:**
- Create in `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/join/`: `PendingState.java`, `PendingJoins.java`, `JoinFacts.java`, `JoinOutcome.java`, `JoinDecision.java`
- Create: `core/.../core/state/StateRules.java`
- Test: `core/src/test/java/.../core/join/JoinDecisionTest.java`, `.../core/join/PendingJoinsTest.java`, `.../core/state/StateRulesTest.java`

**Interfaces:**
- `sealed interface PendingState` with `Loaded(boolean vanished, boolean itemPickups)` and `Failed()`
- `PendingJoins`: `put(UUID, PendingState)`, `@Nullable PendingState take(UUID)`, `remove(UUID)`
- `record JoinFacts(@Nullable PendingState pending, boolean mayVanish, boolean holdsJoinVanished, boolean checkPermissionOnLogin, boolean autoVanishOnJoin)`
- `record JoinOutcome(boolean vanished, boolean save, boolean autoVanished, boolean storageError)`
- `static JoinOutcome JoinDecision.decide(JoinFacts)`
- `StateRules`: `reappearOnQuit(...)`, `hideQuitMessage(...)`, `reappearOnWorldChange(...)`

- [ ] Write the failing tests.

`JoinDecisionTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.join;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class JoinDecisionTest {

    private static JoinOutcome decide(PendingState pending, boolean mayVanish, boolean holdsJoinVanished,
                                      boolean checkPermission, boolean autoVanish) {
        return JoinDecision.decide(new JoinFacts(pending, mayVanish, holdsJoinVanished, checkPermission, autoVanish));
    }

    @Test
    void aSavedVanishIsRestored() {
        Assertions.assertEquals(new JoinOutcome(true, false, false, false),
                decide(new PendingState.Loaded(true, false), true, false, true, false));
    }

    @Test
    void aSavedVisibleStateStaysVisible() {
        Assertions.assertEquals(new JoinOutcome(false, false, false, false),
                decide(new PendingState.Loaded(false, false), true, false, true, false));
    }

    @Test
    void aFailedReadVanishesStaffAndTellsThem() {
        Assertions.assertEquals(new JoinOutcome(true, false, false, true),
                decide(new PendingState.Failed(), true, false, true, false));
    }

    @Test
    void aFailedReadLeavesOrdinaryPlayersVisible() {
        Assertions.assertEquals(new JoinOutcome(false, false, false, false),
                decide(new PendingState.Failed(), false, false, true, false));
    }

    @Test
    void aMissingReadIsTreatedAsAFailedOne() {
        Assertions.assertEquals(new JoinOutcome(true, false, false, true), decide(null, true, false, true, false));
    }

    @Test
    void aPlayerWhoLostPermissionIsMadeVisibleAndSaved() {
        Assertions.assertEquals(new JoinOutcome(false, true, false, false),
                decide(new PendingState.Loaded(true, false), false, false, true, false));
    }

    @Test
    void withoutThePermissionCheckTheSavedVanishStands() {
        Assertions.assertEquals(new JoinOutcome(true, false, false, false),
                decide(new PendingState.Loaded(true, false), false, false, false, false));
    }

    @Test
    void autoVanishVanishesAndSaves() {
        Assertions.assertEquals(new JoinOutcome(true, true, true, false),
                decide(new PendingState.Loaded(false, false), true, true, true, true));
    }

    @Test
    void autoVanishNeedsThePermission() {
        Assertions.assertEquals(new JoinOutcome(false, false, false, false),
                decide(new PendingState.Loaded(false, false), true, false, true, true));
    }

    @Test
    void autoVanishCanVanishAgainAfterThePermissionCheckClears() {
        Assertions.assertEquals(new JoinOutcome(true, false, true, false),
                decide(new PendingState.Loaded(true, false), false, true, true, true));
    }

    @Test
    void nothingIsSavedAfterAFailedRead() {
        Assertions.assertEquals(new JoinOutcome(true, false, true, false),
                decide(new PendingState.Failed(), false, true, true, true));
    }
}
```

`PendingJoinsTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.join;

import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PendingJoinsTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void takingAnEntryRemovesIt() {
        PendingJoins pending = new PendingJoins();
        pending.put(ALEX, new PendingState.Loaded(true, false));
        Assertions.assertEquals(new PendingState.Loaded(true, false), pending.take(ALEX));
        Assertions.assertNull(pending.take(ALEX));
    }

    @Test
    void aClosedConnectionsEntryIsDropped() {
        PendingJoins pending = new PendingJoins();
        pending.put(ALEX, new PendingState.Failed());
        pending.remove(ALEX);
        Assertions.assertNull(pending.take(ALEX));
    }
}
```

`StateRulesTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.state;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class StateRulesTest {

    @Test
    void reappearOnQuitAppliesUnlessBypassed() {
        Assertions.assertTrue(StateRules.reappearOnQuit(true, true, false, false, true));
        Assertions.assertFalse(StateRules.reappearOnQuit(true, true, true, false, true));
    }

    @Test
    void checkPermissionOnQuitAppliesOnlyToPlayersWhoLostIt() {
        Assertions.assertTrue(StateRules.reappearOnQuit(true, false, false, true, false));
        Assertions.assertFalse(StateRules.reappearOnQuit(true, false, false, true, true));
    }

    @Test
    void aVisiblePlayerNeverReappearsOnQuit() {
        Assertions.assertFalse(StateRules.reappearOnQuit(false, true, false, true, false));
    }

    @Test
    void theQuitMessageIsHiddenForAVanishedPlayer() {
        Assertions.assertTrue(StateRules.hideQuitMessage(true, true, false, false));
        Assertions.assertFalse(StateRules.hideQuitMessage(true, false, false, false));
        Assertions.assertFalse(StateRules.hideQuitMessage(false, true, false, false));
    }

    @Test
    void aForcedReappearKeepsTheRealQuitMessageUnlessConfiguredOtherwise() {
        Assertions.assertFalse(StateRules.hideQuitMessage(true, true, true, false));
        Assertions.assertTrue(StateRules.hideQuitMessage(true, true, true, true));
    }

    @Test
    void worldChangeReappearsWhenConfiguredOrPermissionWasLost() {
        Assertions.assertTrue(StateRules.reappearOnWorldChange(true, true, false, true));
        Assertions.assertTrue(StateRules.reappearOnWorldChange(true, false, true, false));
        Assertions.assertFalse(StateRules.reappearOnWorldChange(true, false, true, true));
        Assertions.assertFalse(StateRules.reappearOnWorldChange(false, true, true, false));
    }
}
```

- [ ] Run `./gradlew :core:test --tests "*JoinDecisionTest" --tests "*PendingJoinsTest" --tests "*StateRulesTest"`. Expect FAIL: the classes do not exist.
- [ ] Implement.

`PendingState.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.join;

/** A joining player's saved state, read while they are still configuring. */
public sealed interface PendingState {

    record Loaded(boolean vanished, boolean itemPickups) implements PendingState {
    }

    /** The read failed or timed out, so the saved state is unknown. */
    record Failed() implements PendingState {
    }
}
```

`PendingJoins.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.join;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** States read during configuration, waiting for the join. Written on configuration threads, read on the main thread. */
public final class PendingJoins {

    private final Map<UUID, PendingState> pending = new ConcurrentHashMap<>();

    public void put(@NotNull UUID player, @NotNull PendingState state) {
        this.pending.put(player, state);
    }

    public @Nullable PendingState take(@NotNull UUID player) {
        return this.pending.remove(player);
    }

    public void remove(@NotNull UUID player) {
        this.pending.remove(player);
    }
}
```

`JoinFacts.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.join;

import org.jetbrains.annotations.Nullable;

/**
 * Everything the join decision needs.
 *
 * @param pending the state read during configuration, or null if none was read
 */
public record JoinFacts(@Nullable PendingState pending, boolean mayVanish, boolean holdsJoinVanished,
                        boolean checkPermissionOnLogin, boolean autoVanishOnJoin) {
}
```

`JoinOutcome.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.join;

/**
 * @param vanished     whether the player joins vanished
 * @param save         whether the new state differs from the saved one and must be written
 * @param autoVanished whether auto-vanish vanished them, so {@code PlayerAutoVanishOnJoinEvent} fires
 * @param storageError whether to tell them their state could not be read
 */
public record JoinOutcome(boolean vanished, boolean save, boolean autoVanished, boolean storageError) {
}
```

`JoinDecision.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.join;

import org.jetbrains.annotations.NotNull;

/** Decides a joining player's vanish state, in the order spec section 5 gives. */
public final class JoinDecision {

    private JoinDecision() {
    }

    public static @NotNull JoinOutcome decide(@NotNull JoinFacts facts) {
        boolean loaded = facts.pending() instanceof PendingState.Loaded;
        boolean saved = facts.pending() instanceof PendingState.Loaded state && state.vanished();
        boolean vanished;
        boolean storageError = false;
        if (loaded) {
            vanished = saved;
        } else {
            // Fail closed: hiding a staff member by mistake is safer than revealing one.
            vanished = facts.mayVanish();
            storageError = facts.mayVanish();
        }
        if (loaded && vanished && facts.checkPermissionOnLogin() && !facts.mayVanish()) {
            vanished = false;
        }
        boolean autoVanished = false;
        if (!vanished && facts.autoVanishOnJoin() && facts.holdsJoinVanished()) {
            vanished = true;
            autoVanished = true;
        }
        // An unknown saved state is never overwritten.
        boolean save = loaded && vanished != saved;
        return new JoinOutcome(vanished, save, autoVanished, storageError);
    }
}
```

`StateRules.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.state;

/** When a vanished player is made visible on quit or world change, and when their quit message is hidden. */
public final class StateRules {

    private StateRules() {
    }

    public static boolean reappearOnQuit(boolean vanished, boolean reappearOnQuit, boolean holdsBypass,
                                         boolean checkPermissionOnQuit, boolean mayVanish) {
        return vanished && ((reappearOnQuit && !holdsBypass) || (checkPermissionOnQuit && !mayVanish));
    }

    /**
     * A player made visible as they quit keeps their real quit message, so the leave looks normal, unless
     * {@code reappear-on-quit-hide-message} is on.
     */
    public static boolean hideQuitMessage(boolean vanished, boolean hideRealJoinQuit, boolean forcedReappear,
                                          boolean reappearOnQuitHideMessage) {
        return vanished && hideRealJoinQuit && (!forcedReappear || reappearOnQuitHideMessage);
    }

    public static boolean reappearOnWorldChange(boolean vanished, boolean reappearOnWorldChange,
                                                boolean checkPermissionOnWorldChange, boolean mayVanish) {
        return vanished && (reappearOnWorldChange || (checkPermissionOnWorldChange && !mayVanish));
    }
}
```

- [ ] Run the same command and expect PASS, 19 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add join, quit and world-change decisions`

---

## Task 5: The vanish service

**Files:**
- Create: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/storage/VanishStateStore.java`
- Modify: `.../paper/storage/VanishStateRepository.java` (implements `VanishStateStore`; `@Override` on its four methods)
- Create in `.../paper/vanish/`: `VanishSteps.java`, `VanishService.java`
- Test: `platform/paper-plugin/src/test/java/com/minecraftcitiesnetwork/vanish/paper/vanish/RecordingSteps.java`, `.../vanish/FakeStateStore.java`, `.../vanish/VanishServiceTest.java`

**Interfaces:**
- `VanishStateStore`: the four `VanishStateRepository` methods from plan 1
- `VanishSteps`: as below
- `VanishService(VanishedPlayers, VisibilityRegistry, VisibilityChecker, VanishStateStore, VanishSteps, BooleanSupplier defaultItemPickups, Executor mainThread, Logger)`
- `CompletableFuture<VanishChange> vanish(UUID target, @Nullable String actorName, boolean silent)`
- `CompletableFuture<VanishChange> reappear(UUID target, @Nullable String actorName, boolean silent)`
- `CompletableFuture<VanishChange> setOffline(UUID target, String name, boolean vanishing, @Nullable String actorName)`
- `void applyJoin(UUID joining)`, `void recheckAll()`, `void recheckTarget(UUID target)`, `void revealAllForShutdown()`

`vanish`, `reappear`, `setOffline`, `applyJoin` and the rechecks run on the main thread. Their futures complete on `mainThread` once the database write finishes.

- [ ] Write the test fakes and the failing test.

`FakeStateStore.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateEntity;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateStore;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/** Saves into a map; set {@link #failWrites} to make every write fail. */
final class FakeStateStore implements VanishStateStore {

    final Map<UUID, Boolean> saved = new HashMap<>();
    boolean failWrites;

    @Override
    public @NotNull CompletableFuture<Optional<VanishStateEntity>> find(@NotNull UUID player) {
        return CompletableFuture.completedFuture(Optional.empty());
    }

    @Override
    public @NotNull CompletableFuture<Set<UUID>> vanishedPlayers() {
        Set<UUID> vanished = new HashSet<>();
        this.saved.forEach((player, isVanished) -> {
            if (isVanished) {
                vanished.add(player);
            }
        });
        return CompletableFuture.completedFuture(Set.copyOf(vanished));
    }

    @Override
    public @NotNull CompletableFuture<Void> saveVanished(@NotNull UUID player, boolean vanished, boolean defaultItemPickups) {
        if (this.failWrites) {
            return CompletableFuture.failedFuture(new IllegalStateException("disk full"));
        }
        this.saved.put(player, vanished);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public @NotNull CompletableFuture<Void> saveItemPickups(@NotNull UUID player, boolean itemPickups, boolean defaultVanished) {
        return this.failWrites
                ? CompletableFuture.failedFuture(new IllegalStateException("disk full"))
                : CompletableFuture.completedFuture(null);
    }
}
```

`RecordingSteps.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Records each step as a line of text. A hide records whether the registry already held the pair, which
 * is how the tests check the registry-before-hide rule.
 */
final class RecordingSteps implements VanishSteps {

    final List<String> calls = new ArrayList<>();
    boolean cancelHide;
    boolean cancelShow;
    boolean cancelStateChange;
    @Nullable Boolean silentOverride;

    private final List<UUID> online = new ArrayList<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final VisibilityRegistry registry;

    RecordingSteps(@NotNull VisibilityRegistry registry) {
        this.registry = registry;
    }

    void addOnline(@NotNull UUID player, @NotNull String name) {
        this.online.add(player);
        this.names.put(player, name);
    }

    private @NotNull String name(@NotNull UUID player) {
        return this.names.getOrDefault(player, player.toString());
    }

    @Override
    public @NotNull Optional<Boolean> callHideEvent(@NotNull UUID target, boolean silent) {
        this.calls.add("hideEvent " + name(target));
        return this.cancelHide ? Optional.empty() : Optional.of(this.silentOverride != null ? this.silentOverride : silent);
    }

    @Override
    public @NotNull Optional<Boolean> callShowEvent(@NotNull UUID target, boolean silent) {
        this.calls.add("showEvent " + name(target));
        return this.cancelShow ? Optional.empty() : Optional.of(this.silentOverride != null ? this.silentOverride : silent);
    }

    @Override
    public boolean callStateChangeEvent(@NotNull UUID target, @NotNull String name, boolean vanishing,
                                        @Nullable String cause) {
        this.calls.add("stateChange " + name + " " + vanishing + " " + cause);
        return !this.cancelStateChange;
    }

    @Override
    public @NotNull String nameOf(@NotNull UUID target) {
        return name(target);
    }

    @Override
    public @NotNull Collection<UUID> onlinePlayers() {
        return List.copyOf(this.online);
    }

    @Override
    public void setVanishedMetadata(@NotNull UUID target, boolean vanished) {
        this.calls.add("metadata " + name(target) + " " + vanished);
    }

    @Override
    public void hide(@NotNull UUID viewer, @NotNull UUID target) {
        this.calls.add("hide " + name(viewer) + " " + name(target)
                + (this.registry.isHidden(viewer, target) ? " registered" : " unregistered"));
    }

    @Override
    public void show(@NotNull UUID viewer, @NotNull UUID target) {
        this.calls.add("show " + name(viewer) + " " + name(target)
                + (this.registry.isHidden(viewer, target) ? " registered" : " unregistered"));
    }

    @Override
    public void applyVanishEffects(@NotNull UUID target) {
        this.calls.add("vanishEffects " + name(target));
    }

    @Override
    public void applyReappearEffects(@NotNull UUID target) {
        this.calls.add("reappearEffects " + name(target));
    }

    @Override
    public void removeTransientEffects(@NotNull UUID target) {
        this.calls.add("removeTransientEffects " + name(target));
    }

    @Override
    public void notifyVanished(@NotNull UUID target, @Nullable String actorName, boolean silent) {
        this.calls.add("notifyVanished " + name(target) + " " + actorName + " " + silent);
    }

    @Override
    public void notifyReappeared(@NotNull UUID target, @Nullable String actorName) {
        this.calls.add("notifyReappeared " + name(target) + " " + actorName);
    }

    @Override
    public void notifyStorageError(@NotNull UUID target) {
        this.calls.add("notifyStorageError " + name(target));
    }

    @Override
    public void callPostHide(@NotNull UUID target, boolean silent) {
        this.calls.add("postHide " + name(target) + " " + silent);
    }

    @Override
    public void callPostShow(@NotNull UUID target, boolean silent) {
        this.calls.add("postShow " + name(target) + " " + silent);
    }
}
```

`VanishServiceTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityPolicy;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VanishServiceTest {

    static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    static final UUID STAFF = UUID.fromString("00000000-0000-0000-0000-00000000000c");
    static final UUID DANA = UUID.fromString("00000000-0000-0000-0000-00000000000d");

    private final VanishedPlayers vanished = new VanishedPlayers();
    private final Sessions sessions = new Sessions();
    private final VisibilityRegistry registry = new VisibilityRegistry();
    private final FakeStateStore store = new FakeStateStore();
    private final RecordingSteps steps = new RecordingSteps(this.registry);
    private VanishService service;

    static Session session(boolean holdsSee) {
        return new Session(new PlayerAccess(true, 1, new ViewerAccess(holdsSee, holdsSee ? 1 : 0)), false);
    }

    @BeforeEach
    void startServer() {
        for (UUID player : List.of(ALEX, BOB, STAFF)) {
            this.vanished.markOnline(player);
        }
        this.steps.addOnline(ALEX, "Alex");
        this.steps.addOnline(BOB, "Bob");
        this.steps.addOnline(STAFF, "Staff");
        this.sessions.put(ALEX, session(false));
        this.sessions.put(BOB, session(false));
        this.sessions.put(STAFF, session(true));
        VisibilityChecker checker = new VisibilityChecker(this.vanished, this.sessions, () -> new VisibilityPolicy(false, true));
        this.service = new VanishService(this.vanished, this.registry, checker, this.store, this.steps, () -> false,
                Runnable::run, Logger.getLogger(VanishServiceTest.class.getName()));
    }

    private boolean anyCallStartsWith(String prefix) {
        return this.steps.calls.stream().anyMatch(call -> call.startsWith(prefix));
    }

    @Test
    void vanishingHidesThePlayerFromViewersWhoCannotSeeThemOnly() {
        Assertions.assertEquals(new VanishChange.Changed(), this.service.vanish(ALEX, null, false).join());
        Assertions.assertTrue(this.vanished.isVanished(ALEX));
        Assertions.assertTrue(this.registry.isHidden(BOB, ALEX));
        Assertions.assertFalse(this.registry.isHidden(STAFF, ALEX));
        Assertions.assertFalse(anyCallStartsWith("hide Staff"));
        Assertions.assertEquals(Boolean.TRUE, this.store.saved.get(ALEX));
    }

    @Test
    void theRegistryHoldsEachPairBeforeThePlayerIsHidden() {
        this.service.vanish(ALEX, null, false).join();
        Assertions.assertTrue(this.steps.calls.contains("hide Bob Alex registered"));
        Assertions.assertFalse(this.steps.calls.stream().anyMatch(call -> call.startsWith("hide ") && call.endsWith("unregistered")));
    }

    @Test
    void anAlreadyVanishedPlayerIsLeftAlone() {
        this.vanished.setVanished(ALEX, true);
        Assertions.assertEquals(new VanishChange.AlreadyInState(), this.service.vanish(ALEX, null, false).join());
        Assertions.assertEquals(List.of(), this.steps.calls);
    }

    @Test
    void aCancelledHideEventChangesNothing() {
        this.steps.cancelHide = true;
        Assertions.assertEquals(new VanishChange.Cancelled(), this.service.vanish(ALEX, null, false).join());
        Assertions.assertFalse(this.vanished.isVanished(ALEX));
        Assertions.assertEquals(List.of("hideEvent Alex"), this.steps.calls);
        Assertions.assertTrue(this.store.saved.isEmpty());
    }

    @Test
    void aCancelledStateChangeEventChangesNothing() {
        this.steps.cancelStateChange = true;
        Assertions.assertEquals(new VanishChange.Cancelled(), this.service.vanish(ALEX, null, false).join());
        Assertions.assertFalse(this.vanished.isVanished(ALEX));
        Assertions.assertFalse(anyCallStartsWith("hide "));
    }

    @Test
    void theStateChangeEventNamesWhoeverMadeTheChange() {
        this.service.vanish(ALEX, "Bob", false).join();
        Assertions.assertTrue(this.steps.calls.contains("stateChange Alex true Bob"));
        Assertions.assertTrue(this.steps.calls.contains("notifyVanished Alex Bob false"));
    }

    @Test
    void aListenerCanMakeTheVanishSilent() {
        this.steps.silentOverride = true;
        this.service.vanish(ALEX, null, false).join();
        Assertions.assertTrue(this.steps.calls.contains("notifyVanished Alex null true"));
        Assertions.assertEquals("postHide Alex true", this.steps.calls.getLast());
    }

    @Test
    void aFailedSaveMakesThePlayerVisibleAgain() {
        this.store.failWrites = true;
        Assertions.assertEquals(new VanishChange.StorageFailed(), this.service.vanish(ALEX, null, false).join());
        Assertions.assertFalse(this.vanished.isVanished(ALEX));
        Assertions.assertFalse(this.registry.isHidden(BOB, ALEX));
        Assertions.assertTrue(this.steps.calls.contains("show Bob Alex unregistered"));
        Assertions.assertTrue(this.steps.calls.contains("reappearEffects Alex"));
        Assertions.assertEquals("notifyStorageError Alex", this.steps.calls.getLast());
    }

    @Test
    void reappearingShowsThePlayerAndSaves() {
        this.service.vanish(ALEX, null, false).join();
        this.steps.calls.clear();
        Assertions.assertEquals(new VanishChange.Changed(), this.service.reappear(ALEX, null, false).join());
        Assertions.assertFalse(this.vanished.isVanished(ALEX));
        Assertions.assertFalse(this.registry.isHidden(BOB, ALEX));
        Assertions.assertTrue(this.steps.calls.contains("show Bob Alex unregistered"));
        Assertions.assertTrue(this.steps.calls.contains("stateChange Alex false null"));
        Assertions.assertEquals(Boolean.FALSE, this.store.saved.get(ALEX));
        Assertions.assertEquals("postShow Alex false", this.steps.calls.getLast());
    }

    @Test
    void aCancelledShowEventKeepsThePlayerVanished() {
        this.service.vanish(ALEX, null, false).join();
        this.steps.cancelShow = true;
        Assertions.assertEquals(new VanishChange.Cancelled(), this.service.reappear(ALEX, null, false).join());
        Assertions.assertTrue(this.vanished.isVanished(ALEX));
        Assertions.assertTrue(this.registry.isHidden(BOB, ALEX));
    }

    @Test
    void aFailedSaveOnReappearLeavesThePlayerVisible() {
        this.service.vanish(ALEX, null, false).join();
        this.store.failWrites = true;
        Assertions.assertEquals(new VanishChange.StorageFailed(), this.service.reappear(ALEX, null, false).join());
        Assertions.assertFalse(this.vanished.isVanished(ALEX));
        Assertions.assertTrue(this.steps.calls.contains("notifyStorageError Alex"));
    }

    @Test
    void reappearingAVisiblePlayerIsLeftAlone() {
        Assertions.assertEquals(new VanishChange.AlreadyInState(), this.service.reappear(ALEX, null, false).join());
    }

    @Test
    void anOfflinePlayerOnlyHasTheirStateChanged() {
        UUID offline = UUID.fromString("00000000-0000-0000-0000-0000000000ff");
        Assertions.assertEquals(new VanishChange.Changed(), this.service.setOffline(offline, "Casey", true, "Console").join());
        Assertions.assertTrue(this.vanished.isVanished(offline));
        Assertions.assertEquals(Boolean.TRUE, this.store.saved.get(offline));
        Assertions.assertEquals(List.of("stateChange Casey true Console"), this.steps.calls);
    }

    @Test
    void aFailedOfflineSaveRevertsTheState() {
        UUID offline = UUID.fromString("00000000-0000-0000-0000-0000000000ff");
        this.store.failWrites = true;
        Assertions.assertEquals(new VanishChange.StorageFailed(), this.service.setOffline(offline, "Casey", true, null).join());
        Assertions.assertFalse(this.vanished.isVanished(offline));
    }

    @Test
    void aJoiningPlayerIsHiddenFromVanishedPlayersTheyCannotSee() {
        this.service.vanish(ALEX, null, false).join();
        this.steps.addOnline(DANA, "Dana");
        this.sessions.put(DANA, session(false));
        this.vanished.markOnline(DANA);
        this.service.applyJoin(DANA);
        Assertions.assertTrue(this.registry.isHidden(DANA, ALEX));
        Assertions.assertTrue(this.steps.calls.contains("hide Dana Alex registered"));
    }

    @Test
    void aJoiningVanishedPlayerIsHiddenFromViewersWhoCannotSeeThem() {
        this.steps.addOnline(DANA, "Dana");
        this.sessions.put(DANA, session(false));
        this.vanished.markOnline(DANA);
        this.vanished.setVanished(DANA, true);
        this.service.applyJoin(DANA);
        Assertions.assertTrue(this.registry.isHidden(BOB, DANA));
        Assertions.assertFalse(this.registry.isHidden(STAFF, DANA));
        Assertions.assertTrue(this.steps.calls.contains("metadata Dana true"));
    }

    @Test
    void recheckingShowsAPlayerToAViewerWhoGainedSee() {
        this.service.vanish(ALEX, null, false).join();
        this.sessions.put(BOB, session(true));
        this.service.recheckAll();
        Assertions.assertFalse(this.registry.isHidden(BOB, ALEX));
        Assertions.assertTrue(this.steps.calls.contains("show Bob Alex unregistered"));
    }

    @Test
    void recheckingHidesAPlayerFromAViewerWhoLostSee() {
        this.service.vanish(ALEX, null, false).join();
        this.sessions.put(STAFF, session(false));
        this.service.recheckTarget(ALEX);
        Assertions.assertTrue(this.registry.isHidden(STAFF, ALEX));
    }

    @Test
    void shutdownShowsEveryHiddenPair() {
        this.service.vanish(ALEX, null, false).join();
        this.steps.calls.clear();
        this.service.revealAllForShutdown();
        Assertions.assertTrue(anyCallStartsWith("show Bob Alex"));
        Assertions.assertTrue(this.steps.calls.contains("removeTransientEffects Alex"));
        Assertions.assertTrue(this.registry.nobodyHidden());
    }
}
```

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*VanishServiceTest"`. Expect FAIL: `VanishSteps`, `VanishService` and `VanishStateStore` do not exist.
- [ ] Implement.

`storage/VanishStateStore.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.storage;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/** Saved vanish state. Futures complete off the main thread; a failure completes them exceptionally. */
public interface VanishStateStore {

    @NotNull CompletableFuture<Optional<VanishStateEntity>> find(@NotNull UUID player);

    @NotNull CompletableFuture<Set<UUID>> vanishedPlayers();

    @NotNull CompletableFuture<Void> saveVanished(@NotNull UUID player, boolean vanished, boolean defaultItemPickups);

    @NotNull CompletableFuture<Void> saveItemPickups(@NotNull UUID player, boolean itemPickups, boolean defaultVanished);
}
```

In `VanishStateRepository.java`, change the declaration to `public final class VanishStateRepository implements VanishStateStore` and add `@Override` to `find`, `vanishedPlayers`, `saveVanished` and `saveItemPickups`.

`vanish/VanishSteps.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.vanish;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The server-facing steps of vanishing, one method each, so {@link VanishService}'s order and rules test
 * without a server. Every method runs on the main thread and does nothing for a player who is offline.
 */
public interface VanishSteps {

    /** @return the silent flag after listeners, or empty if a listener cancelled */
    @NotNull Optional<Boolean> callHideEvent(@NotNull UUID target, boolean silent);

    /** @return the silent flag after listeners, or empty if a listener cancelled */
    @NotNull Optional<Boolean> callShowEvent(@NotNull UUID target, boolean silent);

    /** @return true if no listener cancelled */
    boolean callStateChangeEvent(@NotNull UUID target, @NotNull String name, boolean vanishing, @Nullable String cause);

    /** The online player's name, or the UUID as text if they are offline. */
    @NotNull String nameOf(@NotNull UUID target);

    @NotNull Collection<UUID> onlinePlayers();

    void setVanishedMetadata(@NotNull UUID target, boolean vanished);

    void hide(@NotNull UUID viewer, @NotNull UUID target);

    void show(@NotNull UUID viewer, @NotNull UUID target);

    /** Flight, collision, no-push team, game mode, sleeping and mob targets: spec section 5 steps 6 to 10. */
    void applyVanishEffects(@NotNull UUID target);

    /** Team, collision, sleeping, game mode and flight: spec section 5 reappear steps 5, 8 and 9. */
    void applyReappearEffects(@NotNull UUID target);

    /** Undoes effects that must not outlive the plugin: team, collision, sleeping, metadata. */
    void removeTransientEffects(@NotNull UUID target);

    void notifyVanished(@NotNull UUID target, @Nullable String actorName, boolean silent);

    void notifyReappeared(@NotNull UUID target, @Nullable String actorName);

    void notifyStorageError(@NotNull UUID target);

    void callPostHide(@NotNull UUID target, boolean silent);

    void callPostShow(@NotNull UUID target, boolean silent);
}
```

`vanish/VanishService.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateStore;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The only code that changes vanish state. Every method runs on the main thread; returned futures
 * complete on the main thread once the database write has finished.
 */
public final class VanishService {

    private final VanishedPlayers vanished;
    private final VisibilityRegistry registry;
    private final VisibilityChecker checker;
    private final VanishStateStore store;
    private final VanishSteps steps;
    private final BooleanSupplier defaultItemPickups;
    private final Executor mainThread;
    private final Logger logger;

    public VanishService(@NotNull VanishedPlayers vanished, @NotNull VisibilityRegistry registry,
                         @NotNull VisibilityChecker checker, @NotNull VanishStateStore store, @NotNull VanishSteps steps,
                         @NotNull BooleanSupplier defaultItemPickups, @NotNull Executor mainThread,
                         @NotNull Logger logger) {
        this.vanished = vanished;
        this.registry = registry;
        this.checker = checker;
        this.store = store;
        this.steps = steps;
        this.defaultItemPickups = defaultItemPickups;
        this.mainThread = mainThread;
        this.logger = logger;
    }

    /** Vanishes an online player, in the order of spec section 5. */
    public @NotNull CompletableFuture<VanishChange> vanish(@NotNull UUID target, @Nullable String actorName, boolean silent) {
        if (this.vanished.isVanished(target)) {
            return done(new VanishChange.AlreadyInState());
        }
        Optional<Boolean> finalSilent = this.steps.callHideEvent(target, silent);
        if (finalSilent.isEmpty()) {
            return done(new VanishChange.Cancelled());
        }
        String name = this.steps.nameOf(target);
        if (!this.steps.callStateChangeEvent(target, name, true, actorName)) {
            return done(new VanishChange.Cancelled());
        }
        this.vanished.setVanished(target, true);
        CompletableFuture<Void> write = this.store.saveVanished(target, true, this.defaultItemPickups.getAsBoolean());
        this.steps.setVanishedMetadata(target, true);
        hideFromViewersWhoCannotSee(target, name);
        this.steps.applyVanishEffects(target);
        this.steps.notifyVanished(target, actorName, finalSilent.get());
        this.steps.callPostHide(target, finalSilent.get());
        return write.handleAsync((ignored, failure) -> {
            if (failure == null) {
                return new VanishChange.Changed();
            }
            this.logger.log(Level.SEVERE, "Could not save that " + name + " vanished; making them visible again.", failure);
            if (this.vanished.isVanished(target)) {
                revealAfterFailedSave(target);
            }
            return new VanishChange.StorageFailed();
        }, this.mainThread);
    }

    /** Makes an online vanished player visible, in the order of spec section 5. */
    public @NotNull CompletableFuture<VanishChange> reappear(@NotNull UUID target, @Nullable String actorName, boolean silent) {
        if (!this.vanished.isVanished(target)) {
            return done(new VanishChange.AlreadyInState());
        }
        Optional<Boolean> finalSilent = this.steps.callShowEvent(target, silent);
        if (finalSilent.isEmpty()) {
            return done(new VanishChange.Cancelled());
        }
        String name = this.steps.nameOf(target);
        if (!this.steps.callStateChangeEvent(target, name, false, actorName)) {
            return done(new VanishChange.Cancelled());
        }
        this.steps.setVanishedMetadata(target, false);
        showToEveryone(target);
        this.steps.applyReappearEffects(target);
        this.vanished.setVanished(target, false);
        CompletableFuture<Void> write = this.store.saveVanished(target, false, this.defaultItemPickups.getAsBoolean());
        this.steps.notifyReappeared(target, actorName);
        this.steps.callPostShow(target, finalSilent.get());
        return write.handleAsync((ignored, failure) -> {
            if (failure == null) {
                return new VanishChange.Changed();
            }
            // Staying visible is the safer failure, so the reappear stands.
            this.logger.log(Level.SEVERE, "Could not save that " + name + " reappeared.", failure);
            this.steps.notifyStorageError(target);
            return new VanishChange.StorageFailed();
        }, this.mainThread);
    }

    /** Changes an offline player's saved state only. */
    public @NotNull CompletableFuture<VanishChange> setOffline(@NotNull UUID target, @NotNull String name, boolean vanishing,
                                                               @Nullable String actorName) {
        if (this.vanished.isVanished(target) == vanishing) {
            return done(new VanishChange.AlreadyInState());
        }
        if (!this.steps.callStateChangeEvent(target, name, vanishing, actorName)) {
            return done(new VanishChange.Cancelled());
        }
        this.vanished.setVanished(target, vanishing);
        return this.store.saveVanished(target, vanishing, this.defaultItemPickups.getAsBoolean())
                .handleAsync((ignored, failure) -> {
                    if (failure == null) {
                        return new VanishChange.Changed();
                    }
                    this.logger.log(Level.SEVERE, "Could not save " + name + "'s vanish state.", failure);
                    this.vanished.setVanished(target, !vanishing);
                    return new VanishChange.StorageFailed();
                }, this.mainThread);
    }

    /** For a player who just joined, after their session and vanish state are set. */
    public void applyJoin(@NotNull UUID joining) {
        if (this.vanished.isVanished(joining)) {
            this.steps.setVanishedMetadata(joining, true);
            hideFromViewersWhoCannotSee(joining, this.steps.nameOf(joining));
        }
        for (UUID target : this.vanished.onlineVanished()) {
            if (!target.equals(joining) && !this.checker.canSee(joining, target)) {
                this.registry.hide(joining, target, this.steps.nameOf(target));
                this.steps.hide(joining, target);
            }
        }
    }

    /** After a reload: brings every online pair in line with the current levels and settings. */
    public void recheckAll() {
        for (UUID target : this.steps.onlinePlayers()) {
            recheckTarget(target);
        }
    }

    /** Brings one target's pairs in line, for example after their use level changed. */
    public void recheckTarget(@NotNull UUID target) {
        Collection<UUID> online = this.steps.onlinePlayers();
        boolean targetVanished = this.vanished.isVanished(target);
        for (UUID viewer : online) {
            if (viewer.equals(target)) {
                continue;
            }
            boolean shouldHide = targetVanished && !this.checker.canSee(viewer, target);
            boolean hidden = this.registry.isHidden(viewer, target);
            if (shouldHide && !hidden) {
                this.registry.hide(viewer, target, this.steps.nameOf(target));
                this.steps.hide(viewer, target);
            } else if (!shouldHide && hidden) {
                this.registry.show(viewer, target);
                this.steps.show(viewer, target);
            }
        }
    }

    /** On disable: shows everyone to everyone. Vanish state stays saved and is restored on the next start. */
    public void revealAllForShutdown() {
        for (Map.Entry<UUID, Set<UUID>> pair : this.registry.snapshot().entrySet()) {
            for (UUID target : pair.getValue()) {
                this.steps.show(pair.getKey(), target);
            }
        }
        for (UUID target : this.vanished.onlineVanished()) {
            this.steps.removeTransientEffects(target);
        }
        this.registry.clear();
    }

    private void hideFromViewersWhoCannotSee(@NotNull UUID target, @NotNull String name) {
        for (UUID viewer : this.steps.onlinePlayers()) {
            if (!viewer.equals(target) && !this.checker.canSee(viewer, target)) {
                // The registry first: hidePlayer queues packets a network thread may send later.
                this.registry.hide(viewer, target, name);
                this.steps.hide(viewer, target);
            }
        }
    }

    private void showToEveryone(@NotNull UUID target) {
        for (UUID viewer : this.steps.onlinePlayers()) {
            if (this.registry.isHidden(viewer, target)) {
                this.registry.show(viewer, target);
                this.steps.show(viewer, target);
            }
        }
    }

    /** No events: a listener must not be able to keep an unsaved vanish in place. */
    private void revealAfterFailedSave(@NotNull UUID target) {
        this.vanished.setVanished(target, false);
        this.steps.setVanishedMetadata(target, false);
        showToEveryone(target);
        this.steps.applyReappearEffects(target);
        this.steps.notifyStorageError(target);
    }

    private static @NotNull CompletableFuture<VanishChange> done(@NotNull VanishChange change) {
        return CompletableFuture.completedFuture(change);
    }
}
```

- [ ] Run the same command and expect PASS, 19 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add the vanish service`

---

## Task 6: The API service and reload

**Files:**
- Create: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/vanish/VanishApiService.java`
- Create: `.../paper/reload/ReloadService.java`, `.../paper/reload/ReloadResult.java`
- Modify: `.../paper/message/MessagesLoader.java` (add `read`)
- Test: `platform/paper-plugin/src/test/java/.../paper/vanish/VanishApiServiceTest.java`, `.../paper/reload/ReloadServiceTest.java`

**Interfaces:**
- `VanishApiService(VanishedPlayers, VisibilityChecker, Sessions, VanishService, Predicate<UUID> isOnline, Supplier<PlayerNames> names, Executor mainThread, BooleanSupplier isMainThread) implements VanishApi`
- `static ConfigurationNode MessagesLoader.read(Path dataFolder, Logger logger) throws IOException`
- `ReloadService(Loader<VanishSettings>, Loader<ConfigurationNode>, AtomicReference<VanishSettings>, MessageContainer, Runnable applyOnMainThread, Executor ioExecutor, Executor mainThread, Logger, LongSupplier nanoTime)`
- `CompletableFuture<ReloadResult> reload()`; `sealed interface ReloadResult` with `Reloaded(long millis)` and `Failed()`

- [ ] Write the failing tests.

`VanishApiServiceTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.ViewerAccess;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityPolicy;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.names.ServerCachePlayerNames;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VanishApiServiceTest {

    private static final UUID ALEX = VanishServiceTest.ALEX;
    private static final UUID BOB = VanishServiceTest.BOB;
    private static final UUID CASEY = UUID.fromString("00000000-0000-0000-0000-0000000000ff");

    private final VanishedPlayers vanished = new VanishedPlayers();
    private final Sessions sessions = new Sessions();
    private final VisibilityRegistry registry = new VisibilityRegistry();
    private final FakeStateStore store = new FakeStateStore();
    private final RecordingSteps steps = new RecordingSteps(this.registry);
    private final AtomicBoolean onMainThread = new AtomicBoolean(true);
    private final AtomicBoolean layers = new AtomicBoolean(false);
    private VanishApiService api;

    @BeforeEach
    void startServer() {
        this.steps.addOnline(ALEX, "Alex");
        this.steps.addOnline(BOB, "Bob");
        this.vanished.markOnline(ALEX);
        this.vanished.markOnline(BOB);
        this.sessions.put(ALEX, VanishServiceTest.session(false));
        this.sessions.put(BOB, VanishServiceTest.session(false));
        VisibilityChecker checker = new VisibilityChecker(this.vanished, this.sessions,
                () -> new VisibilityPolicy(this.layers.get(), true));
        VanishService service = new VanishService(this.vanished, this.registry, checker, this.store, this.steps,
                () -> false, Runnable::run, Logger.getLogger(VanishApiServiceTest.class.getName()));
        ServerCachePlayerNames names = new ServerCachePlayerNames(name -> Optional.empty(),
                id -> id.equals(CASEY) ? Optional.of("Casey") : Optional.empty());
        this.api = new VanishApiService(this.vanished, checker, this.sessions, service, Set.of(ALEX, BOB)::contains,
                () -> names, Runnable::run, this.onMainThread::get);
    }

    @Test
    void vanishingAnOnlinePlayerRunsTheFullSequence() {
        Assertions.assertEquals(new VanishChange.Changed(), this.api.vanish(ALEX, false).join());
        Assertions.assertTrue(this.api.isVanished(ALEX));
        Assertions.assertEquals(Set.of(ALEX), this.api.onlineVanishedPlayers());
        Assertions.assertFalse(this.api.canSee(BOB, ALEX));
    }

    @Test
    void vanishingAnOfflinePlayerOnlyChangesTheirStateUnderTheirName() {
        Assertions.assertEquals(new VanishChange.Changed(), this.api.vanish(CASEY, false).join());
        Assertions.assertEquals(Set.of(CASEY), this.api.vanishedPlayers());
        Assertions.assertTrue(this.steps.calls.contains("stateChange Casey true null"));
    }

    @Test
    void reappearingThroughTheApiShowsThePlayer() {
        this.api.vanish(ALEX, false).join();
        Assertions.assertEquals(new VanishChange.Changed(), this.api.reappear(ALEX, true).join());
        Assertions.assertTrue(this.api.canSee(BOB, ALEX));
    }

    @Test
    void anOfflineViewerCannotSeeAVanishedPlayer() {
        this.api.vanish(ALEX, false).join();
        Assertions.assertFalse(this.api.canSee(CASEY, ALEX));
    }

    @Test
    void levelsAreKnownOnlyForOnlinePlayers() {
        Assertions.assertEquals(OptionalInt.of(1), this.api.useLevel(ALEX));
        Assertions.assertEquals(OptionalInt.of(0), this.api.seeLevel(ALEX));
        Assertions.assertEquals(OptionalInt.empty(), this.api.useLevel(CASEY));
    }

    @Test
    void settingAUseLevelRechecksWhoCanSeeThePlayer() {
        this.layers.set(true);
        this.sessions.update(BOB, session -> new Session(new PlayerAccess(true, 1, new ViewerAccess(true, 3)), false));
        this.api.vanish(ALEX, false).join();
        Assertions.assertTrue(this.api.canSee(BOB, ALEX));
        this.api.setUseLevel(ALEX, 4);
        Assertions.assertFalse(this.api.canSee(BOB, ALEX));
        Assertions.assertTrue(this.registry.isHidden(BOB, ALEX));
    }

    @Test
    void settingAUseLevelIsRefusedOffTheMainThreadForOfflinePlayersAndBelowOne() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.api.setUseLevel(ALEX, 0));
        Assertions.assertThrows(IllegalStateException.class, () -> this.api.setUseLevel(CASEY, 2));
        this.onMainThread.set(false);
        Assertions.assertThrows(IllegalStateException.class, () -> this.api.setUseLevel(ALEX, 2));
    }
}
```

`ReloadServiceTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.reload;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.message.MessagesLoader;
import com.minecraftcitiesnetwork.vanish.paper.settings.SettingsLoader;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.spongepowered.configurate.ConfigurationNode;

class ReloadServiceTest {

    private static final Logger LOGGER = Logger.getLogger(ReloadServiceTest.class.getName());
    private static final long FIVE_MILLIS = 5_000_000L;

    @TempDir
    Path dataFolder;

    private final AtomicReference<VanishSettings> settings = new AtomicReference<>();
    private final MessageContainer messages = new MessageContainer();
    private final AtomicBoolean applied = new AtomicBoolean();
    private final AtomicLong clock = new AtomicLong();

    private ReloadService service(ReloadService.Loader<VanishSettings> settingsLoader,
                                  ReloadService.Loader<ConfigurationNode> messagesLoader) {
        return new ReloadService(settingsLoader, messagesLoader, this.settings, this.messages,
                () -> this.applied.set(true), Runnable::run, Runnable::run, LOGGER, () -> this.clock.getAndAdd(FIVE_MILLIS));
    }

    @Test
    void aSuccessfulReloadSwapsEverythingAndReportsTheTime() throws IOException {
        VanishSettings fresh = SettingsLoader.load(this.dataFolder, LOGGER);
        ConfigurationNode freshMessages = MessagesLoader.read(this.dataFolder, LOGGER);

        ReloadResult result = service(() -> fresh, () -> freshMessages).reload().join();

        Assertions.assertEquals(new ReloadResult.Reloaded(5), result);
        Assertions.assertSame(fresh, this.settings.get());
        Assertions.assertNotEquals(MessageKeys.COMMON_NO_PERMISSION,
                this.messages.miniMessageFormattedFor(MessageKeys.COMMON_NO_PERMISSION));
        Assertions.assertTrue(this.applied.get());
    }

    @Test
    void aFailedReloadKeepsTheOldSettingsAndMessages() throws IOException {
        VanishSettings old = SettingsLoader.load(this.dataFolder, LOGGER);
        this.settings.set(old);
        this.messages.setMessage(MessageKeys.COMMON_NO_PERMISSION, "old wording");

        ReloadResult result = service(() -> {
            throw new IOException("settings.yml has an invalid value");
        }, () -> MessagesLoader.read(this.dataFolder, LOGGER)).reload().join();

        Assertions.assertEquals(new ReloadResult.Failed(), result);
        Assertions.assertSame(old, this.settings.get());
        Assertions.assertEquals("old wording", this.messages.miniMessageFormattedFor(MessageKeys.COMMON_NO_PERMISSION));
        Assertions.assertFalse(this.applied.get());
    }
}
```

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*VanishApiServiceTest" --tests "*ReloadServiceTest"`. Expect FAIL: the classes and `MessagesLoader.read` do not exist.
- [ ] Implement.

In `MessagesLoader.java`, split loading from storing, and keep `load` for start-up:

```java
    /** Reads messages.yml with missing keys filled from the bundled file, without touching any container. */
    public static @NotNull ConfigurationNode read(@NotNull Path dataFolder, @NotNull Logger logger) throws IOException {
        ConfigFiles.LoadedFile file = ConfigFiles.load(dataFolder, FILE_NAME, logger);
        // The operator's node receives the merge, so their wording wins and the bundled file only
        // fills keys they lack. The merged node is never saved back to their file.
        file.operator().mergeFrom(file.bundled());
        return file.operator();
    }

    public static void load(@NotNull Path dataFolder, @NotNull Logger logger, @NotNull MessageContainer messages)
            throws IOException {
        messages.load(read(dataFolder, logger));
    }
```

Add `import org.spongepowered.configurate.ConfigurationNode;`.

`reload/ReloadResult.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.reload;

/** The outcome of {@code /vanish reload}. */
public sealed interface ReloadResult {

    record Reloaded(long millis) implements ReloadResult {
    }

    /** A file failed to load; the previous settings and messages stay in use. */
    record Failed() implements ReloadResult {
    }
}
```

`reload/ReloadService.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.reload;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;

/** Reads every file off the main thread, then swaps all at once on it. A failure changes nothing. */
public final class ReloadService {

    /** Reads one file. */
    @FunctionalInterface
    public interface Loader<T> {
        @NotNull T load() throws IOException;
    }

    private final Loader<VanishSettings> settingsLoader;
    private final Loader<ConfigurationNode> messagesLoader;
    private final AtomicReference<VanishSettings> settings;
    private final MessageContainer messages;
    private final Runnable applyOnMainThread;
    private final Executor ioExecutor;
    private final Executor mainThread;
    private final Logger logger;
    private final LongSupplier nanoTime;

    public ReloadService(@NotNull Loader<VanishSettings> settingsLoader, @NotNull Loader<ConfigurationNode> messagesLoader,
                         @NotNull AtomicReference<VanishSettings> settings, @NotNull MessageContainer messages,
                         @NotNull Runnable applyOnMainThread, @NotNull Executor ioExecutor, @NotNull Executor mainThread,
                         @NotNull Logger logger, @NotNull LongSupplier nanoTime) {
        this.settingsLoader = settingsLoader;
        this.messagesLoader = messagesLoader;
        this.settings = settings;
        this.messages = messages;
        this.applyOnMainThread = applyOnMainThread;
        this.ioExecutor = ioExecutor;
        this.mainThread = mainThread;
        this.logger = logger;
        this.nanoTime = nanoTime;
    }

    /** Completes on the main thread. */
    public @NotNull CompletableFuture<ReloadResult> reload() {
        long start = this.nanoTime.getAsLong();
        return CompletableFuture.supplyAsync(() -> {
            try {
                return new LoadedFiles(this.settingsLoader.load(), this.messagesLoader.load());
            } catch (IOException ex) {
                throw new CompletionException(ex);
            }
        }, this.ioExecutor).handleAsync((files, failure) -> {
            if (failure != null) {
                this.logger.log(Level.SEVERE, "Reload failed; the previous settings and messages stay in use.", failure);
                return new ReloadResult.Failed();
            }
            this.settings.set(files.settings());
            this.messages.load(files.messages());
            this.applyOnMainThread.run();
            return new ReloadResult.Reloaded(TimeUnit.NANOSECONDS.toMillis(this.nanoTime.getAsLong() - start));
        }, this.mainThread);
    }

    private record LoadedFiles(@NotNull VanishSettings settings, @NotNull ConfigurationNode messages) {
    }
}
```

`vanish/VanishApiService.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.api.VanishApi;
import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.names.PlayerNames;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/** The {@link VanishApi} other plugins get from the {@code ServicesManager}. */
public final class VanishApiService implements VanishApi {

    private final VanishedPlayers vanished;
    private final VisibilityChecker checker;
    private final Sessions sessions;
    private final VanishService service;
    private final Predicate<UUID> isOnline;
    private final Supplier<PlayerNames> names;
    private final Executor mainThread;
    private final BooleanSupplier isMainThread;

    public VanishApiService(@NotNull VanishedPlayers vanished, @NotNull VisibilityChecker checker,
                            @NotNull Sessions sessions, @NotNull VanishService service,
                            @NotNull Predicate<UUID> isOnline, @NotNull Supplier<PlayerNames> names,
                            @NotNull Executor mainThread, @NotNull BooleanSupplier isMainThread) {
        this.vanished = vanished;
        this.checker = checker;
        this.sessions = sessions;
        this.service = service;
        this.isOnline = isOnline;
        this.names = names;
        this.mainThread = mainThread;
        this.isMainThread = isMainThread;
    }

    @Override
    public @NotNull Set<UUID> vanishedPlayers() {
        return this.vanished.all();
    }

    @Override
    public @NotNull Set<UUID> onlineVanishedPlayers() {
        return this.vanished.onlineVanished();
    }

    @Override
    public boolean isVanished(@NotNull UUID playerId) {
        return this.vanished.isVanished(playerId);
    }

    @Override
    public boolean canSee(@NotNull UUID viewerId, @NotNull UUID targetId) {
        return this.checker.canSee(viewerId, targetId);
    }

    @Override
    public @NotNull OptionalInt useLevel(@NotNull UUID playerId) {
        Session session = this.sessions.get(playerId);
        return session == null ? OptionalInt.empty() : OptionalInt.of(session.access().useLevel());
    }

    @Override
    public @NotNull OptionalInt seeLevel(@NotNull UUID playerId) {
        Session session = this.sessions.get(playerId);
        return session == null ? OptionalInt.empty() : OptionalInt.of(session.access().viewer().seeLevel());
    }

    @Override
    public @NotNull CompletableFuture<VanishChange> vanish(@NotNull UUID playerId, boolean silent) {
        return change(playerId, true, silent);
    }

    @Override
    public @NotNull CompletableFuture<VanishChange> reappear(@NotNull UUID playerId, boolean silent) {
        return change(playerId, false, silent);
    }

    @Override
    public void setUseLevel(@NotNull UUID playerId, int level) {
        if (level < 1) {
            throw new IllegalArgumentException("A use level must be at least 1, not " + level);
        }
        if (!this.isMainThread.getAsBoolean()) {
            throw new IllegalStateException("setUseLevel must be called on the main thread");
        }
        if (this.sessions.get(playerId) == null) {
            throw new IllegalStateException("Player " + playerId + " is not online");
        }
        this.sessions.update(playerId, session -> session.withUseLevel(level));
        this.service.recheckTarget(playerId);
    }

    private @NotNull CompletableFuture<VanishChange> change(@NotNull UUID playerId, boolean vanishing, boolean silent) {
        // Whether the player is online is decided on the main thread, where it cannot change underneath us.
        return CompletableFuture.supplyAsync(() -> this.isOnline.test(playerId), this.mainThread)
                .thenCompose(online -> {
                    if (online) {
                        return vanishing
                                ? this.service.vanish(playerId, null, silent)
                                : this.service.reappear(playerId, null, silent);
                    }
                    return this.names.get().nameOf(playerId)
                            .thenApply(name -> name.orElse(playerId.toString()))
                            .thenComposeAsync(name -> this.service.setOffline(playerId, name, vanishing, null), this.mainThread);
                });
    }
}
```

- [ ] Run the same command and expect PASS, 9 tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add the VanishApi service and reload`

---

## Task 7: Bukkit glue

This task's classes run only on a server: they call `Player`, `Scoreboard` and the scheduler. Their decisions come from the tested classes in Tasks 3 to 6. They are compiled and smoke-tested here, and driven by bots in plan 3. Report them as not covered by unit tests.

**Files:** create in `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/`:
- `vanish/PlayerEffects.java`, `vanish/BukkitVanishSteps.java`
- `listener/ConnectionListener.java`, `listener/JoinListener.java`, `listener/StaffNotices.java`, `listener/QuitListener.java`, `listener/WorldChangeListener.java`
- `permission/LevelPermissions.java`

**Interfaces:**
- `PlayerEffects(AtomicReference<VanishSettings>)`: `applyVanishEffects`, `applyJoinEffects`, `applyReappearEffects`, `removeTransientEffects`, `allowFlightOnVanish`, `applyGameMode(Player, GameModeRule)`, `addNoPushTeam`, `removeNoPushTeam`; all take a `Player`
- `BukkitVanishSteps(Plugin, Server, PlayerEffects, MessageContainer) implements VanishSteps`
- `JoinListener.adopt(Player)` for players already online at enable
- `LevelPermissions(PluginManager)`: `update(int maxLevel)`, `removeAll()`

- [ ] Implement `vanish/PlayerEffects.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.settings.GameModeRule;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.GameMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.jetbrains.annotations.NotNull;

/** The side effects of being vanished. Main thread only. */
public final class PlayerEffects {

    /** The no-push team, on whichever scoreboard the player is shown. */
    public static final String NO_PUSH_TEAM = "Vanished";

    private static final double MOB_TARGET_RADIUS = 64;

    private final AtomicReference<VanishSettings> settings;

    public PlayerEffects(@NotNull AtomicReference<VanishSettings> settings) {
        this.settings = settings;
    }

    public void applyVanishEffects(@NotNull Player player) {
        VanishSettings current = this.settings.get();
        allowFlightOnVanish(player);
        player.setCollidable(false);
        if (current.invisibility().disablePush()) {
            addNoPushTeam(player);
        }
        applyGameMode(player, current.gameplay().gamemode().onVanish());
        if (current.invisibility().setSleepingIgnored()) {
            player.setSleepingIgnored(true);
        }
        if (current.invisibility().disableMobTarget()) {
            clearMobTargets(player);
        }
    }

    /** At join; the team and game mode follow later, on the delays spec section 5 gives. */
    public void applyJoinEffects(@NotNull Player player) {
        player.setCollidable(false);
        allowFlightOnVanish(player);
        if (this.settings.get().invisibility().setSleepingIgnored()) {
            player.setSleepingIgnored(true);
        }
    }

    public void applyReappearEffects(@NotNull Player player) {
        removeTransientEffects(player);
        applyGameMode(player, this.settings.get().gameplay().gamemode().onReappear());
        handleFlightOnReappear(player);
    }

    public void removeTransientEffects(@NotNull Player player) {
        removeNoPushTeam(player);
        player.setCollidable(true);
        player.setSleepingIgnored(false);
    }

    public void allowFlightOnVanish(@NotNull Player player) {
        if (this.settings.get().gameplay().fly().enable() && player.hasPermission(Permissions.FLY)) {
            player.setAllowFlight(true);
        }
    }

    public void applyGameMode(@NotNull Player player, @NotNull GameModeRule rule) {
        String mode = rule.forWorld(player.getWorld().getName());
        if (GameModeRule.KEEP.equals(mode)) {
            return;
        }
        if (this.settings.get().gameplay().gamemode().requirePermission() && !player.hasPermission(Permissions.GAMEMODE)) {
            return;
        }
        player.setGameMode(GameMode.valueOf(mode));
    }

    public void addNoPushTeam(@NotNull Player player) {
        Scoreboard board = player.getScoreboard();
        Team team = board.getTeam(NO_PUSH_TEAM);
        if (team == null) {
            team = board.registerNewTeam(NO_PUSH_TEAM);
            team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        }
        team.addEntry(player.getName());
    }

    public void removeNoPushTeam(@NotNull Player player) {
        Team team = player.getScoreboard().getTeam(NO_PUSH_TEAM);
        if (team != null) {
            team.removeEntry(player.getName());
        }
    }

    private void handleFlightOnReappear(@NotNull Player player) {
        GameMode mode = player.getGameMode();
        if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR || player.hasPermission(Permissions.KEEP_FLY)) {
            return;
        }
        if (this.settings.get().gameplay().fly().disableOnReappear()) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
    }

    private static void clearMobTargets(@NotNull Player player) {
        for (Entity entity : player.getNearbyEntities(MOB_TARGET_RADIUS, MOB_TARGET_RADIUS, MOB_TARGET_RADIUS)) {
            if (entity instanceof Mob mob && player.equals(mob.getTarget())) {
                mob.setTarget(null);
            }
        }
    }
}
```

- [ ] Implement `vanish/BukkitVanishSteps.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.event.PlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PlayerVanishStateChangeEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** {@link VanishSteps} on a real server. Every step does nothing for a player who is offline. */
public final class BukkitVanishSteps implements VanishSteps {

    /** Other plugins check this metadata to tell whether a player is vanished. */
    public static final String METADATA_KEY = "vanished";

    private final Plugin plugin;
    private final Server server;
    private final PlayerEffects effects;
    private final MessageContainer messages;

    public BukkitVanishSteps(@NotNull Plugin plugin, @NotNull Server server, @NotNull PlayerEffects effects,
                             @NotNull MessageContainer messages) {
        this.plugin = plugin;
        this.server = server;
        this.effects = effects;
        this.messages = messages;
    }

    @Override
    public @NotNull Optional<Boolean> callHideEvent(@NotNull UUID target, boolean silent) {
        Player player = this.server.getPlayer(target);
        if (player == null) {
            return Optional.of(silent);
        }
        PlayerHideEvent event = new PlayerHideEvent(player, silent);
        return event.callEvent() ? Optional.of(event.isSilent()) : Optional.empty();
    }

    @Override
    public @NotNull Optional<Boolean> callShowEvent(@NotNull UUID target, boolean silent) {
        Player player = this.server.getPlayer(target);
        if (player == null) {
            return Optional.of(silent);
        }
        PlayerShowEvent event = new PlayerShowEvent(player, silent);
        return event.callEvent() ? Optional.of(event.isSilent()) : Optional.empty();
    }

    @Override
    public boolean callStateChangeEvent(@NotNull UUID target, @NotNull String name, boolean vanishing,
                                        @Nullable String cause) {
        return new PlayerVanishStateChangeEvent(target, name, vanishing, cause).callEvent();
    }

    @Override
    public @NotNull String nameOf(@NotNull UUID target) {
        Player player = this.server.getPlayer(target);
        return player == null ? target.toString() : player.getName();
    }

    @Override
    public @NotNull Collection<UUID> onlinePlayers() {
        return this.server.getOnlinePlayers().stream().map(Player::getUniqueId).toList();
    }

    @Override
    public void setVanishedMetadata(@NotNull UUID target, boolean vanished) {
        Player player = this.server.getPlayer(target);
        if (player == null) {
            return;
        }
        if (vanished) {
            player.setMetadata(METADATA_KEY, new FixedMetadataValue(this.plugin, true));
        } else {
            player.removeMetadata(METADATA_KEY, this.plugin);
        }
    }

    @Override
    public void hide(@NotNull UUID viewer, @NotNull UUID target) {
        Player viewing = this.server.getPlayer(viewer);
        Player hidden = this.server.getPlayer(target);
        if (viewing != null && hidden != null) {
            viewing.hidePlayer(this.plugin, hidden);
        }
    }

    @Override
    public void show(@NotNull UUID viewer, @NotNull UUID target) {
        Player viewing = this.server.getPlayer(viewer);
        Player shown = this.server.getPlayer(target);
        if (viewing != null && shown != null) {
            viewing.showPlayer(this.plugin, shown);
        }
    }

    @Override
    public void applyVanishEffects(@NotNull UUID target) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            this.effects.applyVanishEffects(player);
        }
    }

    @Override
    public void applyReappearEffects(@NotNull UUID target) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            this.effects.applyReappearEffects(player);
        }
    }

    @Override
    public void removeTransientEffects(@NotNull UUID target) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            this.effects.removeTransientEffects(player);
            player.removeMetadata(METADATA_KEY, this.plugin);
        }
    }

    @Override
    public void notifyVanished(@NotNull UUID target, @Nullable String actorName, boolean silent) {
        Player player = this.server.getPlayer(target);
        if (player == null) {
            return;
        }
        player.sendMessage(actorName == null
                ? this.messages.messageFor(MessageKeys.VANISH_VANISHED)
                : this.messages.messageFor(MessageKeys.VANISH_ON_BY_OTHER, MessageContainer.value("actor", actorName)));
        if (silent) {
            player.sendMessage(this.messages.messageFor(MessageKeys.VANISH_APPLIED_SILENT));
        }
    }

    @Override
    public void notifyReappeared(@NotNull UUID target, @Nullable String actorName) {
        Player player = this.server.getPlayer(target);
        if (player == null) {
            return;
        }
        player.sendMessage(actorName == null
                ? this.messages.messageFor(MessageKeys.VANISH_VISIBLE)
                : this.messages.messageFor(MessageKeys.VANISH_OFF_BY_OTHER, MessageContainer.value("actor", actorName)));
    }

    @Override
    public void notifyStorageError(@NotNull UUID target) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            player.sendMessage(this.messages.messageFor(MessageKeys.COMMON_STORAGE_ERROR));
        }
    }

    @Override
    public void callPostHide(@NotNull UUID target, boolean silent) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            new PostPlayerHideEvent(player, silent).callEvent();
        }
    }

    @Override
    public void callPostShow(@NotNull UUID target, boolean silent) {
        Player player = this.server.getPlayer(target);
        if (player != null) {
            new PostPlayerShowEvent(player, silent).callEvent();
        }
    }
}
```

- [ ] Implement `listener/ConnectionListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.listener;

import com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent;
import com.minecraftcitiesnetwork.vanish.core.join.PendingJoins;
import com.minecraftcitiesnetwork.vanish.core.join.PendingState;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateEntity;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateStore;
import io.papermc.paper.event.connection.configuration.AsyncPlayerConnectionConfigureEvent;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Reads a joining player's state while their connection is configuring. Paper runs this event on a
 * virtual thread per connection and holds the connection until handlers return, so waiting here blocks
 * neither the main thread nor a network thread.
 */
public final class ConnectionListener implements Listener {

    private static final long READ_TIMEOUT_SECONDS = 10;

    private final VanishStateStore store;
    private final PendingJoins pending;
    private final AtomicReference<VanishSettings> settings;
    private final Logger logger;

    public ConnectionListener(@NotNull VanishStateStore store, @NotNull PendingJoins pending,
                              @NotNull AtomicReference<VanishSettings> settings, @NotNull Logger logger) {
        this.store = store;
        this.pending = pending;
        this.settings = settings;
        this.logger = logger;
    }

    @EventHandler
    public void onConfigure(@NotNull AsyncPlayerConnectionConfigureEvent event) {
        UUID player = event.getConnection().getProfile().getId();
        if (player != null) {
            this.pending.put(player, read(player));
        }
    }

    @EventHandler
    public void onClose(@NotNull PlayerConnectionCloseEvent event) {
        this.pending.remove(event.getPlayerUniqueId());
    }

    private @NotNull PendingState read(@NotNull UUID player) {
        try {
            Optional<VanishStateEntity> row = this.store.find(player).get(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            boolean defaultPickups = this.settings.get().invisibility().defaultItemPickups();
            return new PendingState.Loaded(row.map(VanishStateEntity::vanished).orElse(false),
                    row.map(VanishStateEntity::itemPickups).orElse(defaultPickups));
        } catch (ExecutionException | TimeoutException ex) {
            this.logger.log(Level.WARNING, "Could not read the vanish state of " + player + "; failing closed.", ex);
            return new PendingState.Failed();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new PendingState.Failed();
        }
    }
}
```

- [ ] Implement `listener/JoinListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.listener;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.event.PlayerAutoVanishOnJoinEvent;
import com.minecraftcitiesnetwork.vanish.core.join.JoinDecision;
import com.minecraftcitiesnetwork.vanish.core.join.JoinFacts;
import com.minecraftcitiesnetwork.vanish.core.join.JoinOutcome;
import com.minecraftcitiesnetwork.vanish.core.join.PendingJoins;
import com.minecraftcitiesnetwork.vanish.core.join.PendingState;
import com.minecraftcitiesnetwork.vanish.core.permission.AccessResolver;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.permission.PlayerAccess;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.GameModeSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.MessageSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateStore;
import com.minecraftcitiesnetwork.vanish.paper.vanish.PlayerEffects;
import com.minecraftcitiesnetwork.vanish.paper.vanish.VanishService;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Applies a joining player's vanish state before Paper announces them: spec section 5, "Join". */
public final class JoinListener implements Listener {

    private static final long TEAM_DELAY_TICKS = 5;
    private static final long GAMEMODE_DELAY_TICKS = 1;

    private final Plugin plugin;
    private final AtomicReference<VanishSettings> settings;
    private final PendingJoins pending;
    private final Sessions sessions;
    private final VanishedPlayers vanished;
    private final VisibilityRegistry registry;
    private final VisibilityChecker checker;
    private final VanishService service;
    private final VanishStateStore store;
    private final PlayerEffects effects;
    private final MessageContainer messages;
    private final Logger logger;

    public JoinListener(@NotNull Plugin plugin, @NotNull AtomicReference<VanishSettings> settings,
                        @NotNull PendingJoins pending, @NotNull Sessions sessions, @NotNull VanishedPlayers vanished,
                        @NotNull VisibilityRegistry registry, @NotNull VisibilityChecker checker,
                        @NotNull VanishService service, @NotNull VanishStateStore store, @NotNull PlayerEffects effects,
                        @NotNull MessageContainer messages, @NotNull Logger logger) {
        this.plugin = plugin;
        this.settings = settings;
        this.pending = pending;
        this.sessions = sessions;
        this.vanished = vanished;
        this.registry = registry;
        this.checker = checker;
        this.service = service;
        this.store = store;
        this.effects = effects;
        this.messages = messages;
        this.logger = logger;
    }

    /** LOWEST, so the player is hidden before any other plugin's join handler and before Paper announces them. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void applyState(@NotNull PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        VanishSettings current = this.settings.get();
        PlayerAccess access = resolveAccess(player, current);
        PendingState pendingState = this.pending.take(id);
        JoinOutcome outcome = JoinDecision.decide(new JoinFacts(pendingState, access.mayVanish(),
                player.hasPermission(Permissions.JOIN_VANISHED), current.state().checkPermissionOnLogin(),
                current.state().autoVanishOnJoin()));
        boolean itemPickups = pendingState instanceof PendingState.Loaded loaded
                ? loaded.itemPickups()
                : current.invisibility().defaultItemPickups();

        this.sessions.put(id, new Session(access, itemPickups));
        this.vanished.markOnline(id);
        this.vanished.setVanished(id, outcome.vanished());
        this.registry.trackEntity(player.getEntityId(), id);
        if (outcome.save()) {
            this.store.saveVanished(id, outcome.vanished(), current.invisibility().defaultItemPickups())
                    .exceptionally(failure -> {
                        this.logger.log(Level.SEVERE, "Could not save " + player.getName() + "'s vanish state at join.", failure);
                        return null;
                    });
        }
        if (outcome.autoVanished()) {
            new PlayerAutoVanishOnJoinEvent(player).callEvent();
        }
        if (outcome.storageError()) {
            player.sendMessage(this.messages.messageFor(MessageKeys.COMMON_STORAGE_ERROR));
        }
        this.service.applyJoin(id);
        if (outcome.vanished()) {
            this.effects.applyJoinEffects(player);
            scheduleDelayedEffects(id, outcome.autoVanished());
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void announce(@NotNull PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!this.vanished.isVanished(player.getUniqueId())) {
            return;
        }
        MessageSettings settingsNow = this.settings.get().messages();
        if (settingsNow.hideRealJoinQuit()) {
            event.joinMessage(null);
            if (settingsNow.announceRealJoinQuitToStaff()) {
                StaffNotices.send(player, MessageKeys.BROADCAST_SILENT_JOIN_STAFF, this.checker, this.messages);
            }
        }
        if (settingsNow.remindVanishedOnJoin()) {
            player.sendMessage(this.messages.messageFor(MessageKeys.VANISH_REMINDER));
        }
    }

    /** For a player already online when Vanish enables: the state in memory stands, nothing is announced. */
    public void adopt(@NotNull Player player) {
        UUID id = player.getUniqueId();
        VanishSettings current = this.settings.get();
        this.sessions.put(id, new Session(resolveAccess(player, current), current.invisibility().defaultItemPickups()));
        this.vanished.markOnline(id);
        this.registry.trackEntity(player.getEntityId(), id);
        this.service.applyJoin(id);
        if (this.vanished.isVanished(id)) {
            this.effects.applyJoinEffects(player);
            if (current.invisibility().disablePush()) {
                this.effects.addNoPushTeam(player);
            }
        }
    }

    private static @NotNull PlayerAccess resolveAccess(@NotNull Player player, @NotNull VanishSettings settings) {
        return AccessResolver.resolve(player::hasPermission, settings.layers().enabled(), settings.layers().maxLevel());
    }

    private void scheduleDelayedEffects(@NotNull UUID id, boolean autoVanished) {
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            Player player = this.plugin.getServer().getPlayer(id);
            if (player != null && this.vanished.isVanished(id) && this.settings.get().invisibility().disablePush()) {
                this.effects.addNoPushTeam(player);
            }
        }, TEAM_DELAY_TICKS);
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            Player player = this.plugin.getServer().getPlayer(id);
            if (player == null || !this.vanished.isVanished(id)) {
                return;
            }
            GameModeSettings gamemode = this.settings.get().gameplay().gamemode();
            boolean apply = autoVanished ? gamemode.alwaysApplyOnJoinVanished() : gamemode.reapplyOnJoin();
            if (apply) {
                this.effects.applyGameMode(player, gamemode.onVanish());
            }
        }, GAMEMODE_DELAY_TICKS);
    }
}
```

- [ ] Implement `listener/StaffNotices.java`, shared by join and quit:

```java
package com.minecraftcitiesnetwork.vanish.paper.listener;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Tells everyone who can see a vanished player about them, using a message with a {@code <player>} slot. */
final class StaffNotices {

    private StaffNotices() {
    }

    static void send(@NotNull Player subject, @NotNull String key, @NotNull VisibilityChecker checker,
                     @NotNull MessageContainer messages) {
        for (Player viewer : subject.getServer().getOnlinePlayers()) {
            if (!viewer.equals(subject) && checker.canSee(viewer.getUniqueId(), subject.getUniqueId())) {
                viewer.sendMessage(messages.messageFor(key, MessageContainer.value("player", subject.getName())));
            }
        }
    }
}
```

- [ ] Implement `listener/QuitListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.listener;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.permission.AccessResolver;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.StateRules;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.MessageSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.vanish.PlayerEffects;
import com.minecraftcitiesnetwork.vanish.paper.vanish.VanishService;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Spec section 5, "Quit". */
public final class QuitListener implements Listener {

    private static final long REGISTRY_DELAY_TICKS = 1;
    private static final long SESSION_DELAY_TICKS = 5;
    private static final long ENTITY_DELAY_TICKS = 20;

    private final Plugin plugin;
    private final AtomicReference<VanishSettings> settings;
    private final Sessions sessions;
    private final VanishedPlayers vanished;
    private final VisibilityRegistry registry;
    private final VisibilityChecker checker;
    private final VanishService service;
    private final PlayerEffects effects;
    private final MessageContainer messages;

    public QuitListener(@NotNull Plugin plugin, @NotNull AtomicReference<VanishSettings> settings,
                        @NotNull Sessions sessions, @NotNull VanishedPlayers vanished,
                        @NotNull VisibilityRegistry registry, @NotNull VisibilityChecker checker,
                        @NotNull VanishService service, @NotNull PlayerEffects effects,
                        @NotNull MessageContainer messages) {
        this.plugin = plugin;
        this.settings = settings;
        this.sessions = sessions;
        this.vanished = vanished;
        this.registry = registry;
        this.checker = checker;
        this.service = service;
        this.effects = effects;
        this.messages = messages;
    }

    @EventHandler
    public void onQuit(@NotNull PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        VanishSettings current = this.settings.get();
        boolean wasVanished = this.vanished.isVanished(id);
        boolean mayVanish = AccessResolver.resolve(player::hasPermission, current.layers().enabled(),
                current.layers().maxLevel()).mayVanish();
        boolean reappear = StateRules.reappearOnQuit(wasVanished, current.state().reappearOnQuit(),
                player.hasPermission(Permissions.REAPPEAR_ON_QUIT_BYPASS), current.state().checkPermissionOnQuit(), mayVanish);
        MessageSettings messageSettings = current.messages();
        if (StateRules.hideQuitMessage(wasVanished, messageSettings.hideRealJoinQuit(), reappear,
                messageSettings.reappearOnQuitHideMessage())) {
            event.quitMessage(null);
            if (messageSettings.announceRealJoinQuitToStaff()) {
                // Sent while the player still counts as vanished, so only those who could see them are told.
                StaffNotices.send(player, MessageKeys.BROADCAST_SILENT_QUIT_STAFF, this.checker, this.messages);
            }
        }
        if (reappear) {
            this.service.reappear(id, null, true);
        } else if (wasVanished) {
            this.effects.removeNoPushTeam(player);
        }
        this.vanished.markOffline(id);
        int entityId = player.getEntityId();
        // Each clean-up is skipped if the player has rejoined in the meantime.
        later(REGISTRY_DELAY_TICKS, id, () -> this.registry.forgetPlayer(id));
        later(SESSION_DELAY_TICKS, id, () -> this.sessions.remove(id));
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            // Only if the ID still maps to this player: entity IDs are not reused while the player is gone.
            if (id.equals(this.registry.playerForEntity(entityId))) {
                this.registry.untrackEntity(entityId);
            }
        }, ENTITY_DELAY_TICKS);
    }

    private void later(long ticks, @NotNull UUID id, @NotNull Runnable task) {
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            if (this.plugin.getServer().getPlayer(id) == null) {
                task.run();
            }
        }, ticks);
    }
}
```

- [ ] Implement `listener/WorldChangeListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.listener;

import com.minecraftcitiesnetwork.vanish.core.permission.AccessResolver;
import com.minecraftcitiesnetwork.vanish.core.state.StateRules;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.vanish.PlayerEffects;
import com.minecraftcitiesnetwork.vanish.paper.vanish.VanishService;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Spec section 5, "World change", one tick after the change. */
public final class WorldChangeListener implements Listener {

    private final Plugin plugin;
    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final VanishService service;
    private final PlayerEffects effects;

    public WorldChangeListener(@NotNull Plugin plugin, @NotNull AtomicReference<VanishSettings> settings,
                               @NotNull VanishedPlayers vanished, @NotNull VanishService service,
                               @NotNull PlayerEffects effects) {
        this.plugin = plugin;
        this.settings = settings;
        this.vanished = vanished;
        this.service = service;
        this.effects = effects;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(@NotNull PlayerChangedWorldEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> afterWorldChange(id), 1L);
    }

    private void afterWorldChange(@NotNull UUID id) {
        Player player = this.plugin.getServer().getPlayer(id);
        if (player == null || !this.vanished.isVanished(id)) {
            return;
        }
        VanishSettings current = this.settings.get();
        boolean mayVanish = AccessResolver.resolve(player::hasPermission, current.layers().enabled(),
                current.layers().maxLevel()).mayVanish();
        if (StateRules.reappearOnWorldChange(true, current.state().reappearOnWorldChange(),
                current.state().checkPermissionOnWorldChange(), mayVanish)) {
            this.service.reappear(id, null, true);
            return;
        }
        if (current.gameplay().gamemode().reapplyOnWorldChange()) {
            this.effects.applyGameMode(player, current.gameplay().gamemode().onVanish());
        }
        this.effects.allowFlightOnVanish(player);
    }
}
```

- [ ] Implement `permission/LevelPermissions.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.permission;

import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import java.util.HashSet;
import java.util.Set;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;

/** Registers the level nodes for 1 to {@code max-level}, so permission plugins list them. Main thread only. */
public final class LevelPermissions {

    private static final String DESCRIPTION = "A Vanish level node, registered from max-level in settings.yml.";

    private final PluginManager pluginManager;
    private final Set<String> registered = new HashSet<>();

    public LevelPermissions(@NotNull PluginManager pluginManager) {
        this.pluginManager = pluginManager;
    }

    public void update(int maxLevel) {
        Set<String> wanted = new HashSet<>(Permissions.levelNodes(maxLevel));
        for (String node : Set.copyOf(this.registered)) {
            if (!wanted.contains(node)) {
                this.pluginManager.removePermission(node);
                this.registered.remove(node);
            }
        }
        for (String node : wanted) {
            if (this.pluginManager.getPermission(node) == null) {
                this.pluginManager.addPermission(new Permission(node, DESCRIPTION, PermissionDefault.FALSE));
                this.registered.add(node);
            }
        }
    }

    public void removeAll() {
        for (String node : this.registered) {
            this.pluginManager.removePermission(node);
        }
        this.registered.clear();
    }
}
```

- [ ] Run `./gradlew build`. Expect `BUILD SUCCESSFUL`: this task adds no tests, so the count stays at Task 6's.
- [ ] Commit: `Add Bukkit glue: effects, steps, listeners, level permissions`

---

## Task 8: Wire the engine into the plugin

Server-only, like Task 7.

**Files:**
- Modify: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/VanishPlugin.java`

**Interfaces for plan 3:** `VanishPlugin` exposes `settings()`, `messages()`, `playerNames()`, `vanishService()`, `reloadService()`, `vanishedPlayers()`, `sessions()`, `checker()`, `stateStore()` and `mainThreadExecutor()`.

- [ ] Rewrite `VanishPlugin.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.VanishApi;
import com.minecraftcitiesnetwork.vanish.core.compat.PacketEventsVersion;
import com.minecraftcitiesnetwork.vanish.core.join.PendingJoins;
import com.minecraftcitiesnetwork.vanish.core.permission.AccessResolver;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityPolicy;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.listener.ConnectionListener;
import com.minecraftcitiesnetwork.vanish.paper.listener.JoinListener;
import com.minecraftcitiesnetwork.vanish.paper.listener.QuitListener;
import com.minecraftcitiesnetwork.vanish.paper.listener.WorldChangeListener;
import com.minecraftcitiesnetwork.vanish.paper.message.MessagesLoader;
import com.minecraftcitiesnetwork.vanish.paper.names.PlayerNames;
import com.minecraftcitiesnetwork.vanish.paper.names.ServerCachePlayerNames;
import com.minecraftcitiesnetwork.vanish.paper.permission.LevelPermissions;
import com.minecraftcitiesnetwork.vanish.paper.reload.ReloadService;
import com.minecraftcitiesnetwork.vanish.paper.settings.LayerSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.SettingsLoader;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateRepository;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateStore;
import com.minecraftcitiesnetwork.vanish.paper.storage.sqlite.SqliteDatabase;
import com.minecraftcitiesnetwork.vanish.paper.vanish.BukkitVanishSteps;
import com.minecraftcitiesnetwork.vanish.paper.vanish.PlayerEffects;
import com.minecraftcitiesnetwork.vanish.paper.vanish.VanishApiService;
import com.minecraftcitiesnetwork.vanish.paper.vanish.VanishService;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class VanishPlugin extends JavaPlugin {

    private static final String PACKET_EVENTS = "packetevents";
    private static final long DATABASE_SHUTDOWN_SECONDS = 10;

    private final AtomicReference<VanishSettings> settings = new AtomicReference<>();
    private final MessageContainer messages = new MessageContainer();
    private final AtomicReference<PlayerNames> playerNames = new AtomicReference<>();
    private final VanishedPlayers vanishedPlayers = new VanishedPlayers();
    private final Sessions sessions = new Sessions();
    private final VisibilityRegistry registry = new VisibilityRegistry();
    private final PendingJoins pendingJoins = new PendingJoins();
    private final VisibilityChecker checker = new VisibilityChecker(this.vanishedPlayers, this.sessions,
            () -> policyOf(this.settings.get().layers()));

    private @Nullable ExecutorService databaseExecutor;
    private @Nullable SqliteDatabase database;
    private @Nullable VanishStateStore stateStore;
    private @Nullable Executor mainThreadExecutor;
    private @Nullable VanishService vanishService;
    private @Nullable ReloadService reloadService;
    private @Nullable LevelPermissions levelPermissions;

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
        ExecutorService executor = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("Vanish Database").factory());
        this.databaseExecutor = executor;
        VanishStateRepository store = new VanishStateRepository(openedDatabase, executor);
        this.stateStore = store;
        try {
            // Blocking once, during enable, before the server ticks: every check needs this set.
            this.vanishedPlayers.replaceAll(store.vanishedPlayers().join());
        } catch (CompletionException ex) {
            getLogger().log(Level.SEVERE, "Could not read vanished players from vanish.db; disabling.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Executor mainThread = getServer().getScheduler().getMainThreadExecutor(this);
        this.mainThreadExecutor = mainThread;
        this.playerNames.set(ServerCachePlayerNames.forServer(getServer()));

        PlayerEffects effects = new PlayerEffects(this.settings);
        VanishService service = new VanishService(this.vanishedPlayers, this.registry, this.checker, store,
                new BukkitVanishSteps(this, getServer(), effects, this.messages),
                () -> this.settings.get().invisibility().defaultItemPickups(), mainThread, getLogger());
        this.vanishService = service;
        LevelPermissions levels = new LevelPermissions(getServer().getPluginManager());
        levels.update(this.settings.get().layers().maxLevel());
        this.levelPermissions = levels;
        this.reloadService = new ReloadService(() -> SettingsLoader.load(dataFolder, getLogger()),
                () -> MessagesLoader.read(dataFolder, getLogger()), this.settings, this.messages,
                this::applyReload, executor, mainThread, getLogger(), System::nanoTime);

        JoinListener joinListener = new JoinListener(this, this.settings, this.pendingJoins, this.sessions,
                this.vanishedPlayers, this.registry, this.checker, service, store, effects, this.messages, getLogger());
        getServer().getPluginManager().registerEvents(new ConnectionListener(store, this.pendingJoins, this.settings, getLogger()), this);
        getServer().getPluginManager().registerEvents(joinListener, this);
        getServer().getPluginManager().registerEvents(new QuitListener(this, this.settings, this.sessions,
                this.vanishedPlayers, this.registry, this.checker, service, effects, this.messages), this);
        getServer().getPluginManager().registerEvents(new WorldChangeListener(this, this.settings,
                this.vanishedPlayers, service, effects), this);

        // Players already online after /reload or a plugin manager: sessions first, then visibility.
        for (Player player : getServer().getOnlinePlayers()) {
            joinListener.adopt(player);
        }

        getServer().getServicesManager().register(VanishApi.class, new VanishApiService(this.vanishedPlayers,
                this.checker, this.sessions, service, id -> getServer().getPlayer(id) != null, this.playerNames::get,
                mainThread, getServer()::isPrimaryThread), this, ServicePriority.Normal);
    }

    @Override
    public void onDisable() {
        getServer().getServicesManager().unregisterAll(this);
        if (this.vanishService != null) {
            this.vanishService.revealAllForShutdown();
        }
        if (this.levelPermissions != null) {
            this.levelPermissions.removeAll();
        }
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

    /** Runs on the main thread after a reload swapped settings and messages. */
    private void applyReload() {
        VanishSettings current = this.settings.get();
        Objects.requireNonNull(this.levelPermissions).update(current.layers().maxLevel());
        for (Player player : getServer().getOnlinePlayers()) {
            this.sessions.update(player.getUniqueId(), session -> new Session(
                    AccessResolver.resolve(player::hasPermission, current.layers().enabled(), current.layers().maxLevel()),
                    session.itemPickups()));
        }
        Objects.requireNonNull(this.vanishService).recheckAll();
    }

    private static @NotNull VisibilityPolicy policyOf(@NotNull LayerSettings layers) {
        return new VisibilityPolicy(layers.enabled(), layers.seePermissionEnabled());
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

    public @NotNull VanishedPlayers vanishedPlayers() {
        return this.vanishedPlayers;
    }

    public @NotNull Sessions sessions() {
        return this.sessions;
    }

    public @NotNull VisibilityChecker checker() {
        return this.checker;
    }

    public @NotNull VanishService vanishService() {
        return Objects.requireNonNull(this.vanishService, "Vanish is not enabled");
    }

    public @NotNull ReloadService reloadService() {
        return Objects.requireNonNull(this.reloadService, "Vanish is not enabled");
    }

    public @NotNull VanishStateStore stateStore() {
        return Objects.requireNonNull(this.stateStore, "Vanish is not enabled");
    }

    public @NotNull Executor mainThreadExecutor() {
        return Objects.requireNonNull(this.mainThreadExecutor, "Vanish is not enabled");
    }
}
```

- [ ] Run `./gradlew build`. Expect `BUILD SUCCESSFUL`.
- [ ] Smoke-test on a server, following plan 1 Task 12's method (a named pipe feeding `stop` to `runServer`):
  1. Start `runServer`. Expect Vanish to enable with no ERROR or SEVERE line.
  2. Run the console command `plugins` and expect Vanish listed in green.
  3. Stop the server and expect no ERROR line on disable.
- [ ] Report Tasks 7 and 8 as compiled and smoke-tested; player-level behaviour is verified by plan 3's bot tests.
- [ ] Commit: `Wire the vanishing engine into the plugin`

---

## Task 9: Update CLAUDE.md

- [ ] Add to the package table in `CLAUDE.md`: `vanish` (`VanishService`, `VanishSteps`, `BukkitVanishSteps`, `PlayerEffects`, `VanishApiService`), `listener` (connection, join, quit, world change), `permission` (`LevelPermissions`), `reload` (`ReloadService`). Add a `core` table: `visibility`, `state`, `permission`, `join`, `suggestion`, `chat`, `command`, `compat`.
- [ ] Add to "Two-part changes": a new `VanishSteps` method needs both `BukkitVanishSteps` and `RecordingSteps`.
- [ ] Add to "Traps": every change to who can see whom goes through `VanishService`, registry first, then `hidePlayer`; and code run off the main thread reads only `VanishedPlayers`, `Sessions`, `VisibilityRegistry` and `VisibilityChecker`.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Document the engine in CLAUDE.md`

---

## Self-check

| Spec requirement | Task |
|---|---|
| `VanishApi`, `VanishChange`, six events (section 10) | 1, 6 |
| Registry kept for network threads; entity IDs (section 5, 8) | 2 |
| Visibility rule, levels, `mayVanish` (sections 4, 5) | 3 |
| Every permission declared (section 4) and level nodes registered | 3, 7 |
| Join decision, fail closed, auto-vanish, permission check (section 5) | 4, 7 |
| Quit and world-change rules (section 5) | 4, 7 |
| Hide and reappear order, registry first, rollback (section 5) | 5 |
| Offline changes (section 4) | 5, 6 |
| Reload loads then swaps; failure keeps old (section 5) | 6, 8 |
| Shutdown reveals everyone and waits for writes (section 5) | 5, 8 |
| Service registered with the `ServicesManager` (section 10) | 8 |

Names checked across tasks: `VanishSteps` methods match in `RecordingSteps` (Task 5) and `BukkitVanishSteps` (Task 7); `VanishService` constructor matches in Tasks 5, 6 and 8; `VanishStateStore` in Tasks 5, 7 and 8; `MessagesLoader.read` in Tasks 6 and 8; `PlayerEffects` methods used by `JoinListener`, `QuitListener` and `WorldChangeListener` exist in Task 7.

Out of this plan, and where each goes: commands and the first bot tests (plan 3); action bar, broadcasts, pickups, protections and packet filters (plan 4).
