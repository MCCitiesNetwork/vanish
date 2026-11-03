# Vanish Plan 4: Features

**Goal:** the protections, restrictions, broadcasts, action bar, state-change commands, custom command messages, server-list adjustment and suggestion filter from spec sections 6, 7 and 8, with live tests for the ones a player can observe.
**Spec:** [docs/superpowers/specs/2026-11-01-vanish-paper-plugin-design.md](../specs/2026-11-01-vanish-paper-plugin-design.md)
**Builds on:** [plan 3](2026-11-03-vanish-3-commands-live.md), merged to `main` as `1314cfc`.

## Series, revised again

Plan 3's series put features and the PacketEvents filters in one plan. They are split: this plan is everything that uses Paper events, and plan 5 is everything that touches packets (the seven filters, spectator marking, silent chests) plus the other spy tools.

| Plan | Scope |
|---|---|
| 1 to 3 | Done |
| **4. Features** (this plan) | Protections, restrictions, broadcasts, action bar, commands on state change, custom command messages, server list, suggestion filter |
| 5. Packets and spy tools | `PacketGate` and its seven filters, spectator marking, silent chests, double-shift switch, night vision |
| 6. Modules | The seven adapter jars |
| 7. Remaining live tests | L, T, R, S and M checks not covered earlier |

## Conventions

`code-style`, `implement`, `testing`, `localisation` (every denial is a `messages.yml` key), `threading` (the chat and suggestion events run off the main thread), `configuration` (one new validation).

## Design settled here

- **Broadcast "staff" means "would see them if vanished".** At reappear the player is visible to everyone, so "can see them now" would make everyone staff. `VisibilityChecker.wouldSee(viewer, target)` applies the visibility rule as if the target were vanished.
- **A silent change sends no broadcast to the player who changed,** as well as none to ordinary players. Staff still get theirs, as the spec says.
- **The advancement check uses the event's message,** not the `announceAdvancements` gamerule: Paper leaves the message null when the gamerule is off, and gamerule names changed across 26.x.
- **`tab-complete-whitelist` regexes are checked at load.** A bad regex fails the load or the reload with the pattern's error, instead of failing every suggestion later.
- **Ordinary vanished players are filtered from suggestions through `VisibilityRegistry`,** which network threads may read. Offline vanished players are never in a viewer's hidden set, so a staff member still gets their names from `/vanish` suggestions.

## Changes made while building

None: every task built and passed as written. Each live test was seen failing with its feature disabled (Task 6).

## Baseline

`main` at `1314cfc`: 187 unit tests and 9 live tests, all passing.

---

## Task 1: Rules

**Files:**
- Create: `core/src/main/java/com/minecraftcitiesnetwork/vanish/core/broadcast/BroadcastMessage.java`, `.../broadcast/BroadcastRule.java`
- Create: `core/.../core/protection/GracePeriod.java`
- Create: `core/.../core/command/StateChangeCommand.java`
- Create: `core/.../core/suggestion/BufferWhitelist.java`
- Modify: `core/.../core/visibility/VisibilityChecker.java` (add `wouldSee`)
- Test: `core/src/test/java/.../core/broadcast/BroadcastRuleTest.java`, `.../protection/GracePeriodTest.java`, `.../command/StateChangeCommandTest.java`, `.../suggestion/BufferWhitelistTest.java`; add to `.../visibility/VisibilityCheckerTest.java`

**Interfaces:**
- `enum BroadcastMessage { NORMAL, STAFF, NONE }`
- `static BroadcastMessage BroadcastRule.decide(boolean playersOnly, boolean staffOnly, boolean staffSeparate, boolean silent, boolean viewerIsSubject, boolean viewerIsStaff)`
- `static boolean GracePeriod.active(Instant reappearedAt, Instant now, long seconds)`
- `record StateChangeCommand(boolean asPlayer, String command)`, `static Optional<StateChangeCommand> StateChangeCommand.parse(String entry, String playerName)`
- `BufferWhitelist.of(List<String> regexes)` (throws `PatternSyntaxException`), `boolean matches(String buffer)`
- `boolean VisibilityChecker.wouldSee(UUID viewer, UUID target)`

- [ ] Write the failing tests.

`BroadcastRuleTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.broadcast;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class BroadcastRuleTest {

    @Test
    void everyoneGetsTheNormalMessageByDefault() {
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, false, false, false, false, false));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, false, false, false, false, true));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, false, false, false, true, false));
    }

    @Test
    void staffGetTheirOwnMessageWhenConfigured() {
        Assertions.assertEquals(BroadcastMessage.STAFF, BroadcastRule.decide(false, false, true, false, false, true));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, false, true, false, false, false));
    }

    @Test
    void playersOnlyLeavesStaffOut() {
        Assertions.assertEquals(BroadcastMessage.NONE, BroadcastRule.decide(true, false, false, false, false, true));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(true, false, false, false, false, false));
    }

    @Test
    void staffOnlyLeavesOrdinaryPlayersAndTheSubjectOut() {
        Assertions.assertEquals(BroadcastMessage.NONE, BroadcastRule.decide(false, true, false, false, false, false));
        Assertions.assertEquals(BroadcastMessage.NONE, BroadcastRule.decide(false, true, false, false, true, false));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, true, false, false, false, true));
    }

    @Test
    void silentSkipsOrdinaryPlayersAndTheSubjectButNotStaff() {
        Assertions.assertEquals(BroadcastMessage.NONE, BroadcastRule.decide(false, false, false, true, false, false));
        Assertions.assertEquals(BroadcastMessage.NONE, BroadcastRule.decide(false, false, false, true, true, false));
        Assertions.assertEquals(BroadcastMessage.NORMAL, BroadcastRule.decide(false, false, false, true, false, true));
    }
}
```

`GracePeriodTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.protection;

import java.time.Instant;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class GracePeriodTest {

    private static final Instant REAPPEARED = Instant.parse("2026-11-03T10:00:00Z");

    @Test
    void theGraceLastsTheConfiguredSeconds() {
        Assertions.assertTrue(GracePeriod.active(REAPPEARED, REAPPEARED.plusSeconds(4), 5));
        Assertions.assertFalse(GracePeriod.active(REAPPEARED, REAPPEARED.plusSeconds(5), 5));
    }

    @Test
    void zeroSecondsMeansNoGrace() {
        Assertions.assertFalse(GracePeriod.active(REAPPEARED, REAPPEARED, 0));
    }
}
```

`StateChangeCommandTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class StateChangeCommandTest {

    @Test
    void thePlayerSlotIsReplaced() {
        Assertions.assertEquals(Optional.of(new StateChangeCommand(false, "say Alex hid")), StateChangeCommand.parse("say <player> hid", "Alex"));
    }

    @Test
    void aPPrefixRunsAsThePlayer() {
        Assertions.assertEquals(Optional.of(new StateChangeCommand(true, "spawn")), StateChangeCommand.parse("[P] spawn", "Alex"));
    }

    @Test
    void aLeadingSpaceAndSlashAreStripped() {
        Assertions.assertEquals(Optional.of(new StateChangeCommand(false, "say hi")), StateChangeCommand.parse("  /say hi", "Alex"));
        Assertions.assertEquals(Optional.of(new StateChangeCommand(true, "spawn")), StateChangeCommand.parse("[P] /spawn", "Alex"));
    }

    @Test
    void anEmptyEntryIsInvalid() {
        Assertions.assertEquals(Optional.empty(), StateChangeCommand.parse("  ", "Alex"));
        Assertions.assertEquals(Optional.empty(), StateChangeCommand.parse("[P] /", "Alex"));
    }
}
```

`BufferWhitelistTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.suggestion;

import java.util.List;
import java.util.regex.PatternSyntaxException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class BufferWhitelistTest {

    @Test
    void aMatchingBufferIsWhitelisted() {
        Assertions.assertTrue(BufferWhitelist.of(List.of("/plot visit .*")).matches("/plot visit Al"));
    }

    @Test
    void theWholeBufferMustMatch() {
        Assertions.assertFalse(BufferWhitelist.of(List.of("/plot")).matches("/plot visit Al"));
    }

    @Test
    void anEmptyListMatchesNothing() {
        Assertions.assertFalse(BufferWhitelist.of(List.of()).matches("/msg "));
    }

    @Test
    void anInvalidRegexFailsWhenTheListIsBuilt() {
        Assertions.assertThrows(PatternSyntaxException.class, () -> BufferWhitelist.of(List.of("/plot (")));
    }
}
```

Add to `VisibilityCheckerTest.java`:

```java
    @Test
    void wouldSeeAppliesTheRuleEvenWhenTheTargetIsVisible() {
        this.vanished.setVanished(TARGET, false);
        this.sessions.put(VIEWER, session(false, 0, 0));
        Assertions.assertFalse(this.checker.wouldSee(VIEWER, TARGET));
        this.sessions.put(VIEWER, session(true, 1, 0));
        Assertions.assertTrue(this.checker.wouldSee(VIEWER, TARGET));
        Assertions.assertTrue(this.checker.wouldSee(TARGET, TARGET));
    }
```

- [ ] Run `./gradlew :core:test`. Expect FAIL: the new classes and `wouldSee` do not exist.
- [ ] Implement.

`BroadcastMessage.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.broadcast;

/** Which message one viewer gets for a vanish or reappear. */
public enum BroadcastMessage {
    NORMAL,
    STAFF,
    NONE
}
```

`BroadcastRule.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.broadcast;

import org.jetbrains.annotations.NotNull;

/** Spec section 6, "Broadcasts". "Staff" means a viewer who would see the player while vanished. */
public final class BroadcastRule {

    private BroadcastRule() {
    }

    public static @NotNull BroadcastMessage decide(boolean playersOnly, boolean staffOnly, boolean staffSeparate,
                                                   boolean silent, boolean viewerIsSubject, boolean viewerIsStaff) {
        if (viewerIsSubject) {
            return silent || staffOnly ? BroadcastMessage.NONE : BroadcastMessage.NORMAL;
        }
        if (viewerIsStaff) {
            if (playersOnly) {
                return BroadcastMessage.NONE;
            }
            return staffSeparate ? BroadcastMessage.STAFF : BroadcastMessage.NORMAL;
        }
        return silent || staffOnly ? BroadcastMessage.NONE : BroadcastMessage.NORMAL;
    }
}
```

`GracePeriod.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.protection;

import java.time.Instant;
import org.jetbrains.annotations.NotNull;

/** Whether a player who just reappeared is still protected from environmental damage. */
public final class GracePeriod {

    private GracePeriod() {
    }

    public static boolean active(@NotNull Instant reappearedAt, @NotNull Instant now, long seconds) {
        return seconds > 0 && now.isBefore(reappearedAt.plusSeconds(seconds));
    }
}
```

`StateChangeCommand.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.command;

import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/** One entry of {@code vanish-commands} or {@code reappear-commands}: console by default, the player with {@code [P]}. */
public record StateChangeCommand(boolean asPlayer, @NotNull String command) {

    private static final String PLAYER_PREFIX = "[P]";

    public static @NotNull Optional<StateChangeCommand> parse(@NotNull String entry, @NotNull String playerName) {
        String text = entry.strip();
        boolean asPlayer = text.startsWith(PLAYER_PREFIX);
        if (asPlayer) {
            text = text.substring(PLAYER_PREFIX.length()).strip();
        }
        if (text.startsWith("/")) {
            text = text.substring(1);
        }
        if (text.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new StateChangeCommand(asPlayer, text.replace("<player>", playerName)));
    }
}
```

`BufferWhitelist.java`:

```java
package com.minecraftcitiesnetwork.vanish.core.suggestion;

import java.util.List;
import java.util.regex.Pattern;
import org.jetbrains.annotations.NotNull;

/** Typed commands whose suggestions are never filtered. Each regex must match the whole buffer. */
public final class BufferWhitelist {

    private final List<Pattern> patterns;

    private BufferWhitelist(@NotNull List<Pattern> patterns) {
        this.patterns = patterns;
    }

    /** @throws java.util.regex.PatternSyntaxException if a regex is invalid */
    public static @NotNull BufferWhitelist of(@NotNull List<String> regexes) {
        return new BufferWhitelist(regexes.stream().map(Pattern::compile).toList());
    }

    public boolean matches(@NotNull String buffer) {
        for (Pattern pattern : this.patterns) {
            if (pattern.matcher(buffer).matches()) {
                return true;
            }
        }
        return false;
    }
}
```

In `VisibilityChecker.java`, add after `canSee`:

```java
    /**
     * Whether the viewer would see the target if the target were vanished. Used to tell staff apart from
     * ordinary players when the target is visible, as at reappear.
     */
    public boolean wouldSee(@NotNull UUID viewer, @NotNull UUID target) {
        if (viewer.equals(target)) {
            return true;
        }
        Session viewerSession = this.sessions.get(viewer);
        if (viewerSession == null) {
            return false;
        }
        Session targetSession = this.sessions.get(target);
        int targetUseLevel = targetSession == null ? 0 : targetSession.access().useLevel();
        return VisibilityRules.canSee(this.policy.get(), viewerSession.access().viewer(), targetUseLevel);
    }
```

Then make `canSee` use it after its own two checks: replace everything in `canSee` after `if (viewer.equals(target) || !this.vanished.isVanished(target)) { return true; }` with `return wouldSee(viewer, target);`.

- [ ] Run `./gradlew :core:test`. Expect PASS: 5 broadcast, 2 grace, 4 state-change, 4 whitelist and 7 checker tests among the module's total.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Add feature rules: broadcasts, grace, state-change commands, whitelist`

---

## Task 2: Validate the whitelist at load

**Files:**
- Modify: `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/settings/CompatibilitySettings.java`
- Test: add to `platform/paper-plugin/src/test/java/.../paper/settings/SettingsLoaderTest.java`

- [ ] Write the failing test:

```java
    @Test
    void anInvalidWhitelistRegexFailsTheLoad(@TempDir Path dataFolder) throws IOException {
        writeBundledWith(dataFolder, "  tab-complete-whitelist: []", "  tab-complete-whitelist: [\"/plot (\"]");
        Assertions.assertThrows(IOException.class, () -> SettingsLoader.load(dataFolder, LOGGER));
    }
```

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*SettingsLoaderTest"`. Expect FAIL: the load succeeds.
- [ ] Implement: give `CompatibilitySettings` a field-free check in its compact constructor, and an accessor for the compiled list:

```java
    public CompatibilitySettings {
        tabCompleteWhitelist = List.copyOf(tabCompleteWhitelist);
        // Compiled here so a bad regex fails the load, not every suggestion afterwards.
        BufferWhitelist.of(tabCompleteWhitelist);
    }

    public @NotNull BufferWhitelist whitelist() {
        return BufferWhitelist.of(this.tabCompleteWhitelist);
    }
```

with `import com.minecraftcitiesnetwork.vanish.core.suggestion.BufferWhitelist;`. `SettingsLoader` already wraps the constructor's exception in an `IOException`.
- [ ] Run the same command and expect PASS, 8 tests.
- [ ] Commit: `Reject an invalid tab-complete whitelist regex at load`

---

## Task 3: Protection and restriction listeners

Server-only glue: these listeners read Bukkit events and call the tested rules from Task 1 and plan 1. Report as not covered by unit tests; the live tests in Task 6 cover what a client can observe.

**Files:** create in `platform/paper-plugin/src/main/java/com/minecraftcitiesnetwork/vanish/paper/feature/`:
- `ProtectionListener.java`, `RestrictionListener.java`, `ChatListener.java`, `CommandListener.java`

- [ ] Implement `ProtectionListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.protection.GracePeriod;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.settings.InvisibilitySettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockCanBuildEvent;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

/** Spec section 7, "Protections". Every handler does nothing for a visible player. */
public final class ProtectionListener implements Listener {

    private static final Set<EntityDamageEvent.DamageCause> ENVIRONMENTAL = EnumSet.of(
            EntityDamageEvent.DamageCause.FALLING_BLOCK, EntityDamageEvent.DamageCause.FALL,
            EntityDamageEvent.DamageCause.LAVA, EntityDamageEvent.DamageCause.BLOCK_EXPLOSION,
            EntityDamageEvent.DamageCause.VOID, EntityDamageEvent.DamageCause.FIRE,
            EntityDamageEvent.DamageCause.FIRE_TICK, EntityDamageEvent.DamageCause.DROWNING,
            EntityDamageEvent.DamageCause.SUFFOCATION, EntityDamageEvent.DamageCause.LIGHTNING);
    private static final Set<Material> SCULK = EnumSet.of(Material.SCULK_SENSOR, Material.CALIBRATED_SCULK_SENSOR,
            Material.SCULK_SHRIEKER);
    private static final double PLACE_DISTANCE_SQUARED = 2;

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final Sessions sessions;
    private final Clock clock;
    private final Map<UUID, Instant> reappearedAt = new ConcurrentHashMap<>();

    public ProtectionListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                              @NotNull Sessions sessions, @NotNull Clock clock) {
        this.settings = settings;
        this.vanished = vanished;
        this.sessions = sessions;
        this.clock = clock;
    }

    private boolean isVanished(@NotNull Player player) {
        return this.vanished.isVanished(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(@NotNull EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        InvisibilitySettings invisibility = this.settings.get().invisibility();
        if (isVanished(player) && invisibility.disableDamage()) {
            event.setCancelled(true);
            return;
        }
        Instant reappeared = this.reappearedAt.get(player.getUniqueId());
        if (reappeared != null && ENVIRONMENTAL.contains(event.getCause())
                && GracePeriod.active(reappeared, this.clock.instant(), invisibility.postReappearDamageGraceSeconds())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        this.reappearedAt.put(event.getPlayer().getUniqueId(), this.clock.instant());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        this.reappearedAt.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(@NotNull FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && isVanished(player)
                && this.settings.get().invisibility().disableHunger() && event.getFoodLevel() <= player.getFoodLevel()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(@NotNull EntityTargetEvent event) {
        if (event.getTarget() instanceof Player player && isVanished(player) && this.settings.get().invisibility().disableMobTarget()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBuild(@NotNull BlockCanBuildEvent event) {
        if (event.isBuildable() || !this.settings.get().invisibility().allowPlacingOnVanished()) {
            return;
        }
        Location block = event.getBlock().getLocation();
        for (Player player : event.getBlock().getWorld().getPlayers()) {
            if (!player.equals(event.getPlayer()) && isVanished(player) && player.getGameMode() != GameMode.SPECTATOR
                    && player.getLocation().distanceSquared(block) <= PLACE_DISTANCE_SQUARED) {
                event.setBuildable(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPhysical(@NotNull PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.PHYSICAL || block == null || !isVanished(event.getPlayer())) {
            return;
        }
        Material type = block.getType();
        InvisibilitySettings invisibility = this.settings.get().invisibility();
        if (type == Material.FARMLAND
                || (invisibility.disablePressurePlates() && (Tag.PRESSURE_PLATES.isTagged(type) || type == Material.TRIPWIRE))
                || (invisibility.preventSculkActivation() && SCULK.contains(type))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFrostWalker(@NotNull EntityBlockFormEvent event) {
        if (event.getEntity() instanceof Player player && isVanished(player) && event.getNewState().getType() == Material.FROSTED_ICE) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onGameEvent(@NotNull BlockReceiveGameEvent event) {
        if (event.getEntity() instanceof Player player && isVanished(player) && this.settings.get().invisibility().preventSculkActivation()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(@NotNull EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player) || !isVanished(player)) {
            return;
        }
        Session session = this.sessions.get(player.getUniqueId());
        boolean pickups = session != null && session.itemPickups();
        boolean ownInventoryLocked = this.settings.get().restrictions().preventOwnInventory()
                && !player.hasPermission(Permissions.OWN_INVENTORY_BYPASS);
        if (!pickups || ownInventoryLocked) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onAdvancement(@NotNull PlayerAdvancementDoneEvent event) {
        Component message = event.message();
        // Paper leaves the message null when the server does not announce advancements.
        if (message != null && isVanished(event.getPlayer()) && this.settings.get().invisibility().hideAdvancements()) {
            event.message(null);
            event.getPlayer().sendMessage(message);
        }
    }
}
```

- [ ] Implement `RestrictionListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.RestrictionSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Spec section 7, "Restrictions". Each is off by default and has a bypass permission. */
public final class RestrictionListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final MessageContainer messages;

    public RestrictionListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                               @NotNull MessageContainer messages) {
        this.settings = settings;
        this.vanished = vanished;
        this.messages = messages;
    }

    /** Whether the restriction applies: the player is vanished, the setting is on, and they lack the bypass. */
    private boolean restricted(@NotNull Player player, boolean enabled, @NotNull String bypass) {
        return enabled && this.vanished.isVanished(player.getUniqueId()) && !player.hasPermission(bypass);
    }

    private void deny(@NotNull Player player, @NotNull String key) {
        player.sendMessage(this.messages.messageFor(key));
    }

    private @NotNull RestrictionSettings restrictions() {
        return this.settings.get().restrictions();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onHit(@NotNull EntityDamageByEntityEvent event) {
        Player attacker = attacker(event);
        if (attacker != null && restricted(attacker, restrictions().preventHittingEntities(), Permissions.DAMAGE_BYPASS)) {
            event.setCancelled(true);
            deny(attacker, MessageKeys.RESTRICTION_ENTITY_HIT_DENIED);
        }
    }

    private static @Nullable Player attacker(@NotNull EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return player;
        }
        if (event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(@NotNull PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (restricted(player, restrictions().preventDroppingItems(), Permissions.DROP_BYPASS)) {
            event.setCancelled(true);
        } else if (restricted(player, restrictions().preventOwnInventory(), Permissions.OWN_INVENTORY_BYPASS)) {
            event.setCancelled(true);
            deny(player, MessageKeys.RESTRICTION_INVENTORY_MODIFY_DENIED);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(@NotNull BlockBreakEvent event) {
        if (restricted(event.getPlayer(), restrictions().preventBlockBreaking(), Permissions.BREAK_BYPASS)) {
            event.setCancelled(true);
            deny(event.getPlayer(), MessageKeys.RESTRICTION_BLOCK_BREAK_DENIED);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(@NotNull BlockPlaceEvent event) {
        if (restricted(event.getPlayer(), restrictions().preventBlockPlacing(), Permissions.PLACE_BYPASS)) {
            event.setCancelled(true);
            deny(event.getPlayer(), MessageKeys.RESTRICTION_BLOCK_PLACE_DENIED);
        }
    }

    @EventHandler
    public void onInteract(@NotNull PlayerInteractEvent event) {
        if (!restricted(event.getPlayer(), restrictions().preventInteract(), Permissions.INTERACT_BYPASS)) {
            return;
        }
        event.setCancelled(true);
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.PHYSICAL && block != null && !block.getType().isAir()) {
            deny(event.getPlayer(), MessageKeys.RESTRICTION_BLOCK_INTERACT_DENIED);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInventoryClick(@NotNull InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        boolean own = event.getView().getTopInventory().getType() == InventoryType.CRAFTING;
        boolean denied = own
                ? restricted(player, restrictions().preventOwnInventory(), Permissions.OWN_INVENTORY_BYPASS)
                : restricted(player, restrictions().preventOtherInventory(), Permissions.OTHER_INVENTORY_BYPASS);
        if (denied) {
            event.setCancelled(true);
            deny(player, MessageKeys.RESTRICTION_INVENTORY_MODIFY_DENIED);
            if (own) {
                player.updateInventory();
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCreative(@NotNull InventoryCreativeEvent event) {
        if (event.getWhoClicked() instanceof Player player
                && restricted(player, restrictions().preventCreativeGrab(), Permissions.CREATIVE_BYPASS)) {
            event.setResult(Event.Result.DENY);
            deny(player, MessageKeys.RESTRICTION_CREATIVE_ITEM_DENIED);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpectatorTeleport(@NotNull PlayerTeleportEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE
                && restricted(event.getPlayer(), restrictions().preventSpectatorTeleport(), Permissions.SPECTATOR_TELEPORT_BYPASS)) {
            event.setCancelled(true);
            deny(event.getPlayer(), MessageKeys.RESTRICTION_SPECTATOR_TELEPORT_DENIED);
        }
    }
}
```

- [ ] Implement `ChatListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.chat.ChatDecision;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** The {@code require-chat-suffix} rule. Runs on a chat thread, so it reads only thread-safe state. */
public final class ChatListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final MessageContainer messages;

    public ChatListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                        @NotNull MessageContainer messages) {
        this.settings = settings;
        this.vanished = vanished;
        this.messages = messages;
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(@NotNull AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!this.vanished.isVanished(player.getUniqueId())) {
            return;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        switch (this.settings.get().invisibility().chatSuffixRule().decide(plain)) {
            case ChatDecision.Send send -> {
                if (!send.message().equals(plain)) {
                    event.message(Component.text(send.message()));
                }
            }
            case ChatDecision.Denied _ -> {
                event.setCancelled(true);
                player.sendMessage(this.messages.messageFor(MessageKeys.RESTRICTION_CHAT_DENIED));
            }
            case ChatDecision.MissingSuffix missing -> {
                event.setCancelled(true);
                player.sendMessage(this.messages.messageFor(MessageKeys.RESTRICTION_CHAT_SUFFIX_WARNING,
                        MessageContainer.value("suffix", missing.suffix())));
                player.sendMessage(this.messages.messageFor(MessageKeys.RESTRICTION_CHAT_SUFFIX_RESEND)
                        .clickEvent(ClickEvent.suggestCommand(plain + missing.suffix())));
            }
        }
    }
}
```

- [ ] Implement `CommandListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.command.CommandListRule;
import com.minecraftcitiesnetwork.vanish.core.command.CommandTemplateMatcher;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.command.VanishCommands;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.CommandRestrictionSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.jetbrains.annotations.NotNull;

/** The vanished command list, and custom replies when someone targets a vanished player in a command. */
public final class CommandListener implements Listener {

    private static final Set<String> OWN_LABELS = Set.of(VanishCommands.ROOT, VanishCommands.ROOT_ALIAS, VanishCommands.LIST_SHORTCUT);

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final VisibilityChecker checker;
    private final MessageContainer messages;
    private final Server server;

    public CommandListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                           @NotNull VisibilityChecker checker, @NotNull MessageContainer messages, @NotNull Server server) {
        this.settings = settings;
        this.vanished = vanished;
        this.checker = checker;
        this.messages = messages;
        this.server = server;
    }

    @EventHandler(ignoreCancelled = true)
    public void onRestrictedCommand(@NotNull PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        CommandRestrictionSettings commands = this.settings.get().restrictions().commands();
        if (this.vanished.isVanished(player.getUniqueId()) && !player.hasPermission(Permissions.COMMANDS_BYPASS)
                && CommandListRule.isBlocked(event.getMessage(), commands.list(), commands.useAsWhitelist(), OWN_LABELS)) {
            event.setCancelled(true);
            player.sendMessage(this.messages.messageFor(MessageKeys.RESTRICTION_COMMAND_ACCESS_DENIED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommandTargetingVanished(@NotNull PlayerCommandPreprocessEvent event) {
        Player sender = event.getPlayer();
        for (Map.Entry<String, String> template : this.settings.get().invisibility().customCommandMessages().entrySet()) {
            Optional<String> name = CommandTemplateMatcher.target(template.getKey(), event.getMessage());
            if (name.isEmpty()) {
                continue;
            }
            Player target = this.server.getPlayerExact(name.get());
            if (target != null && this.vanished.isVanished(target.getUniqueId())
                    && !this.checker.canSee(sender.getUniqueId(), target.getUniqueId())) {
                event.setCancelled(true);
                // The reply comes from settings.yml, so names go in as plain values, never as markup.
                sender.sendMessage(MiniMessage.miniMessage().deserialize(template.getValue(),
                        MessageContainer.value("player", sender.getName()), MessageContainer.value("vanished", name.get())));
            }
            return;
        }
    }
}
```

- [ ] Run `./gradlew build`. Expect `BUILD SUCCESSFUL` with no warnings.
- [ ] Commit: `Add protection, restriction, chat and command listeners`

---

## Task 4: Broadcasts, action bar, state-change commands, server list, suggestions

Server-only glue, as in Task 3.

**Files:** create in `.../paper/feature/`: `BroadcastListener.java`, `ActionBarTask.java`, `StateChangeCommandListener.java`, `ServerListListener.java`, `SuggestionFilterListener.java`, `Features.java`

**Interfaces:** `static void Features.register(VanishPlugin plugin)`, called from `onEnable` after `VanishCommands.register`. `VanishPlugin` gains `registry()` returning its `VisibilityRegistry`.

- [ ] Implement `BroadcastListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.broadcast.BroadcastMessage;
import com.minecraftcitiesnetwork.vanish.core.broadcast.BroadcastRule;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.BroadcastAudience;
import com.minecraftcitiesnetwork.vanish.paper.settings.BroadcastSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** Fake leave and join lines when a player vanishes or reappears. */
public final class BroadcastListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VisibilityChecker checker;
    private final MessageContainer messages;

    public BroadcastListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VisibilityChecker checker,
                             @NotNull MessageContainer messages) {
        this.settings = settings;
        this.checker = checker;
        this.messages = messages;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVanish(@NotNull PostPlayerHideEvent event) {
        if (this.settings.get().messages().broadcast().fakeQuitOnVanish()) {
            broadcast(event.getPlayer(), event.isSilent(), MessageKeys.BROADCAST_VANISH, MessageKeys.BROADCAST_VANISH_STAFF);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        if (this.settings.get().messages().broadcast().fakeJoinOnReappear()) {
            broadcast(event.getPlayer(), event.isSilent(), MessageKeys.BROADCAST_REAPPEAR, MessageKeys.BROADCAST_REAPPEAR_STAFF);
        }
    }

    private void broadcast(@NotNull Player subject, boolean silent, @NotNull String normalKey, @NotNull String staffKey) {
        BroadcastSettings broadcast = this.settings.get().messages().broadcast();
        BroadcastAudience audience = broadcast.audienceType();
        for (Player viewer : subject.getServer().getOnlinePlayers()) {
            boolean isSubject = viewer.equals(subject);
            BroadcastMessage message = BroadcastRule.decide(audience == BroadcastAudience.PLAYERS_ONLY,
                    audience == BroadcastAudience.STAFF_ONLY, broadcast.staffSeparateMessage(), silent, isSubject,
                    !isSubject && this.checker.wouldSee(viewer.getUniqueId(), subject.getUniqueId()));
            String key = switch (message) {
                case NORMAL -> normalKey;
                case STAFF -> staffKey;
                case NONE -> null;
            };
            if (key != null) {
                viewer.sendMessage(this.messages.messageFor(key, MessageContainer.value("player", subject.getName())));
            }
        }
    }
}
```

- [ ] Implement `ActionBarTask.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Every 40 ticks, reminds vanished players on the action bar. An error for one player is logged once. */
public final class ActionBarTask implements Runnable {

    public static final long PERIOD_TICKS = 40;

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final MessageContainer messages;
    private final Server server;
    private final Logger logger;
    private final AtomicBoolean errorLogged = new AtomicBoolean();

    public ActionBarTask(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                         @NotNull MessageContainer messages, @NotNull Server server, @NotNull Logger logger) {
        this.settings = settings;
        this.vanished = vanished;
        this.messages = messages;
        this.server = server;
        this.logger = logger;
    }

    @Override
    public void run() {
        if (!this.settings.get().messages().displayActionBar()) {
            return;
        }
        for (UUID id : this.vanished.onlineVanished()) {
            Player player = this.server.getPlayer(id);
            if (player == null) {
                continue;
            }
            try {
                player.sendActionBar(this.messages.messageFor(MessageKeys.VANISH_ACTION_BAR));
            } catch (RuntimeException ex) {
                if (this.errorLogged.compareAndSet(false, true)) {
                    this.logger.log(Level.WARNING, "Could not send the vanish action bar; further errors are not logged.", ex);
                }
            }
        }
    }
}
```

- [ ] Implement `StateChangeCommandListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.vanish.api.event.PlayerVanishStateChangeEvent;
import com.minecraftcitiesnetwork.vanish.core.command.StateChangeCommand;
import com.minecraftcitiesnetwork.vanish.paper.settings.InvisibilitySettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** Runs {@code vanish-commands} and {@code reappear-commands} when a player's state changes. */
public final class StateChangeCommandListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final Server server;
    private final Logger logger;

    public StateChangeCommandListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull Server server,
                                      @NotNull Logger logger) {
        this.settings = settings;
        this.server = server;
        this.logger = logger;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onStateChange(@NotNull PlayerVanishStateChangeEvent event) {
        InvisibilitySettings invisibility = this.settings.get().invisibility();
        List<String> entries = event.isVanishing() ? invisibility.vanishCommands() : invisibility.reappearCommands();
        for (String entry : entries) {
            Optional<StateChangeCommand> command = StateChangeCommand.parse(entry, event.playerName());
            if (command.isEmpty()) {
                this.logger.warning("Ignoring an empty entry in vanish-commands or reappear-commands: '" + entry + "'");
                continue;
            }
            if (command.get().asPlayer()) {
                Player player = this.server.getPlayer(event.playerId());
                if (player != null) {
                    player.performCommand(command.get().command());
                }
            } else {
                this.server.dispatchCommand(this.server.getConsoleSender(), command.get().command());
            }
        }
    }
}
```

- [ ] Implement `ServerListListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.settings.ServerListSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** Leaves vanished players out of the server list's count and hover list. */
public final class ServerListListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final Logger logger;
    private final AtomicBoolean errorLogged = new AtomicBoolean();

    public ServerListListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                              @NotNull Logger logger) {
        this.settings = settings;
        this.vanished = vanished;
        this.logger = logger;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPing(@NotNull PaperServerListPingEvent event) {
        try {
            ServerListSettings serverList = this.settings.get().serverList();
            Set<UUID> hidden = this.vanished.onlineVanished();
            if (hidden.isEmpty()) {
                return;
            }
            if (serverList.adjustOnlineCount()) {
                event.setNumPlayers(Math.max(0, event.getNumPlayers() - hidden.size()));
            }
            if (serverList.adjustPlayerSample()) {
                event.getListedPlayers().removeIf(listed -> hidden.contains(listed.id()));
            }
        } catch (RuntimeException ex) {
            if (this.errorLogged.compareAndSet(false, true)) {
                this.logger.log(Level.WARNING, "Could not adjust the server list; further errors are not logged.", ex);
            }
        }
    }
}
```

- [ ] Implement `SuggestionFilterListener.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.destroystokyo.paper.event.brigadier.AsyncPlayerSendSuggestionsEvent;
import com.minecraftcitiesnetwork.vanish.core.suggestion.SuggestionNameFilter;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.mojang.brigadier.Message;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Spec section 8.1. Paper fires this event for every suggestion the server sends, from its tab-complete
 * threads or the main thread, so it reads only the registry and the settings reference.
 */
public final class SuggestionFilterListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VisibilityRegistry registry;

    public SuggestionFilterListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VisibilityRegistry registry) {
        this.settings = settings;
        this.registry = registry;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    @SuppressWarnings("UnstableApiUsage")
    public void onSuggestions(@NotNull AsyncPlayerSendSuggestionsEvent event) {
        if (this.registry.nobodyHidden()) {
            return;
        }
        Set<String> hidden = this.registry.hiddenNamesFor(event.getPlayer().getUniqueId());
        if (hidden.isEmpty() || this.settings.get().compatibility().whitelist().matches(event.getBuffer())) {
            return;
        }
        Suggestions suggestions = event.getSuggestions();
        List<Suggestion> kept = new ArrayList<>();
        for (Suggestion suggestion : suggestions.getList()) {
            Message tooltip = suggestion.getTooltip();
            boolean mentions = SuggestionNameFilter.mentionsHiddenName(suggestion.getText(), hidden)
                    || (tooltip != null && SuggestionNameFilter.mentionsHiddenName(tooltip.getString(), hidden));
            if (!mentions) {
                kept.add(suggestion);
            }
        }
        if (kept.size() != suggestions.getList().size()) {
            event.setSuggestions(new Suggestions(suggestions.getRange(), kept));
        }
    }
}
```

`whitelist()` compiles the regexes on each call. That is cheap for a handful of patterns and only happens when someone hidden from the viewer could be suggested. If profiling ever shows it, cache the compiled list on the settings record.

- [ ] Implement `Features.java`:

```java
package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.time.Clock;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;

/** Registers every feature listener and task. Each reads its setting when it runs, so a reload needs nothing here. */
public final class Features {

    private Features() {
    }

    public static void register(@NotNull VanishPlugin plugin) {
        PluginManager plugins = plugin.getServer().getPluginManager();
        plugins.registerEvents(new ProtectionListener(plugin.settings(), plugin.vanishedPlayers(), plugin.sessions(),
                Clock.systemUTC()), plugin);
        plugins.registerEvents(new RestrictionListener(plugin.settings(), plugin.vanishedPlayers(), plugin.messages()), plugin);
        plugins.registerEvents(new ChatListener(plugin.settings(), plugin.vanishedPlayers(), plugin.messages()), plugin);
        plugins.registerEvents(new CommandListener(plugin.settings(), plugin.vanishedPlayers(), plugin.checker(),
                plugin.messages(), plugin.getServer()), plugin);
        plugins.registerEvents(new BroadcastListener(plugin.settings(), plugin.checker(), plugin.messages()), plugin);
        plugins.registerEvents(new StateChangeCommandListener(plugin.settings(), plugin.getServer(), plugin.getLogger()), plugin);
        plugins.registerEvents(new ServerListListener(plugin.settings(), plugin.vanishedPlayers(), plugin.getLogger()), plugin);
        plugins.registerEvents(new SuggestionFilterListener(plugin.settings(), plugin.registry()), plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, new ActionBarTask(plugin.settings(), plugin.vanishedPlayers(),
                plugin.messages(), plugin.getServer(), plugin.getLogger()), ActionBarTask.PERIOD_TICKS, ActionBarTask.PERIOD_TICKS);
    }
}
```

- [ ] In `VanishPlugin`, add a `registry()` accessor returning `this.registry`, and call `Features.register(this);` right after `VanishCommands.register(this);`, importing `com.minecraftcitiesnetwork.vanish.paper.feature.Features`.
- [ ] Run `./gradlew build`. Expect `BUILD SUCCESSFUL` with no warnings.
- [ ] Commit: `Add broadcasts, action bar, state-change commands, server list and suggestion filter`

---

## Task 5: Live-test client support

**Files:**
- Modify: `live-tests/src/test/java/com/minecraftcitiesnetwork/vanish/live/TestClient.java`

**Interfaces:**
- `List<String> TestClient.suggestions(String text)`: sends a suggestion request and waits for the server's answer
- `static ServerStatusInfo TestClient.ping(int port)`: a server-list ping

- [ ] Add to `TestClient`, with imports for `ServerboundCommandSuggestionPacket`, `ClientboundCommandSuggestionsPacket`, `ServerStatusInfo`, `MinecraftConstants`, `CompletableFuture`, `AtomicInteger` and `Arrays`:

```java
    private final AtomicInteger nextTransaction = new AtomicInteger(1);
    private final Map<Integer, CompletableFuture<List<String>>> pendingSuggestions = new ConcurrentHashMap<>();

    /** Asks the server for suggestions, as a client does when the player presses Tab. */
    @NotNull List<String> suggestions(@NotNull String text) {
        int transaction = this.nextTransaction.getAndIncrement();
        CompletableFuture<List<String>> answer = new CompletableFuture<>();
        this.pendingSuggestions.put(transaction, answer);
        this.session.send(new ServerboundCommandSuggestionPacket(transaction, text));
        try {
            return answer.get(Await.TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (java.util.concurrent.TimeoutException ex) {
            // Paper sends nothing when no suggestion is left, so silence means none.
            return List.of();
        } catch (InterruptedException | java.util.concurrent.ExecutionException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Pings the server list, as the multiplayer screen does. */
    static @NotNull ServerStatusInfo ping(int port) {
        CompletableFuture<ServerStatusInfo> answer = new CompletableFuture<>();
        ClientSession pinger = ClientNetworkSessionFactory.factory()
                .setRemoteSocketAddress(new InetSocketAddress("127.0.0.1", port))
                .setProtocol(new MinecraftProtocol())
                .create();
        pinger.setFlag(MinecraftConstants.SERVER_INFO_HANDLER_KEY, (session, info) -> answer.complete(info));
        pinger.connect();
        try {
            return answer.get(Await.TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (InterruptedException | java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException ex) {
            throw new IllegalStateException("The server list ping got no answer", ex);
        } finally {
            pinger.disconnect(Component.text("Ping finished"));
        }
    }
```

and a case in `receive`, before `default`:

```java
            case ClientboundCommandSuggestionsPacket answer -> {
                CompletableFuture<List<String>> pending = this.pendingSuggestions.remove(answer.getTransactionId());
                if (pending != null) {
                    pending.complete(Arrays.asList(answer.getMatches()));
                }
            }
```

Import `TimeoutException` and `ExecutionException` instead of qualifying them. A suggestion request with no answer waits the full timeout, so tests ask only where an answer is expected or where waiting is the point.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Teach the live-test client suggestions and server-list pings`

---

## Task 6: Live tests

**Files:**
- Create: `live-tests/src/test/java/com/minecraftcitiesnetwork/vanish/live/FeatureLiveTest.java`
- Create: `live-tests/src/test/java/com/minecraftcitiesnetwork/vanish/live/SuggestionLiveTest.java`

**Why a second server for suggestions:** the leak the filter exists for is the op bypass. Vanilla's player-name suggestions skip visibility for holders of `paper.bypass-visibility.tab-completion`, which defaults to op. So the test needs an op who cannot see vanished players, which `see-permission-enabled: false` gives: nobody sees vanished players, ops included. Vanilla then offers the vanished name to the op, and only Vanish's filter takes it out.

- [ ] Write `FeatureLiveTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.geysermc.mcprotocollib.protocol.data.status.PlayerInfo;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Broadcasts and the server list, as ordinary players and the multiplayer screen see them. */
class FeatureLiveTest {

    private static final Duration SETTLE = Duration.ofSeconds(2);

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = LiveServer.start(List.of("B1Alex", "B2Alex", "P1Alex"), Map.of());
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
    void vanishingAndReappearingAreAnnouncedAsLeavingAndJoining() {
        try (TestClient alex = join("B1Alex"); TestClient pat = join("B1Pat")) {
            alex.command("vanish");
            Await.until("Pat is told Alex left", () -> pat.received("B1Alex left the game"));
            alex.command("vanish");
            Await.until("Pat is told Alex joined", () -> pat.received("B1Alex joined the game"));
        }
    }

    @Test
    void aSilentVanishIsAnnouncedToNobody() {
        try (TestClient alex = join("B2Alex"); TestClient pat = join("B2Pat")) {
            alex.command("vanish on -s");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            Await.pause(SETTLE);
            Assertions.assertFalse(pat.received("B2Alex left the game"), "a silent vanish was announced");
            Assertions.assertFalse(alex.received("B2Alex left the game"), "a silent vanish was announced to the player");
        }
    }

    @Test
    void theServerListLeavesOutVanishedPlayers() {
        try (TestClient alex = join("P1Alex"); TestClient pat = join("P1Pat")) {
            int before = TestClient.ping(server.port()).getPlayerInfo().getOnlinePlayers();
            alex.command("vanish");
            Await.until("Pat sees nothing of Alex", () -> pat.seesNothingOf(alex));
            PlayerInfo after = TestClient.ping(server.port()).getPlayerInfo();
            Assertions.assertEquals(before - 1, after.getOnlinePlayers(), "the online count still includes Alex");
            Assertions.assertTrue(after.getPlayers().stream().noneMatch(profile -> profile.getId().equals(alex.id())),
                    "the hover list still names Alex");
        }
    }
}
```

- [ ] Write `SuggestionLiveTest.java`:

```java
package com.minecraftcitiesnetwork.vanish.live;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Spec section 8.1 and test T1's op case: an op who cannot see a vanished player is not offered their name. */
class SuggestionLiveTest {

    private static LiveServer server;

    @BeforeAll
    static void startServer() throws IOException {
        // Nobody sees vanished players, ops included; ops still bypass vanilla's own suggestion filter.
        server = LiveServer.start(List.of("S1Alex", "S1Op"), Map.of("  see-permission-enabled: true", "  see-permission-enabled: false"));
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        List<String> problems = server.vanishProblems();
        server.close();
        Assertions.assertEquals(List.of(), problems, "Vanish logged warnings or errors");
    }

    @Test
    void anOpIsNotOfferedAVanishedPlayersName() {
        try (TestClient alex = TestClient.connect("S1Alex", server.port());
             TestClient op = TestClient.connect("S1Op", server.port());
             TestClient lee = TestClient.connect("S1Lee", server.port())) {
            Await.until("the op is offered Alex before the vanish", () -> op.suggestions("/msg S1").contains("S1Alex"));
            alex.command("vanish");
            Await.until("the op sees nothing of Alex", () -> op.seesNothingOf(alex));
            List<String> offered = op.suggestions("/msg S1");
            Assertions.assertTrue(offered.contains("S1Lee"), "the control name is missing, so the test proves nothing: " + offered);
            Assertions.assertFalse(offered.contains("S1Alex"), "a vanished name was suggested: " + offered);
        }
    }
}
```

- [ ] Run `./gradlew :live-tests:liveTest`. Expect PASS: the 9 tests from plan 3 and the 4 new ones.
- [ ] Prove the new tests can fail, one change at a time, restoring each:
  1. Make `SuggestionFilterListener.onSuggestions` return at its first line. Expect `anOpIsNotOfferedAVanishedPlayersName` to fail.
  2. Make `BroadcastListener.onVanish` return at its first line. Expect `vanishingAndReappearingAreAnnouncedAsLeavingAndJoining` to fail.
  3. Make `ServerListListener.onPing` return at its first line. Expect `theServerListLeavesOutVanishedPlayers` to fail.
  4. In `BroadcastRule`, return `NORMAL` for every viewer. Expect `aSilentVanishIsAnnouncedToNobody` to fail.
- [ ] Commit: `Add live tests: broadcasts, silent vanish, server list, op suggestions`

---

## Task 7: Docs

- [ ] In `CLAUDE.md`, add `feature` to the package table: protections, restrictions, chat, commands, broadcasts, action bar, state-change commands, server list, suggestion filter. Add to "Traps": the suggestion filter's live test needs `see-permission-enabled: false`, because ops see vanished players by default and also bypass vanilla's suggestion filter.
- [ ] Record any change made while building in this plan's "Changes made while building" section.
- [ ] Run `./gradlew build` and `./gradlew :live-tests:liveTest`.
- [ ] Commit: `Document features`

---

## Self-check

| Spec requirement | Task |
|---|---|
| Protections: damage, grace, hunger, mobs, placing, plates, crops, Frost Walker, sculk, pickups, advancements (section 7) | 1, 3 |
| Restrictions with bypasses and denial messages (section 7) | 3 |
| Command list and custom command messages (section 7) | 3 |
| Chat suffix (section 7) | 3 |
| Broadcasts with audience, staff message and silent (section 7) | 1, 4, 6 |
| Action bar every 40 ticks, errors logged once (section 7) | 4 |
| State-change commands (section 7) | 1, 4 |
| Server list count and hover list (section 8) | 4, 6 |
| Suggestion filter on `AsyncPlayerSendSuggestionsEvent`, whitelist, tooltips (section 8.1) | 1, 2, 4, 6 |

Out of this plan: the sleep message count (a packet rewrite) and the other packet filters, spectator marking, silent chests, double-shift switching and night vision (plan 5).
