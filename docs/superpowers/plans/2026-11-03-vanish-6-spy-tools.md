# Vanish Plan 6: Spy tools

**Goal:** spectator marking, silent chests, double-shift game mode switching and night vision (spec section 7, "Spy tools"), each proven on a live server by what a client receives.
**Spec:** [docs/superpowers/specs/2026-11-01-vanish-paper-plugin-design.md](../specs/2026-11-01-vanish-paper-plugin-design.md)
**Builds on:** [plan 5](2026-11-03-vanish-5-packets.md), merged to `main` as `eb18616`.

## Design settled here

- **Spectator marking is a packet filter, not a sender.** `SpectatorMarkFilter` rewrites the game mode in tab-list entries for a vanished player when the viewer can see them. Paper's own join and game-mode packets then carry the mark without extra work. Only vanishing and reappearing need a nudge: one tick later, each viewer who can see the player is sent a game-mode update, which passes through the filter like any other.
- **Silent chests open on `PlayerShowEvent` restore, not `PostPlayerShowEvent`.** The player leaves spectator before the reappear sequence applies its game mode and flight rules, so those rules see the real mode.
- **`PacketGate`'s fast path becomes "nobody hidden and nobody vanished online".** Marking matters when every online player is staff, which is when nobody is hidden.
- **Night vision keeps the effect icon.** The spec asks only for no particles; the icon tells staff why they see in the dark.
- **Silent chests are recognised by type:** chests, trapped chests, barrels, shulker boxes (`Tag.SHULKER_BOXES`) and every copper chest (a material name ending `COPPER_CHEST`). Ender chests open the player's own ender chest directly.

## Conventions

`code-style`, `implement`, `testing`, `threading` (the mark filter runs on network threads), `localisation`.

## Changes made while building

- **Task 4:** the test-client additions are written in full in the repository; the plan describes them in prose.
- **Task 5, test-client bug:** the first silent-chest run failed its control: Pat never saw a visible player's chest lid open. Since 1.21.4 a server ignores a client's interactions until the client reports it has loaded, and the test client never did. It now sends `ServerboundPlayerLoadedPacket` once it is first placed, as a real client does.
- **Task 5, test race:** the marking test vanished Alex before Sam had been sent Alex's entity, then failed on the missing entity. It now waits until Sam fully sees Alex first.
- **Task 5, sensitivity:** disabling night vision, double-shift switching or silent chests fails exactly its own test; disabling the mark filter fails the marking test and the silent-chest masking check.

## Baseline

`main` at `eb18616`: 213 unit tests and 20 live tests, all passing.

---

## Task 1: Rules and state

**Files:**
- Create in `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/spy/`: `DoubleTap.java`, `GameModeToggle.java`, `HintThrottle.java`, `SilentChestState.java`, `SilentChestSessions.java`
- Modify: `core/.../core/state/VanishedPlayers.java` (add `anyOnlineVanished()`)
- Test: `core/src/test/java/.../core/spy/DoubleTapTest.java`, `.../spy/GameModeToggleTest.java`, `.../spy/HintThrottleTest.java`, `.../spy/SilentChestSessionsTest.java`; add to `.../state/VanishedPlayersTest.java`

**Interfaces:**
- `static boolean DoubleTap.isDoubleTap(long previousReleaseMillis, long nowMillis)`: within 350 ms
- `record GameModeToggle.Switch(String target, @Nullable String remember)`; `static Optional<Switch> GameModeToggle.next(String current, @Nullable String remembered)`
- `static boolean HintThrottle.shouldShow(@Nullable Instant lastShown, Instant now)`: at most once per 5 minutes
- `record SilentChestState(String gameMode, boolean allowFlight, boolean flying, Position origin)`
- `SilentChestSessions`: `start(UUID, SilentChestState)`, `@Nullable SilentChestState end(UUID)`, `@Nullable SilentChestState of(UUID)`, `boolean isActive(UUID)`, `@Nullable String gameModeOf(UUID)`, `Set<UUID> active()`, `static boolean movedTooFar(Position origin, Position now)`: more than 0.5 blocks
- `boolean VanishedPlayers.anyOnlineVanished()`

- [ ] Write the failing tests.

`DoubleTapTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.spy;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class DoubleTapTest {

    @Test
    void twoReleasesWithin350MillisecondsAreADoubleTap() {
        Assertions.assertTrue(DoubleTap.isDoubleTap(1_000, 1_350));
        Assertions.assertFalse(DoubleTap.isDoubleTap(1_000, 1_351));
    }

    @Test
    void aFirstReleaseIsNever() {
        Assertions.assertFalse(DoubleTap.isDoubleTap(0, 100));
    }
}
```

`GameModeToggleTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.spy;

import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class GameModeToggleTest {

    @Test
    void anyModeSwitchesToSpectatorAndIsRemembered() {
        Assertions.assertEquals(Optional.of(new GameModeToggle.Switch("SPECTATOR", "CREATIVE")),
                GameModeToggle.next("CREATIVE", null));
    }

    @Test
    void spectatorSwitchesBackToTheRememberedMode() {
        Assertions.assertEquals(Optional.of(new GameModeToggle.Switch("CREATIVE", null)),
                GameModeToggle.next("SPECTATOR", "CREATIVE"));
    }

    @Test
    void spectatorWithNothingRememberedDoesNothing() {
        Assertions.assertEquals(Optional.empty(), GameModeToggle.next("SPECTATOR", null));
    }
}
```

`HintThrottleTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.spy;

import java.time.Instant;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class HintThrottleTest {

    private static final Instant SHOWN = Instant.parse("2026-11-03T10:00:00Z");

    @Test
    void theFirstHintIsShown() {
        Assertions.assertTrue(HintThrottle.shouldShow(null, SHOWN));
    }

    @Test
    void anotherHintWaitsFiveMinutes() {
        Assertions.assertFalse(HintThrottle.shouldShow(SHOWN, SHOWN.plusSeconds(299)));
        Assertions.assertTrue(HintThrottle.shouldShow(SHOWN, SHOWN.plusSeconds(300)));
    }
}
```

`SilentChestSessionsTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.spy;

import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SilentChestSessionsTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final SilentChestState STATE = new SilentChestState("SURVIVAL", true, false, new Position("world", 0, 64, 0));

    @Test
    void aSessionIsStartedReadAndEnded() {
        SilentChestSessions sessions = new SilentChestSessions();
        sessions.start(ALEX, STATE);
        Assertions.assertTrue(sessions.isActive(ALEX));
        Assertions.assertEquals("SURVIVAL", sessions.gameModeOf(ALEX));
        Assertions.assertEquals(Set.of(ALEX), sessions.active());
        Assertions.assertEquals(STATE, sessions.end(ALEX));
        Assertions.assertNull(sessions.end(ALEX));
        Assertions.assertNull(sessions.gameModeOf(ALEX));
    }

    @Test
    void movingMoreThanHalfABlockEndsTheSession() {
        Position origin = new Position("world", 0, 64, 0);
        Assertions.assertFalse(SilentChestSessions.movedTooFar(origin, new Position("world", 0.5, 64, 0)));
        Assertions.assertTrue(SilentChestSessions.movedTooFar(origin, new Position("world", 0.51, 64, 0)));
        Assertions.assertTrue(SilentChestSessions.movedTooFar(origin, new Position("world_nether", 0, 64, 0)));
    }
}
```

Add to `VanishedPlayersTest.java`:

```java
    @Test
    void anyOnlineVanishedNeedsAPlayerWhoIsBoth() {
        VanishedPlayers players = new VanishedPlayers();
        players.setVanished(ALEX, true);
        Assertions.assertFalse(players.anyOnlineVanished());
        players.markOnline(SAM);
        Assertions.assertFalse(players.anyOnlineVanished());
        players.markOnline(ALEX);
        Assertions.assertTrue(players.anyOnlineVanished());
    }
```

- [ ] Run `./gradlew :core:test`. Expect FAIL: the classes and `anyOnlineVanished` do not exist.
- [ ] Implement.

`DoubleTap.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.spy;

/** Two sneak releases close together switch a vanished player's game mode. */
public final class DoubleTap {

    public static final long WINDOW_MILLIS = 350;

    private DoubleTap() {
    }

    /** @param previousReleaseMillis the last release, or 0 if none */
    public static boolean isDoubleTap(long previousReleaseMillis, long nowMillis) {
        return previousReleaseMillis > 0 && nowMillis - previousReleaseMillis <= WINDOW_MILLIS;
    }
}
```

`GameModeToggle.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.spy;

import java.util.Optional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Double-shift switching: into spectator, remembering the mode left, and back to it. Modes are Bukkit names. */
public final class GameModeToggle {

    private static final String SPECTATOR = "SPECTATOR";

    private GameModeToggle() {
    }

    /** @param remember the mode to remember after switching, or null to forget it */
    public record Switch(@NotNull String target, @Nullable String remember) {
    }

    public static @NotNull Optional<Switch> next(@NotNull String current, @Nullable String remembered) {
        if (!SPECTATOR.equals(current)) {
            return Optional.of(new Switch(SPECTATOR, current));
        }
        return remembered == null ? Optional.empty() : Optional.of(new Switch(remembered, null));
    }
}
```

`HintThrottle.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.spy;

import java.time.Duration;
import java.time.Instant;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The double-shift hint is shown at most once every five minutes per player. */
public final class HintThrottle {

    public static final Duration INTERVAL = Duration.ofMinutes(5);

    private HintThrottle() {
    }

    public static boolean shouldShow(@Nullable Instant lastShown, @NotNull Instant now) {
        return lastShown == null || !now.isBefore(lastShown.plus(INTERVAL));
    }
}
```

`SilentChestState.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.spy;

import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import org.jetbrains.annotations.NotNull;

/** What a player had before a silent chest switched them to spectator. {@code gameMode} is a Bukkit name. */
public record SilentChestState(@NotNull String gameMode, boolean allowFlight, boolean flying, @NotNull Position origin) {
}
```

`SilentChestSessions.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.spy;

import com.minecraftcitiesnetwork.vanish.core.packet.Position;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Players in a silent chest. Written on the main thread; the mark filter reads it on network threads. */
public final class SilentChestSessions {

    private static final double MOVE_LIMIT_SQUARED = 0.25;

    private final Map<UUID, SilentChestState> sessions = new ConcurrentHashMap<>();

    public void start(@NotNull UUID player, @NotNull SilentChestState state) {
        this.sessions.put(player, state);
    }

    public @Nullable SilentChestState end(@NotNull UUID player) {
        return this.sessions.remove(player);
    }

    public @Nullable SilentChestState of(@NotNull UUID player) {
        return this.sessions.get(player);
    }

    public boolean isActive(@NotNull UUID player) {
        return this.sessions.containsKey(player);
    }

    /** The mode the player had before the chest, or null if they are not in one. */
    public @Nullable String gameModeOf(@NotNull UUID player) {
        SilentChestState state = this.sessions.get(player);
        return state == null ? null : state.gameMode();
    }

    public @NotNull Set<UUID> active() {
        return Set.copyOf(this.sessions.keySet());
    }

    public static boolean movedTooFar(@NotNull Position origin, @NotNull Position now) {
        return origin.distanceSquared(now) > MOVE_LIMIT_SQUARED;
    }
}
```

In `VanishedPlayers.java`, add:

```java
    /** Whether any vanished player is online. Cheaper than {@link #onlineVanished()}: no copy. */
    public boolean anyOnlineVanished() {
        for (UUID player : this.vanished) {
            if (this.online.contains(player)) {
                return true;
            }
        }
        return false;
    }
```

- [ ] Run `./gradlew :core:test`. Expect PASS, with the 12 new tests.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add spy-tool rules and silent chest state`

---

## Task 2: Spectator marking

Server-only glue, proven live in Task 5.

**Files:**
- Create: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/packet/SpectatorMarkFilter.java`, `.../packet/MarkingListener.java`
- Modify: `.../packet/PacketGate.java` (fast path), `.../packet/Packets.java` (register both), `.../paper/VanishPlugin.java` (own a `SilentChestSessions`, accessor `silentChestSessions()`)

- [ ] Implement `SpectatorMarkFilter.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.minecraftcitiesnetwork.vanish.core.spy.SilentChestSessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * For viewers who can see a vanished player: shows them as a spectator in the tab list when
 * {@code mark-as-spectators} is on, and otherwise hides the spectator mode a silent chest puts them in.
 * Never changes the viewer's own entry.
 */
public final class SpectatorMarkFilter implements PacketFilter {

    private final VanishedPlayers vanished;
    private final VisibilityChecker checker;
    private final SilentChestSessions silentChests;
    private final AtomicReference<VanishSettings> settings;

    public SpectatorMarkFilter(@NotNull VanishedPlayers vanished, @NotNull VisibilityChecker checker,
                               @NotNull SilentChestSessions silentChests, @NotNull AtomicReference<VanishSettings> settings) {
        this.vanished = vanished;
        this.checker = checker;
        this.silentChests = silentChests;
        this.settings = settings;
    }

    @Override
    public boolean handles(@NotNull PacketTypeCommon type) {
        return type == PacketType.Play.Server.PLAYER_INFO_UPDATE;
    }

    @Override
    public void apply(@NotNull PacketSendEvent event, @NotNull UUID viewer) {
        WrapperPlayServerPlayerInfoUpdate packet = new WrapperPlayServerPlayerInfoUpdate(event);
        if (!packet.getActions().contains(WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_GAME_MODE)) {
            return;
        }
        boolean mark = this.settings.get().invisibility().markAsSpectators();
        boolean changed = false;
        for (WrapperPlayServerPlayerInfoUpdate.PlayerInfo entry : packet.getEntries()) {
            UUID target = entry.getProfileId();
            if (target.equals(viewer) || !this.vanished.isVanished(target) || !this.checker.canSee(viewer, target)) {
                continue;
            }
            GameMode wanted = mark ? GameMode.SPECTATOR : beforeSilentChest(target);
            if (wanted != null && entry.getGameMode() != wanted) {
                entry.setGameMode(wanted);
                changed = true;
            }
        }
        if (changed) {
            event.markForReEncode(true);
        }
    }

    private @Nullable GameMode beforeSilentChest(@NotNull UUID target) {
        String mode = this.silentChests.gameModeOf(target);
        return mode == null ? null : GameMode.valueOf(mode);
    }
}
```

- [ ] Implement `MarkingListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Vanishing and reappearing send no tab-list update by themselves, so one tick later each viewer who can
 * see the player gets their real game mode. {@link SpectatorMarkFilter} rewrites it while they are vanished.
 */
public final class MarkingListener implements Listener {

    private final Plugin plugin;
    private final AtomicReference<VanishSettings> settings;
    private final VisibilityChecker checker;

    public MarkingListener(@NotNull Plugin plugin, @NotNull AtomicReference<VanishSettings> settings,
                           @NotNull VisibilityChecker checker) {
        this.plugin = plugin;
        this.settings = settings;
        this.checker = checker;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVanish(@NotNull PostPlayerHideEvent event) {
        refreshLater(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        refreshLater(event.getPlayer().getUniqueId());
    }

    private void refreshLater(@NotNull UUID target) {
        if (!this.settings.get().invisibility().markAsSpectators()) {
            return;
        }
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> refresh(target), 1L);
    }

    private void refresh(@NotNull UUID target) {
        Player player = this.plugin.getServer().getPlayer(target);
        if (player == null) {
            return;
        }
        WrapperPlayServerPlayerInfoUpdate.PlayerInfo entry =
                new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(new UserProfile(target, player.getName()));
        entry.setGameMode(GameMode.valueOf(player.getGameMode().name()));
        for (Player viewer : this.plugin.getServer().getOnlinePlayers()) {
            if (!viewer.equals(player) && this.checker.canSee(viewer.getUniqueId(), target)) {
                // A normal send, not a silent one, so SpectatorMarkFilter sees it.
                PacketEvents.getAPI().getPlayerManager().sendPacket(viewer,
                        new WrapperPlayServerPlayerInfoUpdate(WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_GAME_MODE, entry));
            }
        }
    }
}
```

- [ ] In `PacketGate`: add a `BooleanSupplier anyVanishedOnline` constructor parameter after `registry`, and make the fast path `if (this.registry.nobodyHidden() && !this.anyVanishedOnline.getAsBoolean()) { return; }`. Each existing filter already returns when its viewer has nothing hidden.
- [ ] In `Packets.register`: pass `plugin.vanishedPlayers()::anyOnlineVanished` to `PacketGate`; add `new SpectatorMarkFilter(plugin.vanishedPlayers(), plugin.checker(), plugin.silentChestSessions(), plugin.settings())` to the filter list right after `PlayerInfoFilter`; register `new MarkingListener(plugin, plugin.settings(), plugin.checker())` as a Bukkit listener.
- [ ] In `VanishPlugin`: add `private final SilentChestSessions silentChestSessions = new SilentChestSessions();` and a `silentChestSessions()` accessor.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add spectator marking`

---

## Task 3: Silent chests, double-shift switching, night vision

Server-only glue, proven live in Task 5.

**Files:** create in `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/spy/`:
- `SilentChestController.java`, `SilentChestListener.java`, `DoubleShiftListener.java`, `NightVisionFeature.java`, `SpyTools.java`

Modify `VanishPlugin`: call `SpyTools.register(this)` after `Packets.register`; keep the returned `SilentChestListener`, expose it as `silentChests()` (the host interface modules use); and in `onDisable`, before `revealAllForShutdown`, call `silentChestListener.restoreAll()`.

- [ ] Implement `SilentChestController.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.spy;

/** The host interface a module uses to take over silent chests, as {@code openinv-adapter} does. Main thread only. */
public interface SilentChestController {

    /** Stops Vanish opening containers silently, because another plugin now does it. */
    void disable();

    /** Lets Vanish open containers silently again. */
    void enable();
}
```

- [ ] Implement `SilentChestListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.spy;

import com.minecraftcitiesnetwork.vanish.api.event.PlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.spy.SilentChestSessions;
import com.minecraftcitiesnetwork.vanish.core.spy.SilentChestState;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.packet.PositionListener;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Opens containers without the lid or sound: a vanished player is switched to spectator, which vanilla
 * does not count as an opener, and switched back when they close it, move away, quit or reappear.
 */
public final class SilentChestListener implements Listener, SilentChestController {

    private static final Set<Material> CONTAINERS = EnumSet.of(Material.CHEST, Material.TRAPPED_CHEST, Material.BARREL);

    private final Plugin plugin;
    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final SilentChestSessions sessions;
    private final Set<UUID> switching = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean disabled = new AtomicBoolean();

    public SilentChestListener(@NotNull Plugin plugin, @NotNull AtomicReference<VanishSettings> settings,
                               @NotNull VanishedPlayers vanished, @NotNull SilentChestSessions sessions) {
        this.plugin = plugin;
        this.settings = settings;
        this.vanished = vanished;
        this.sessions = sessions;
    }

    public static boolean isSilentContainer(@NotNull Material type) {
        return CONTAINERS.contains(type) || Tag.SHULKER_BOXES.isTagged(type) || type.name().endsWith("COPPER_CHEST");
    }

    @Override
    public void disable() {
        this.disabled.set(true);
    }

    @Override
    public void enable() {
        this.disabled.set(false);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(@NotNull PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        Player player = event.getPlayer();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || block == null
                || event.useInteractedBlock() == Event.Result.DENY || !opensSilently(player)) {
            return;
        }
        if (player.isSneaking() && placing(player.getInventory().getItemInMainHand())) {
            return;
        }
        if (block.getType() == Material.ENDER_CHEST) {
            event.setCancelled(true);
            player.openInventory(player.getEnderChest());
            return;
        }
        if (!isSilentContainer(block.getType()) || !(block.getState(false) instanceof Container container)) {
            return;
        }
        event.setCancelled(true);
        this.sessions.start(player.getUniqueId(), new SilentChestState(player.getGameMode().name(), player.getAllowFlight(),
                player.isFlying(), PositionListener.of(player.getLocation())));
        switchMode(player, GameMode.SPECTATOR);
        player.openInventory(container.getInventory());
    }

    private boolean opensSilently(@NotNull Player player) {
        return !this.disabled.get() && this.settings.get().invisibility().openChestsSilently()
                && this.vanished.isVanished(player.getUniqueId()) && player.hasPermission(Permissions.SILENT_CHEST)
                && player.getGameMode() != GameMode.SPECTATOR;
    }

    private static boolean placing(@NotNull ItemStack item) {
        Material type = item.getType();
        return (type.isBlock() && !type.isAir()) || type == Material.ITEM_FRAME || type == Material.GLOW_ITEM_FRAME;
    }

    /** Spectators' clicks arrive cancelled; a player in a silent chest may still move items. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(@NotNull InventoryClickEvent event) {
        if (this.sessions.isActive(event.getWhoClicked().getUniqueId())) {
            event.setCancelled(false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(@NotNull InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player && this.sessions.isActive(player.getUniqueId())) {
            this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> restore(player), 1L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(@NotNull PlayerMoveEvent event) {
        SilentChestState state = this.sessions.of(event.getPlayer().getUniqueId());
        if (state != null && SilentChestSessions.movedTooFar(state.origin(), PositionListener.of(event.getTo()))) {
            restore(event.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpectatorTeleport(@NotNull PlayerTeleportEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE && this.sessions.isActive(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /** Vanish's own switches go through even if another plugin blocks game-mode changes. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onGameModeChange(@NotNull PlayerGameModeChangeEvent event) {
        if (this.switching.contains(event.getPlayer().getUniqueId())) {
            event.setCancelled(false);
        }
    }

    /** Before the reappear sequence, so its game-mode and flight rules see the real mode. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onReappear(@NotNull PlayerShowEvent event) {
        restore(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        restore(event.getPlayer());
    }

    public void restore(@NotNull Player player) {
        SilentChestState state = this.sessions.end(player.getUniqueId());
        if (state == null) {
            return;
        }
        player.closeInventory();
        switchMode(player, GameMode.valueOf(state.gameMode()));
        player.setAllowFlight(state.allowFlight());
        player.setFlying(state.allowFlight() && state.flying());
    }

    /** On disable: nobody may be left in spectator. */
    public void restoreAll() {
        for (UUID id : this.sessions.active()) {
            Player player = this.plugin.getServer().getPlayer(id);
            if (player != null) {
                restore(player);
            } else {
                this.sessions.end(id);
            }
        }
    }

    public boolean isActive(@NotNull UUID player) {
        return this.sessions.isActive(player);
    }

    private void switchMode(@NotNull Player player, @NotNull GameMode mode) {
        this.switching.add(player.getUniqueId());
        try {
            player.setGameMode(mode);
        } finally {
            this.switching.remove(player.getUniqueId());
        }
    }
}
```

- [ ] Implement `DoubleShiftListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.spy;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.spy.DoubleTap;
import com.minecraftcitiesnetwork.vanish.core.spy.GameModeToggle;
import com.minecraftcitiesnetwork.vanish.core.spy.HintThrottle;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.jetbrains.annotations.NotNull;

/** Two quick sneak releases switch a vanished player into spectator and back. */
public final class DoubleShiftListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final SilentChestListener silentChests;
    private final MessageContainer messages;
    private final Logger logger;
    private final Clock clock;
    private final Map<UUID, Long> lastRelease = new ConcurrentHashMap<>();
    private final Map<UUID, String> remembered = new ConcurrentHashMap<>();
    private final Map<UUID, Instant> lastHint = new ConcurrentHashMap<>();

    public DoubleShiftListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                               @NotNull SilentChestListener silentChests, @NotNull MessageContainer messages,
                               @NotNull Logger logger, @NotNull Clock clock) {
        this.settings = settings;
        this.vanished = vanished;
        this.silentChests = silentChests;
        this.messages = messages;
        this.logger = logger;
        this.clock = clock;
    }

    @EventHandler(ignoreCancelled = true)
    public void onSneak(@NotNull PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (event.isSneaking() || !this.settings.get().invisibility().switchGamemode() || !this.vanished.isVanished(id)
                || !player.hasPermission(Permissions.SWITCH) || this.silentChests.isActive(id)) {
            return;
        }
        long now = this.clock.millis();
        Long previous = this.lastRelease.put(id, now);
        if (previous == null || !DoubleTap.isDoubleTap(previous, now)) {
            return;
        }
        this.lastRelease.remove(id);
        Optional<GameModeToggle.Switch> next = GameModeToggle.next(player.getGameMode().name(), this.remembered.get(id));
        if (next.isEmpty()) {
            return;
        }
        if (next.get().remember() == null) {
            this.remembered.remove(id);
        } else {
            this.remembered.put(id, next.get().remember());
        }
        GameMode target = GameMode.valueOf(next.get().target());
        player.setGameMode(target);
        if (target != GameMode.SPECTATOR && this.settings.get().gameplay().fly().enable()) {
            player.setAllowFlight(true);
            player.setFlying(true);
        }
        this.logger.info(player.getName() + " switched to " + target + " by double-tapping sneak.");
        Instant nowInstant = this.clock.instant();
        if (HintThrottle.shouldShow(this.lastHint.get(id), nowInstant)) {
            this.lastHint.put(id, nowInstant);
            player.sendMessage(this.messages.messageFor(MessageKeys.VANISH_SWITCHED_GAMEMODE,
                    MessageContainer.value("mode", target.name().toLowerCase(Locale.ROOT))));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        restore(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        restore(event.getPlayer());
        this.lastRelease.remove(event.getPlayer().getUniqueId());
    }

    private void restore(@NotNull Player player) {
        String previous = this.remembered.remove(player.getUniqueId());
        if (previous != null) {
            player.setGameMode(GameMode.valueOf(previous));
        }
    }
}
```

- [ ] Implement `NightVisionFeature.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.spy;

import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;

/**
 * Night vision while vanished: ambient, infinite, no particles. A night vision effect the player already
 * had is kept in memory and given back on reappear or their next visible join. Also a task that re-adds
 * the effect if something removed it.
 */
public final class NightVisionFeature implements Listener, Runnable {

    public static final long REFRESH_TICKS = 2400;

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final Server server;
    private final Map<UUID, PotionEffect> earlier = new ConcurrentHashMap<>();

    public NightVisionFeature(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                              @NotNull Server server) {
        this.settings = settings;
        this.vanished = vanished;
        this.server = server;
    }

    private static boolean isOurs(@NotNull PotionEffect effect) {
        return effect.isInfinite() && effect.isAmbient() && !effect.hasParticles();
    }

    private void apply(@NotNull Player player) {
        if (!this.settings.get().invisibility().nightVision()) {
            return;
        }
        PotionEffect current = player.getPotionEffect(PotionEffectType.NIGHT_VISION);
        if (current != null && isOurs(current)) {
            return;
        }
        if (current != null) {
            this.earlier.put(player.getUniqueId(), current);
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, PotionEffect.INFINITE_DURATION, 0, true, false, true));
    }

    /** Removes Vanish's effect and, unless the player is leaving, gives back the one they had. */
    private void remove(@NotNull Player player, boolean giveBack) {
        PotionEffect current = player.getPotionEffect(PotionEffectType.NIGHT_VISION);
        if (current != null && isOurs(current)) {
            player.removePotionEffect(PotionEffectType.NIGHT_VISION);
        }
        if (giveBack) {
            PotionEffect previous = this.earlier.remove(player.getUniqueId());
            if (previous != null) {
                player.addPotionEffect(previous);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVanish(@NotNull PostPlayerHideEvent event) {
        apply(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        remove(event.getPlayer(), true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        if (this.vanished.isVanished(event.getPlayer().getUniqueId())) {
            apply(event.getPlayer());
        } else {
            remove(event.getPlayer(), true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(@NotNull PlayerChangedWorldEvent event) {
        if (this.vanished.isVanished(event.getPlayer().getUniqueId())) {
            apply(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        remove(event.getPlayer(), false);
    }

    @Override
    public void run() {
        for (UUID id : this.vanished.onlineVanished()) {
            Player player = this.server.getPlayer(id);
            if (player != null) {
                apply(player);
            }
        }
    }
}
```

- [ ] Implement `SpyTools.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.spy;

import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.time.Clock;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;

/** Registers the spy tools. */
public final class SpyTools {

    private SpyTools() {
    }

    /** @return the silent chest listener, which the plugin restores on disable and offers to modules */
    public static @NotNull SilentChestListener register(@NotNull VanishPlugin plugin) {
        PluginManager plugins = plugin.getServer().getPluginManager();
        SilentChestListener silentChests = new SilentChestListener(plugin, plugin.settings(), plugin.vanishedPlayers(),
                plugin.silentChestSessions());
        plugins.registerEvents(silentChests, plugin);
        plugins.registerEvents(new DoubleShiftListener(plugin.settings(), plugin.vanishedPlayers(), silentChests,
                plugin.messages(), plugin.getLogger(), Clock.systemUTC()), plugin);
        NightVisionFeature nightVision = new NightVisionFeature(plugin.settings(), plugin.vanishedPlayers(), plugin.getServer());
        plugins.registerEvents(nightVision, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, nightVision, NightVisionFeature.REFRESH_TICKS,
                NightVisionFeature.REFRESH_TICKS);
        return silentChests;
    }
}
```

- [ ] Wire `VanishPlugin` as described above. Run `./gradlew build`; expect no warnings.
- [ ] Commit: `Add silent chests, double-shift switching and night vision`

---

## Task 4: Live-test client support

**Files:** modify `live-tests/src/test/java/com/minecraftcitiesnetwork/vanish/live/TestClient.java`.

Record, with a case each in `receive`:
- `ClientboundLoginPacket`: the client's own entity ID (`getEntityId()`) and game mode (`getCommonPlayerSpawnInfo().getGameMode()`), before counting down `inGame`
- `ClientboundGameEventPacket` with notification `CHANGE_GAME_MODE`: the own game mode (`(GameMode) getValue()`)
- `ClientboundPlayerInfoUpdatePacket` with action `UPDATE_GAME_MODE`: each entry's game mode by profile ID, in a `Map<UUID, GameMode> gameModes`
- `ClientboundUpdateMobEffectPacket` / `ClientboundRemoveMobEffectPacket` for the own entity ID: a `Set<Effect> effects`
- `ClientboundBlockEventPacket`: each position, in a `Set<Vector3i> blockEvents`
- `ClientboundOpenScreenPacket`: the container ID, in an `AtomicInteger openContainer` (-1 when none)
- `ClientboundPlayerPositionPacket`: the own position, in an `AtomicReference<Vector3d> position`

and add:

```java
    GameMode ownGameMode() { ... }
    @Nullable GameMode gameModeOf(TestClient other) { ... }
    boolean hasEffect(Effect effect) { ... }
    boolean sawBlockEvent(int x, int y, int z) { ... }
    boolean hasOpenScreen() { ... }
    Vector3d position() { ... }

    /** Two quick sneak presses and releases, as a player double-tapping shift. */
    void doubleTapSneak() {
        for (int tap = 0; tap < 2; tap++) {
            this.session.send(new ServerboundPlayerInputPacket(false, false, false, false, false, true, false));
            Await.pause(Duration.ofMillis(60));
            this.session.send(new ServerboundPlayerInputPacket(false, false, false, false, false, false, false));
            Await.pause(Duration.ofMillis(60));
        }
    }

    /** Right-clicks the top face of a block, as a player opening a chest. */
    void useBlock(int x, int y, int z) {
        this.session.send(new ServerboundUseItemOnPacket(Vector3i.from(x, y, z), Direction.UP, Hand.MAIN_HAND,
                0.5f, 1f, 0.5f, false, false, this.sequence.incrementAndGet()));
    }

    void closeScreen() {
        int container = this.openContainer.getAndSet(-1);
        if (container >= 0) {
            this.session.send(new ServerboundContainerClosePacket(container));
        }
    }
```

The method bodies return the recorded state; `ownGameMode` and `position` throw `IllegalStateException` if the server never sent them. A screen counts as closed once `closeScreen` sends the close packet. The types come from MCProtocolLib (`GameMode`, `Effect`, `Direction`, `Hand`) and cloudburst math (`Vector3i`, `Vector3d`), which MCProtocolLib depends on.

- [ ] Run `./gradlew :live-tests:compileTestJava :live-tests:checkstyleTest`.
- [ ] Commit: `Teach the live-test client game modes, effects, sneaking and chests`

---

## Task 5: Live tests

**Files:** create `live-tests/src/test/java/com/minecraftcitiesnetwork/vanish/live/SpyLiveTest.java` and `.../live/MarkingLiveTest.java`.

- [ ] Write `SpyLiveTest.java` (default settings: marking off, silent chests, switching and night vision on):

```java
package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.cloudburstmc.math.vector.Vector3d;
import org.geysermc.mcprotocollib.protocol.data.game.entity.Effect;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.GameMode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Spec section 7, "Spy tools", and test L2. */
class SpyLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(2);

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of("N1Alex", "D1Alex", "C1Alex", "C1Sam"), Map.of());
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
    void vanishingGivesNightVisionAndReappearingTakesItAway() {
        try (TestClient alex = join("N1Alex")) {
            alex.command("vanish");
            Await.until("Alex has night vision", () -> alex.hasEffect(Effect.NIGHT_VISION));
            alex.command("vanish");
            Await.until("Alex's night vision is gone", () -> !alex.hasEffect(Effect.NIGHT_VISION));
        }
    }

    @Test
    void doubleTappingSneakSwitchesToSpectatorAndBack() {
        try (TestClient alex = join("D1Alex")) {
            alex.command("vanish");
            Await.until("Alex is vanished", () -> alex.received("You are now vanished."));
            alex.doubleTapSneak();
            Await.until("Alex is a spectator", () -> alex.ownGameMode() == GameMode.SPECTATOR);
            alex.doubleTapSneak();
            Await.until("Alex is back in survival", () -> alex.ownGameMode() == GameMode.SURVIVAL);
        }
    }

    @Test
    void aVanishedPlayerOpensAChestWithoutTheLidOpeningForOthers() {
        try (TestClient alex = join("C1Alex"); TestClient sam = join("C1Sam"); TestClient pat = join("C1Pat")) {
            Vector3d at = alex.position();
            int x = (int) Math.floor(at.getX());
            int y = (int) Math.floor(at.getY());
            int z = (int) Math.floor(at.getZ());
            server.console("setblock " + (x + 1) + " " + y + " " + z + " minecraft:chest");
            server.console("setblock " + (x - 1) + " " + y + " " + z + " minecraft:chest");
            Await.pause(SETTLE);

            // Control: a visible player opening a chest moves its lid for everyone nearby.
            alex.useBlock(x + 1, y, z);
            Await.until("Pat sees the control chest open", () -> pat.sawBlockEvent(x + 1, y, z));
            alex.closeScreen();
            Await.pause(SETTLE);

            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            alex.useBlock(x - 1, y, z);
            Await.until("Alex's chest screen opens", alex::hasOpenScreen);
            Await.pause(SETTLE);
            Assertions.assertFalse(pat.sawBlockEvent(x - 1, y, z), "the lid opened for an ordinary player");
            Assertions.assertFalse(sam.sawBlockEvent(x - 1, y, z), "the lid opened for staff");
            Assertions.assertEquals(GameMode.SURVIVAL, sam.gameModeOf(alex), "staff saw the silent chest's spectator mode");

            alex.closeScreen();
            Await.until("Alex is back in survival", () -> alex.ownGameMode() == GameMode.SURVIVAL);
        }
    }
}
```

`sam.gameModeOf(alex)` is SURVIVAL from Sam's first tab-list entry for Alex; the assertion fails only if a spectator update reached Sam unmasked.

- [ ] Write `MarkingLiveTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.GameMode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Test L3: with mark-as-spectators on, staff see a vanished player as a spectator in the tab list. */
class MarkingLiveTest {

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of("M1Alex", "M1Sam"), Map.of("  mark-as-spectators: false", "  mark-as-spectators: true"));
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    @Test
    void staffSeeAVanishedPlayerAsASpectatorUntilTheyReappear() {
        try (TestClient alex = TestClient.connect("M1Alex", server.port());
             TestClient sam = TestClient.connect("M1Sam", server.port())) {
            Await.until("Sam knows Alex's mode", () -> sam.gameModeOf(alex) == GameMode.SURVIVAL);
            alex.command("vanish");
            Await.until("Sam sees Alex as a spectator", () -> sam.gameModeOf(alex) == GameMode.SPECTATOR);
            Assertions.assertEquals(GameMode.SURVIVAL, alex.ownGameMode(), "Alex's own mode was changed");
            Assertions.assertTrue(sam.sees(alex), "staff stopped seeing the vanished player");
            alex.command("vanish");
            Await.until("Sam sees Alex in survival again", () -> sam.gameModeOf(alex) == GameMode.SURVIVAL);
        }
    }
}
```

- [ ] Run `./gradlew :live-tests:liveTest`. Expect PASS: 20 earlier tests and 4 new ones.
- [ ] Prove each new test can fail, restoring after each: disable `NightVisionFeature.apply`; disable `DoubleShiftListener.onSneak`; disable `SilentChestListener.onInteract` (the chest then opens normally, so Pat sees the lid); make `SpectatorMarkFilter.apply` return at once (both `MarkingLiveTest` and the staff assertion in `SpyLiveTest` fail).
- [ ] Commit: `Add live tests for the spy tools`

---

## Task 6: Docs

- [ ] `CLAUDE.md`: add the `spy` package; record that `SilentChestController` is the host interface the OpenInv module uses, and that a silent chest is ended before the reappear sequence.
- [ ] Record changes made while building in this plan.
- [ ] Run `./gradlew build` and `./gradlew :live-tests:liveTest`.
- [ ] Commit: `Document the spy tools`

---

## Self-check

| Spec requirement | Task |
|---|---|
| Silent chests: types, sneak-placing exception, ender chests, restore on close, move, quit, reappear, disable; spectator clicks allowed; spectate teleports blocked; game-mode changes forced; off while OpenInv is active | 1, 3, 5 |
| Silent chest hidden from staff unless marking is on | 2, 5 |
| Double-shift: 350 ms, remembers the mode, restores on reappear and quit, hint every 5 minutes, logs each switch, ignored in a silent chest | 1, 3, 5 |
| Night vision: no particles, infinite, re-added every 2400 ticks, earlier effect given back | 3, 5 |
| Spectator marking for staff only, never the player's own entry, refreshed one tick after vanish and reappear | 2, 5 |
