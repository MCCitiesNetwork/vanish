# Vanish: Paper plugin design

Date: 2026-11-01

## 1. Goal

Vanish lets staff become undetectable to ordinary players on a Paper server, while staff with permission can still see them. Being undetectable covers the world, the tab list, command suggestions, the server list and side effects such as sounds and sensors.

### Success criteria

- A player who cannot see a vanished player gets no sign of them through any channel in section 8, including during that player's join.
- The plugin loads only on Paper 26.3 or later with PacketEvents present.
- Other plugins can compile against the `api` module alone and get the service from Bukkit's `ServicesManager`.
- Removing every module jar leaves the core plugin fully working.

### Constraints

| Constraint | Decision | Why |
|---|---|---|
| Server | Paper only, 26.3 or later | One code path, no version shims |
| Packets | PacketEvents 2.14.0 or later, required | 2.14.0 is the first release supporting 26.3 |
| Network | One server, local storage | Proxy support would be a separate project |
| Hiding | `hidePlayer` is the only method, so no setting chooses one | PacketEvents is mandatory, so one method covers every case |
| Tab list | A vanished player is never shown in tab to someone who cannot see them | Showing them defeats the purpose |
| Packet filters | Always on, with no admin switches | Every switch is another way to open a leak |

### Conventions

This project follows `paper-plugin-playbook`:

| Design area | Skill |
|---|---|
| Build and layout | `project-setup`, `code-style` |
| `settings.yml` and reload | `configuration` |
| Vanish state | `database` |
| Player-facing text | `localisation` |
| Commands and permissions | `commands` |
| Storage work, scheduling | `threading` |
| Optional integrations | `modules` |
| Tests | `testing`; live tests use MCProtocolLib rather than the playbook's plugwright (section 11) |
| Versioning and publishing | `release` |

### Out of scope

- MySQL storage, cross-server sync and proxy modules.
- Vanishing while staying visible in the tab list or in the game.
- A vanish scoreboard and vanish targets.

## 2. Architecture

### Project layout

```
vanish/
  buildSrc/                  vanish-conventions, vanish-shared-relocation, paper-adapter
  gradle/libs.versions.toml  Every version
  gradle.properties          Project version
  config/checkstyle/
  api/                       VanishApi, events
  core/                      Rules with no Paper dependency
  platform/
    paper-plugin/            The plugin. Jar name: vanish-paper-<version>.jar
    adapters/
      essentials-adapter/
      libsdisguises-adapter/
      discordsrv-adapter/
      openinv-adapter/
      placeholderapi-adapter/
      vault-adapter/
      namebook-adapter/
  live-tests/                Live-server tests with real 26.3 clients, never part of build
    test-companion/          Test-only plugin with a Cloud test command for T1, never shipped
```

`platform:paper-plugin` depends on `core` and `api`. `core` does not depend on `api`, because `api` exposes Paper to anything that depends on it.

- **`api` depends on Paper:** this is the permitted exception, because its events extend Bukkit `Event` and it registers through Bukkit's `ServicesManager`. It uses `compileOnlyApi` plus `testRuntimeOnly`.
- **`core` has no Paper dependency,** so the build rejects a Bukkit import there and its rules test without a server.
- **Persistence lives in `platform:paper-plugin`, not `core`,** because plugin-infrastructure's `SchemaMigrator` imports Paper, and using it beats hand-rolling a migrator.

### Build

- **Base package:** `com.minecraftcitiesnetwork.vanish`. Group `com.minecraftcitiesnetwork`. Author Technofied.
- **Versions:** Java 25, Paper 26.3, Cloud Minecraft 2.0.1 with Cloud 2.1.0. `plugin-infrastructure` is `1.0.0-SNAPSHOT` from `https://maven.minecraftcitiesnetwork.com/snapshots`.
- **Shaded and relocated** under `com.minecraftcitiesnetwork.vanish.libraries`, through `vanish-shared-relocation`: `com.minecraftcitiesnetwork.pluginInfrastructure`, `org.spongepowered`, `io.leangen.geantyref`, `org.yaml`, `org.apache.ibatis`, `org.sqlite`, `org.incendo.cloud`.
- **Not shaded:** PacketEvents, which is a separate plugin the server must have installed.
- **No Minecraft internals:** the plugin uses `paper-api` and PacketEvents only, with no NMS access.
- **Folia is not supported.**

### `paper-plugin.yml`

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
permissions: {} # Section 4 lists every node. Each is declared with a description and default.
```

Module class loaders are parented to the host's, so the `join-classpath` entries are what make these plugins' classes reachable from module jars.

The exact PacketEvents plugin name is confirmed against the 2.14.0 jar. At startup the plugin checks the PacketEvents version and disables itself with a clear error if it is older than 2.14.0.

### Units

| Unit | Module | Responsibility |
|---|---|---|
| `VisibilityRules` | `core` | Answers whether a viewer sees a target, from levels and flags |
| `ChatSuffixRule`, `CommandTemplateMatcher`, `SuggestionNameFilter`, `CommandListRule` | `core` | Plain rule classes returning sealed results |
| `VanishService` | `paper-plugin` | Runs the hide and reappear sequences. The only code that changes vanish state |
| `VisibilityRegistry` | `paper-plugin` | Thread-safe record of who is hidden from whom, plus entity ID to UUID lookup |
| `VanishStateRepository` | `paper-plugin` | Async access to the database, with a neutral mapper and a SQLite mapper |
| `SessionRegistry` | `paper-plugin` | Per-player runtime state: pickup flag, see and use levels |
| `PacketGate` | `paper-plugin` | Registers one PacketEvents listener and passes packets to the filters in section 8 |
| `MessageTagRegistry` | `paper-plugin` | Host interface where modules register extra message tags |
| `PlayerNames` | `paper-plugin` | Host interface for name and UUID lookups. The default reads the server's player cache; `namebook-adapter` replaces it |
| `SilentChestController` | `paper-plugin` | Host interface a module uses to take over silent chests |

### Lifecycle

`onEnable` runs in this order:

1. Load settings and messages. A failure logs at SEVERE and disables the plugin.
2. Open the database and migrate. A failure logs at SEVERE and disables the plugin.
3. Load the set of vanished players into memory.
4. Create services, then register commands, listeners and `PacketGate`, and register `VanishApi` with the `ServicesManager`.
5. Call `ModuleLifecycleManager.start()` last.

`onDisable` calls `ModuleLifecycleManager.stop()` first, then unregisters `VanishApi`. See section 5 for the rest.

### Threads

- Bukkit state, including `hidePlayer` and `showPlayer`, changes on the main thread only.
- One database executor runs all SQLite work. The only code that waits on a query is the join handler on Paper's configuration thread (section 5).
- No code blocks a Netty network thread. Classes take plain `Executor` parameters and never call `Bukkit.getScheduler()`.
- Async chains hop back with `thenAcceptAsync(..., mainThreadExecutor)`, check `player.isOnline()` after the hop, and end in `exceptionally`.
- `PacketGate` and suggestion filters run off the main thread. They read `VisibilityRegistry` and never touch Bukkit state.
- If nobody is vanished, packet filters return immediately. This keeps the cost near zero on most servers.
- `onDisable` calls `shutdownNow()` on the database executor, then `awaitTermination` with a bound, logging at SEVERE on timeout.

### Features and reload

Listeners and packet filters are registered once at startup. Each reads `AtomicReference<VanishSettings>` when it runs and returns early if its setting is off. A reload therefore reaches every feature by swapping one reference, with nothing to re-register.

## 3. Modules

Each integration ships as a separate jar in `plugins/Vanish/modules/`, loaded by plugin-infrastructure's `ModuleLifecycleManager`. An admin installs the jars they need, so there are no integration toggles in config.

**Why jars:** a change in another plugin's API can only break its own adapter, and servers carry no code for plugins they don't run.

**Every adapter:**

- Has an entry class `XModule extends SimplePluginModule<VanishPlugin>`, with no reference to the other plugin's types, in its code or its fields.
- Keeps those types in one binding class. The binding returns a `Runnable` that undoes everything it registered.
- Hooks through the host's `PartnerHook`: only into an enabled partner, with `LinkageError` caught, and unhooked again when the partner is disabled at runtime. DiscordSRV, for one, disables itself when it has no bot token, and a disabled plugin's classes may be gone.
- Does its fallible work first and registers last in `initialize`. `shutdown` undoes every registration.
- Has `reloadable: false`, because no adapter has its own config.
- Applies `paper-adapter` and ships its shadow jar, so references match the host's relocation.
- Bundles no library the host ships.

**Manifest:**

```yaml
module-name: essentials-adapter
entry-class: com.minecraftcitiesnetwork.vanish.adapter.essentials.EssentialsModule
author: Technofied
expected-plugin-class: com.minecraftcitiesnetwork.vanish.paper.VanishPlugin
reloadable: false
```

| Module | Behaviour |
|---|---|
| `essentials-adapter` | Sets Essentials' hidden flag on vanish and join, and every 5 seconds, so `/list`, `/who` and `/near` leave the player out. Clears it on reappear. Turns off Essentials' own vanish. Running `/vanish` takes an AFK player out of AFK, which Essentials announces unless the player is hidden, so an AFK player about to vanish is hidden one tick early, and un-hidden if no vanish followed. `essentials.vanish.interact` lets staff still see them |
| `libsdisguises-adapter` | Cancels `DisguiseEvent` while vanished (`integration.disguise-denied-vanished`), and cancels `PlayerHideEvent` while disguised (`integration.vanish-denied-disguised`) |
| `discordsrv-adapter` | After a non-silent vanish or reappear, sends leave or join messages (`integration.discord-fake-quit`, `integration.discord-fake-join`) if broadcasts are on |
| `openinv-adapter` | Turns on OpenInv silent-container status for players with `vanish.silentchest`, on vanish and on join while vanished. Restores it on reappear and quit, unless it was already on. Turns off the core silent chest feature through `SilentChestController` |
| `placeholderapi-adapter` | Registers the `<papi:name>` tag. Registers `%vanish_*%`: `isvanished` (aliases `isinvisible`, `vanished`, `invisible`), `vanishprefix`, `vanishsuffix`, `vanishedplayers`, `playercount`, `uselevel`, `seelevel`. Yes, no, prefix and suffix text comes from `integration.placeholder-*`. `vanishedplayers` respects `hide-invisible-in-commands`. `playercount` counts the players the requesting player can see, or only visible players when there is none. PlaceholderAPI may ask from any thread, so answers read only thread-safe state, and each is worked out only when asked |
| `vault-adapter` | Registers `<vault_group>`, `<vault_prefix>` and `<vault_suffix>` tags from Vault's chat provider, looked up for each message so a permissions plugin that registers late is still used. They are empty without a chat provider |
| `namebook-adapter` | Replaces the host's `PlayerNames` with one backed by Namebook's `Namebook` service, found through `NamebookFinder`. Compiles against `com.minecraftcitiesnetwork:namebook-api` (`1.0.1-SNAPSHOT`) as `compileOnly`. Shutdown restores the default |

If an adapter is installed without its plugin, it logs one INFO line and does nothing.

## 4. Commands and permissions

Commands use Incendo Cloud, chosen for real flag parsing. The manager is `PaperCommandManager` with `PaperSimpleSenderMapper`, built with `buildOnEnable` and the simple execution coordinator. Cloud is shaded and relocated.

Each command is one record, with its dependencies as record components and a method that takes the root `Command.Builder` and returns the built command. Permissions use `.permission(...)` and work runs in `.handler(this::execute)`. Literals win over a player with the same name, so `/vanish on <name>` reaches that player.

| Command | Console | Permission |
|---|---|---|
| `/vanish` | No | `vanish.command.toggle` or `vanish.use.levelN` |
| `/vanish on [--silent]` | No | As above |
| `/vanish off [--silent]` | No | As above |
| `/vanish <player>` | Yes | `vanish.command.toggle.others` |
| `/vanish on\|off <player> [--silent]` | Yes | `vanish.command.toggle.others` |
| `/vanish list` | Yes | `vanish.command.list` |
| `/vanish help` | Yes | `vanish.command.help` |
| `/vanish reload` | Yes | `vanish.command.reload` |
| `/vanish pickups` | No | `vanish.command.pickups` |
| `/vanish setlevel <level>` | No | `vanish.command.setlevel`, plus `vanish.command.setlevel.N` in strict mode |

`--silent` has the short form `-s` and needs `vanish.command.toggle.silent`. Three shortcuts exist: `/v` for `/vanish`, `/vlist` for `/vanish list`, and `rl` for `reload`. If another plugin holds a shortcut, `/vanish` still works.

### Outcomes

Each handler produces a sealed result consumed by an exhaustive `switch`, with one message per case. For example:

```java
public sealed interface ToggleResult {
    record Vanished(String name) implements ToggleResult {}
    record Reappeared(String name) implements ToggleResult {}
    record AlreadyVanished(String name) implements ToggleResult {}
    record AlreadyVisible(String name) implements ToggleResult {}
    record NotFound(String name) implements ToggleResult {}
    record Protected(String name) implements ToggleResult {}
    record Cancelled() implements ToggleResult {}
    record StorageFailed() implements ToggleResult {}
}
```

### Command behaviour

- **Root:** with no arguments, a player toggles their own vanish and the console gets usage. Cloud's parse and permission errors map to `common.invalid-usage` and `common.no-permission` through its exception handler.
- **Other players:** `vanish.toggle.protected` protects a target from other players but not from the console.
- **Offline targets:** a `VanishTargetParser` resolves online players first, then asks `PlayerNames.uuidOf`, then accepts a UUID typed in full. The lookup is async, so the parser returns a future. Only saved state changes. An unknown name gives `common.player-not-found`.
- **Hidden targets:** with `hide-invisible-in-commands` on, a target the sender cannot see gives `common.player-not-found` and is left out of suggestions and the list.
- **`list`:** includes offline vanished players and is built off the main thread. Online names are white, offline names gray, with a hover showing whether they are online here and when they last played. Clicking runs `off <name>` only if the viewer may vanish others and the target lacks `vanish.toggle.protected`. The console gets plain text, with offline names tagged `[offline]`. Offline names come from one `PlayerNames.namesOf` call for the whole list. A UUID with no known name is shown as the UUID.
- **`help`:** shows the plugin version, then only the commands the sender can run, then every declared permission with its description. Players get hover text; the console gets plain text.
- **`pickups`:** toggles and saves the player's item pickup setting. A failed save reports `common.storage-error`, and the setting stays as it was.
- **`setlevel`:** needs layers on and the player vanished. The level must be from 1 to `max-level`. It re-hides and reveals for all online players at once, and lasts until the player rejoins.
- **`reload`:** see section 5. The reply includes elapsed milliseconds.

Hover and click are attached in Java on the component that `messageFor` returns.

### Suggestions

Cloud's permission checks decide which subcommands appear. Player arguments suggest online names the sender can see, and offline vanished names only for senders with `vanish.command.toggle.others`.

### Permissions

All are declared in `paper-plugin.yml` with a description and default `op`.

| Node | Effect |
|---|---|
| `vanish.see` | See vanished players |
| `vanish.joinvanished` | Auto-vanish at join |
| `vanish.toggle.protected` | Others cannot toggle this player |
| `vanish.reappear-on-quit.bypass` | Exempt from reappear on quit |
| `vanish.fly` | Flight on vanish |
| `vanish.keepfly` | Keep flight on reappear |
| `vanish.gamemode` | Gamemode changes apply when `require-permission` is on |
| `vanish.silentchest` | Silent chests |
| `vanish.switch` | Double-shift gamemode switching |
| `vanish.restrictions.<name>.bypass` | Bypass a section 7 restriction. `<name>` is `damage`, `drop`, `break`, `place`, `interact`, `own-inventory`, `other-inventory`, `creative`, `spectator-teleport` or `commands` |

`vanish.use.levelN`, `vanish.see.levelN` and `vanish.command.setlevel.N` depend on `max-level`, so they are registered at startup for 1 to `max-level`, with a description and default `false`. A reload that changes `max-level` updates them on the main thread.

## 5. Core flows

### Visibility rule

- Layers off: the viewer needs `vanish.see` if `layers.see-permission-enabled` is true. Otherwise nobody sees vanished players.
- Layers on: the viewer sees the target if `see level >= max(1, target use level)`. A see level of 0 means no permission. Bare `vanish.see` and `vanish.command.toggle` count as level 1.
- A player is never hidden from themselves.
- Levels are worked out when the session starts, scanning 1 to `max-level` (default 100).

### Hide sequence

1. If already vanished, return `AlreadyVanished`.
2. Fire cancellable `PlayerHideEvent`; a listener may change the silent flag.
3. Fire cancellable `PlayerVanishStateChangeEvent`, then update memory and queue the database write.
4. Set the `vanished` metadata.
5. Add the hidden pairs to `VisibilityRegistry`, **then** call `hidePlayer(plugin, player)` for each viewer who cannot see them.
6. If `fly.enable` is on and the player has `vanish.fly`, allow flight.
7. Start the action bar, then send `vanish.vanished` or `vanish.on-by-other`, plus `vanish.applied-silent` if silent.
8. Disable collision through `Player#setCollidable(false)`, and add the player to the no-push team if `disable-push` is on.
9. Apply the gamemode, using the per-world value or the default. `KEEP` skips this.
10. Set sleeping-ignored if configured, and clear mob targets on the player.
11. Fire `PostPlayerHideEvent`.

If the write fails, the player is shown again on the main thread and receives `common.storage-error`.

**No-push team:** the `Vanished` team on the player's current scoreboard has `COLLISION_RULE=NEVER`. Admins can disable it with `disable-push` if it conflicts with another plugin's scoreboard.

### Reappear sequence

1. If already visible, return `AlreadyVisible`.
2. Fire cancellable `PlayerShowEvent`.
3. Remove the metadata.
4. Remove the hidden pairs from `VisibilityRegistry`, **then** call `showPlayer(plugin, player)`.
5. Stop the action bar, restore collision and team, and clear sleeping-ignored.
6. Update memory and queue the database write.
7. Send `vanish.visible` or `vanish.off-by-other`.
8. Apply the gamemode, using the per-world value or the default. `KEEP` skips this.
9. Handle flight. If `fly.disable-on-reappear` is on and the player lacks `vanish.keepfly`, disable flight unless they are in creative or spectator. With `vanish.keepfly`, flight and flying state are kept in survival and adventure.
10. Fire `PostPlayerShowEvent`.

A failed write does not undo a reappear, because staying visible is the safer failure. The plugin logs an error and tells the player.

### Registry ordering

The registry updates first because `hidePlayer` queues packets that network threads may handle later. Hiding this way means no movement packet can slip through. Destroy packets and tab-removal packets are never filtered, because filtering them could leave a frozen copy of the player on the viewer's screen.

### Join

Paper's login sequence, as read from Paper's source for 26.3:

| Stage | Event | Thread | Used for |
|---|---|---|---|
| Login | `AsyncPlayerPreLoginEvent` | Virtual `User Authenticator` thread | Not used |
| Login | `PlayerConnectionValidateLoginEvent` | Main | Not used |
| Configuration | `AsyncPlayerConnectionConfigureEvent` | Virtual `Configuration Thread`; the connection waits until handlers return | Read vanish state |
| Join | `PlayerJoinEvent` | Main. Fired before Paper sends the player's tab entry or starts tracking their entity | Apply vanish state |

**Events not used:**
- **`PlayerLoginEvent`:** deprecated since 1.21.6. It also creates the player entity early.
- **`PlayerConnectionValidateLoginEvent`:** for allowing or denying a login, and vanish never denies one. No `Player` exists yet, so permissions cannot be checked there.
- **`AsyncPlayerPreLoginEvent`:** meant for allow and deny checks too, and it runs before configuration. Reading state there would be staler than reading it in the configure event.

Neither async event runs on a Netty network thread. Paper runs each connection's configure handlers on its own virtual thread and holds that connection in configuration until they finish, so it is built for this kind of wait.

1. **`AsyncPlayerConnectionConfigureEvent`:** read the player's row by the profile's UUID into a pending cache, as `Loaded(vanished, itemPickups)` or `Failed`. `PlayerConnectionCloseEvent` removes the entry for a player who disconnects before joining.
2. **`PlayerJoinEvent` (LOWEST), before anything else runs:**
   - Consume the pending entry and create the session.
   - If the entry is `Failed` or missing, fail closed. A player with `vanish.command.toggle` is vanished and sent `common.storage-error`; anyone else is treated as not vanished. Hiding a staff member by mistake is safer than revealing one.
   - If `check-permission-on-login` is on and the player lost permission to vanish, clear state.
   - If `auto-vanish-on-join` is on and the player is not vanished but has `vanish.joinvanished`, set state and fire `PlayerAutoVanishOnJoinEvent`. This may re-vanish a player just cleared above if they qualify.
   - If vanished: set metadata, fill `VisibilityRegistry` and hide from those who cannot see them.
   - Hide every other vanished player from the joining player where required.
3. **`PlayerJoinEvent` (NORMAL), for a vanished player:**
   - If `hide-real-join-quit` is on, set the join message to null and send `broadcast.silent-join-staff` to viewers who can see the player, if `announce-real-join-quit-to-staff` is on.
   - If `remind-vanished-on-join` is on, send `vanish.reminder`.
   - If `display-action-bar` is on, start the action bar.
   - Disable collision, allow flight if `fly.enable` is on, and set sleeping-ignored if configured.
4. **Delayed, for a vanished player:**
   - The no-push team after 5 ticks.
   - The gamemode after 1 tick if `reapply-on-join` is on and the per-world or default value is not `KEEP`.
   - On an auto-vanish join, the vanish gamemode applies only if `always-apply-on-join-vanished` is on.

**Why hiding at join is in time:** after `PlayerJoinEvent` returns, Paper sends tab entries only to players who pass `canSee`, then starts entity tracking. A player hidden at LOWEST is never announced to anyone who cannot see them. Test J1 confirms this on a live server.

### Quit

- `reappear-on-quit` un-vanishes unless the player has `vanish.reappear-on-quit.bypass`. `check-permission-on-quit` un-vanishes if the player lost permission. Either case applies the on-reappear gamemode.
- If `hide-real-join-quit` is on, the quit message is set to null and `broadcast.silent-quit-staff` is sent to viewers who can see the player. A player forced to reappear on quit keeps their real quit message, unless `reappear-on-quit-hide-message` is on. When the message is hidden, the `vanished` metadata stays until one tick after the quit, so that other plugins handling the quit stay silent too.
- The action bar stops and the no-push team is restored.
- Pickups stay blocked for the 5 ticks before the session is removed.
- One tick after quit, the player is removed from all registry sets. Their entity ID stays resolvable for 20 ticks to catch late packets.

### World change

One tick after `PlayerChangedWorldEvent` (MONITOR):

1. Show the player if `reappear-on-world-change` is on, or if `check-permission-on-world-change` is on and they lost permission.
2. If still vanished, reapply the on-vanish gamemode for the new world when `reapply-on-world-change` is on, and allow flight if `fly.enable` is on.

### Reload

1. Off the main thread, parse `settings.yml` and `messages.yml` into new objects. On any failure, log it, keep the old ones and send `common.reload-failed`.
2. Swap the settings reference and load the `MessageContainer`.
3. On the main thread, update level permissions, recompute levels, and recheck visibility for all pairs.

Vanished players stay hidden throughout. Modules are not reloaded, because none has its own config.

### Shutdown

Stop modules, then cancel tasks and restore silent chest and gamemode state. Show all vanished players, remove teams and shut the database executor down. This waits for queued writes. Vanish state is kept and restored at next start.

## 6. Storage

The data only has to survive restarts, and only this plugin reads it (other plugins go through `VanishApi`), so the engine is SQLite, in `plugins/Vanish/vanish.db`. It uses MyBatis with annotation mappers and one pooled connection.

`sql/migrations/V1__vanish_state.sql`:

```sql
CREATE TABLE IF NOT EXISTS PlayerVanishState (
    playerUuid BLOB NOT NULL PRIMARY KEY,
    vanished INTEGER NOT NULL,
    itemPickups INTEGER NOT NULL
);
```

- **Mappers:** `VanishStateMapper` declares the contract and `SqliteVanishStateMapper` holds the SQL, with `@Param` on every parameter. Rows map to `record VanishStateEntity`.
- **Migrations:** `VanishSchemaMigrator` subclasses `SchemaMigrator`, with a `vanish_schema_version` table. Each script is also registered in its step list.
- **Memory:** the set of vanished UUIDs loads at startup, so visibility checks and `VanishApi` queries never touch the database. Writes update memory first, then run on the database executor.
- **Defaults:** a player with no row uses `default-item-pickups`.
- **No player names:** looking names up is `PlayerNames`'s job, so storing them here would duplicate it.

### Name lookups

```java
public interface PlayerNames {
    @NotNull CompletableFuture<Optional<String>> nameOf(@NotNull UUID player);
    @NotNull CompletableFuture<Optional<UUID>> uuidOf(@NotNull String name);
    @NotNull CompletableFuture<Map<UUID, Optional<String>>> namesOf(@NotNull Collection<UUID> players);
}
```

- **Default, `ServerCachePlayerNames`:** `Server#getOfflinePlayerIfCached(name)` turns a name into a UUID, and `OfflinePlayer#getName` gives a name for a UUID. Neither contacts Mojang. Players who have left the server's player cache are unknown.
- **With `namebook-adapter`:** lookups go to Namebook, which records every join in its database and falls back to other sources. Namebook's futures never fail and complete on Namebook's own thread, so callers hop to the main thread before touching Bukkit.
- **Why a host interface:** the commands and list need names whether or not Namebook is installed. The adapter swaps the implementation, so no core code names a Namebook type.
- **Failure:** a lookup that finds nothing gives an empty result, the same as an unknown player.
- **Last played:** comes from `OfflinePlayer#getLastSeen`.

## 7. Features

Each is active only for vanished players, unless it says otherwise. Each listener reads plain values off the event and passes them to a second method, so tests never construct a Bukkit event.

### Protections

| Feature | Event | Rule |
|---|---|---|
| No damage | `EntityDamageEvent` HIGH | Cancel all damage |
| Damage grace after reappear | `EntityDamageEvent` | For N seconds after reappear, cancel falling block, fall, lava, block explosion, void, fire, fire tick, drowning, suffocation and lightning damage. Works without "no damage". N of 0 or less disables it |
| No hunger | `FoodLevelChangeEvent` | Cancel only if the level would not rise, so eating still works |
| Mobs ignore player | `EntityTargetEvent` | Cancel when the target is vanished |
| Placing blocks on vanished players | `BlockCanBuildEvent` | Allow when a non-spectator vanished player other than the placer is within distance² 2 in the same world |
| Pressure plates | `PlayerInteractEvent` PHYSICAL | Cancel on `Tag.PRESSURE_PLATES` and tripwire |
| Crops and Frost Walker | PHYSICAL on farmland; `EntityBlockFormEvent` HIGH on water | Always on, cancel both |
| Sculk | `BlockReceiveGameEvent`; PHYSICAL | Cancel for sculk sensors, calibrated sensors and shriekers |
| Item pickup | `EntityPickupItemEvent` HIGH | Cancel if the player's pickup setting is off, or the own-inventory restriction applies |
| Sleeping | Hide and join; packet filter | Set `setSleepingIgnored(true)`, and remove the player from the count (section 8) |
| Advancements | `PlayerAdvancementDoneEvent` | If the `announceAdvancements` gamerule is on, null the public message and send it only to the player |

### Restrictions

Each is off by default, is enabled under `restrictions`, and has a bypass permission from section 4. Keys below are under `restriction.` in `messages.yml`.

| Restriction | Event | Message |
|---|---|---|
| Hitting entities | `EntityDamageByEntityEvent` HIGH, resolving projectile shooters | `entity-hit-denied` |
| Dropping items | `PlayerDropItemEvent` | None |
| Block breaking | `BlockBreakEvent` HIGH | `block-break-denied` |
| Block placing | `BlockPlaceEvent` HIGH | `block-place-denied` |
| All interaction | Every `PlayerInteractEvent`, including air and physical | `block-interact-denied`, only when a block was clicked |
| Own inventory | `InventoryClickEvent` LOW on `CRAFTING`, then refresh the inventory. Also blocks drops and pickups | `inventory-modify-denied` |
| Other inventories | `InventoryClickEvent` where the top inventory is not `CRAFTING` | `inventory-modify-denied` |
| Creative item grab | `InventoryCreativeEvent` result set to DENY | `creative-item-denied` |
| Spectator teleport | `PlayerTeleportEvent` cause `SPECTATE` | `spectator-teleport-denied` |
| Commands | `PlayerCommandPreprocessEvent` | `command-access-denied` |
| Chat | `AsyncChatEvent` | `chat-denied`, `chat-suffix-warning`, `chat-suffix-resend` |

Chat and command handlers run at NORMAL and ignore cancelled events.

- **Commands:** compares the first word, without slash or namespace, against `restrictions.commands.list`, ignoring case. In whitelist mode only listed commands are allowed, and this plugin's own commands always are. An empty list means no restriction. Aliases are not resolved, so admins list them explicitly.
- **Chat:** `require-chat-suffix` is `off`, `deny` or a suffix string, compared on plain text. In suffix mode, a message without the suffix is cancelled with a warning and a click-to-resend line. A message with it has the whole suffix trimmed and is sent.

### Messages

- **Broadcasts:** on hide and show, send `broadcast.vanish` or `broadcast.reappear`, if `fake-quit-on-vanish` or `fake-join-on-reappear` is on.
  - `audience` is `everyone`, `players-only` or `staff-only`. Staff means viewers who can see the player.
  - If `staff-separate-message` is on, staff get `broadcast.vanish-staff` or `broadcast.reappear-staff`.
  - The vanishing player gets the normal message, unless the audience is `staff-only`.
  - Silent skips ordinary players only. Staff still get their message.
- **Action bar:** a 40-tick task sends `vanish.action-bar` through `Player#sendActionBar` to each vanished player. An error for one player is logged once and the task carries on.
- **State-change commands:** on `PlayerVanishStateChangeEvent` MONITOR, run each entry in `vanish-commands` or `reappear-commands` as console, or as the player with a `[P]` prefix if they are online. A leading space and slash are stripped, and `<player>` is replaced. Invalid entries log a warning.
- **Custom command messages:** each key in `custom-command-messages` is a template such as `/msg <vanished>`, and its value is the reply in MiniMessage. At HIGHEST, if the sender cannot see the named target, the command is cancelled and the reply is sent, with `<player>` and `<vanished>` filled in through `MessageContainer.value`. Matching ignores case and namespace, works as a prefix on word boundaries, and needs at least one argument.

### Spy tools

**Silent chests:** on right-clicking a chest, trapped chest, copper chest, shulker box or barrel while vanished, with `vanish.silentchest`:

1. Save flight, gamemode and location.
2. Switch to spectator, so the lid and sound do not trigger.
3. Restore on close (1 tick later), on moving more than 0.5 blocks, and on quit, reappear and shutdown.

Skip this if the player is sneaking while holding a block or item frame, or is already a spectator. Ender chests open directly from the player's own ender chest inventory. Spectator clicks are un-cancelled, `SPECTATE` teleports are cancelled, and gamemode-change events leaving spectator are force-allowed. `openinv-adapter` turns this feature off.

Staff who can see the player get the saved gamemode through a player-info rewrite, unless spectator marking is on. Double-shift switching ignores players in this state.

**Double-shift gamemode switch:** with `vanish.switch`, two sneak releases within 350 ms switch to spectator, remembering the previous mode. The next double-shift switches back and enables flying if `fly.enable` is on. It does nothing for a player already in spectator with no remembered mode. The previous mode is restored on reappear and quit. The `vanish.switched-gamemode` hint shows at most once per 5 minutes per player, and each switch logs an INFO line.

**Night vision:** an ambient effect with no particles and `PotionEffect.INFINITE_DURATION`, added on vanish, join and world change, and removed on reappear and quit. A task every 2400 ticks re-adds it if missing. Any earlier night vision effect is kept in memory and restored on reappear or on the next join while not vanished.

**Spectator marking:** for a viewer who can see the vanished player, player-info entries show spectator gamemode. Applied on hide and on join (1 tick delay), and restored 1 tick after reappear. Never applied to the player's own entry.

## 8. Leak channels

`PacketGate` runs these filters. Each is its own class. All are always on.

| Filter | Behaviour |
|---|---|
| `EntityPacketFilter` | Safety net. Cancels spawn, move, teleport, look, velocity, metadata, equipment, animation, status, effect, attribute, attach, passenger, collect and block-break-animation packets for a hidden entity |
| `PlayerInfoFilter` | Safety net. Removes hidden players' entries from player-info updates. Empty packets are cancelled. Also handles the spectator rewrites from section 7 |
| `SuggestionPacketFilter` | Safety net for suggestion packets sent around Paper's event, such as by another plugin through PacketEvents. Applies the same matching rule and whitelist as the event filter |
| `TeamPacketFilter` | Removes hidden names from team packet modes create, add and remove |
| `SoundFilter` | Cancels `PLAYERS`-category sounds within distance² 2 of a hidden player in the same world, and entity sounds keyed to a hidden player |
| `ParticleFilter` | Cancels block and falling-dust particles within distance² 3 of a hidden player in the same world |
| `SleepMessageFilter` | Rewrites the total-players argument in the `sleep.players_sleeping` translation, subtracting players hidden from the viewer |

Other channels:

- **Server list:** on `PaperServerListPingEvent` at HIGH, `adjust-online-count` subtracts vanished players and `adjust-player-sample` removes them from the hover list. Maximum players is untouched. Errors log once.
- **Tab completion:** see section 8.1.

Paper itself already skips viewers who cannot see a player for server-wide broadcasts, block-break effects, latency updates and that player's own sounds, so these filters catch what another plugin sends straight to a client. Every filter has a live test that sends its packet through PacketEvents, around Paper, with a visible player as the control; disabling a filter fails exactly its own test.

### 8.1 Tab completion

Read from Paper's source for 26.3. A client gets player names for suggestions from two places.

**1. Its own player list.** For native argument types such as `entity`, `game_profile` and `score_holder`, and for names in chat, the client completes from the players it knows. `hidePlayer` sends `ClientboundPlayerInfoRemovePacket`, so a hidden player is not in that list, and `PlayerInfoFilter` stops them being added back. Nothing more is needed here.

**2. The server's reply to a suggestion request.** When the client asks the server, Paper calls `AsyncTabCompleteEvent` on its own tab-complete thread pool, and then takes one of two routes:

| Route | When | Suggestions come from |
|---|---|---|
| Handled | A plugin, such as Cloud's legacy async listener, marks `AsyncTabCompleteEvent` handled | That plugin's completion list |
| Normal | Nobody handles it | Brigadier, which runs Paper's Brigadier commands, Cloud's Brigadier commands, and Bukkit commands through `BukkitCommandNode` |

Both routes call `AsyncPlayerSendSuggestionsEvent` with the final `Suggestions`, then send the packet only if the result is not empty. Paper builds `ClientboundCommandSuggestionsPacket` nowhere else. So the event sees every suggestion the server sends.

**Why the earlier events miss:**
- `TabCompleteEvent` fires only inside `BukkitCommandNode`, for old-style Bukkit commands. Brigadier commands, including Cloud's, never reach it.
- `AsyncTabCompleteEvent` comes before the suggestions exist on the normal route, so it cannot filter them.

**Why built-in filtering is not enough:**
- Vanilla's player name suggestions filter by `canSee`, but skip that for holders of `paper.bypass-visibility.tab-completion`. That permission is not registered, so it defaults to op. An op without `vanish.see` would still get vanished names.
- Bukkit's default command completion and Cloud's `PlayerParser` filter by `canSee`. Custom suggestion code often does not.

**The filter.** `AsyncPlayerSendSuggestionsEvent` at HIGHEST, ignoring cancelled events:

1. Skip if nobody is vanished, or if the buffer matches a `compatibility.tab-complete-whitelist` regex. The list is empty by default.
2. Collect the names of vanished players the viewer cannot see, from `VisibilityRegistry`.
3. For each suggestion, split its text and its tooltip's plain text into tokens on every character that cannot appear in a player name (anything but letters, digits and `_`).
4. Remove the suggestion if any token equals a hidden name, ignoring case.
5. Replace the event's `Suggestions` with the remaining ones, keeping the original range. If none remain, Paper sends nothing.

Token matching catches names inside longer text, such as `team:Steve` or `Steve (online)`, without matching part of a word: a hidden `Steve` does not remove `Stevenson`.

The event runs on Paper's tab-complete threads or the main thread, so the filter reads only `VisibilityRegistry` and touches no Bukkit state.

**Whitelist:** regexes match the whole buffer the client sent. A plot plugin whose commands must still offer every name can be listed here.

## 9. Messages

`messages.yml` uses MiniMessage, loaded into plugin-infrastructure's `MessageContainer`. `MessageKeys` declares one constant per key, and `MessageKeysTest` checks them against the shipped file in both directions. The operator's file is merged over the bundled one in memory and is never saved back. The file's header documents the colour vocabulary and when a line carries `<prefix>`.

### Tags

| Tag | Value | Filled through |
|---|---|---|
| `<prefix>` | Plugin prefix | `messages.yml` |
| `<player>` | Player name | `value` |
| `<ping>`, `<tps>` | Coloured ping or TPS (ticks per second) | `markup` |
| `<plain_ping>`, `<plain_tps>` | Plain numbers | `value` |
| `<health>`, `<max_health>` | Health, red below 1 | `markup` |
| `<use_level>`, `<see_level>` | Layer levels | `value` |
| `<vault_group>`, `<vault_prefix>`, `<vault_suffix>` | From `vault-adapter` | `MessageTagRegistry` |
| `<papi:name>` | From `placeholderapi-adapter` | `MessageTagRegistry` |

Ping is capped at 999999. Colours for ping: below 80 dark green, below 150 green, below 300 gold, below 600 red, otherwise dark red. Colours for TPS: above 19 dark green, above 15 green, above 12 gold, above 8 red, otherwise dark red.

Vault and PlaceholderAPI values may hold legacy colour codes, so adapters convert them with `LegacyComponentSerializer` and insert them as components. They are never parsed as MiniMessage, because a player-chosen value could carry a click action. Vault values may use `&` codes; only an `&` followed by a code character is converted.

Every message about an online player carries all of these tags for that player: broadcasts, staff notices, the player's own vanish messages, the reminder, the action bar, `/vanish` replies about an online target, and online rows of `/vanish list`. A message about an offline player fills only `<player>`. A module tag that fails while a message is parsed shows nothing, and its failure is logged once.

### Keys

| Group | Keys |
|---|---|
| `common` | `invalid-usage`, `no-permission`, `players-only`, `player-not-found`, `storage-error`, `reload-success`, `reload-failed`, `internal-error` |
| `vanish` | `vanished`, `on-by-other`, `visible`, `off-by-other`, `other-on`, `other-off`, `already-vanished`, `not-vanished`, `already-invisible`, `already-visible`, `cannot-toggle`, `applied-silent`, `reminder`, `action-bar`, `switched-gamemode` |
| `broadcast` | `vanish`, `reappear`, `vanish-staff`, `reappear-staff`, `silent-join-staff`, `silent-quit-staff` |
| `level` | `layers-disabled`, `invalid`, `denied`, `changed` |
| `pickups` | `enabled`, `disabled` |
| `restriction` | The keys in section 7 |
| `list` | `header`, `empty`, `row-online`, `row-offline`, `row-plain`, `hover-online-here`, `hover-online-elsewhere`, `hover-last-played`, `hover-click` |
| `help` | `header`, `version`, `row`, `permission-row`, plus a short and long description per command |
| `integration` | `discord-fake-quit`, `discord-fake-join`, `disguise-denied-vanished`, `vanish-denied-disguised`, `placeholder-yes`, `placeholder-no`, `placeholder-prefix`, `placeholder-suffix` |

No key is named `on`, `off`, `yes` or `no`, because YAML reads those as booleans. An empty value counts as a missing message, so a message meant to show nothing is written as `<reset>`.

## 10. Developer API

### `VanishApi`

An interface, implemented in `platform:paper-plugin` and registered with Bukkit's `ServicesManager` at enable. Other plugins get it with `Bukkit.getServicesManager().load(VanishApi.class)`.

**Why not static:** a service has a clear lifetime (registered on enable, unregistered on disable), so callers cannot reach a half-started or stopped plugin through a static field. Callers can also replace it with a fake in their own tests.

**Why UUIDs:** vanish state is stored per UUID and applies to offline players, so a `Player` is only needed where the answer depends on live permissions.

```java
public interface VanishApi {

    /** Every vanished player, online or offline. */
    @NotNull Set<UUID> vanishedPlayers();

    /** Vanished players who are online on this server. */
    @NotNull Set<UUID> onlineVanishedPlayers();

    boolean isVanished(@NotNull UUID playerId);

    /**
     * Whether the viewer can see the target. True if the target is not vanished.
     * False if the target is vanished and the viewer is offline, because permissions are unknown.
     */
    boolean canSee(@NotNull UUID viewerId, @NotNull UUID targetId);

    /** Empty if the player is offline, because levels come from live permissions. */
    @NotNull OptionalInt useLevel(@NotNull UUID playerId);

    @NotNull OptionalInt seeLevel(@NotNull UUID playerId);

    /** Works for offline players: only their saved state changes. */
    @NotNull CompletableFuture<VanishChange> vanish(@NotNull UUID playerId, boolean silent);

    @NotNull CompletableFuture<VanishChange> reappear(@NotNull UUID playerId, boolean silent);

    /** Until the player rejoins. Throws IllegalStateException if the player is offline. */
    void setUseLevel(@NotNull UUID playerId, int level);
}
```

```java
public sealed interface VanishChange {
    record Changed() implements VanishChange {}
    record AlreadyInState() implements VanishChange {}
    record Cancelled() implements VanishChange {}
    record StorageFailed() implements VanishChange {}
}
```

- **Threads:** queries read memory only and are safe from any thread. `vanish` and `reappear` may be called from any thread; they run the sequence on the main thread, and the future completes there.
- **Dropped:** `reloadConfig` and `getPlugin`. Reloading is an admin action, and a plugin that needs Vanish's `Plugin` can get it from the `PluginManager`.
- **Compatibility:** breaking a signature here is a major version.

### Events

| Event | Cancellable | Data |
|---|---|---|
| `PlayerHideEvent`, `PlayerShowEvent` | Yes | Player, get and set silent |
| `PostPlayerHideEvent`, `PostPlayerShowEvent` | No | Player, silent |
| `PlayerVanishStateChangeEvent` | Yes | UUID, name, vanishing, nullable cause. Plain `Event`, so it also fires for offline players |
| `PlayerAutoVanishOnJoinEvent` | No | Player |

## 11. Errors and testing

### Errors

| Situation | Behaviour |
|---|---|
| PacketEvents missing | Paper refuses to load the plugin |
| PacketEvents older than 2.14.0 | Plugin disables itself with a clear error |
| Bad `settings.yml` at startup | Log at SEVERE and disable the plugin |
| Missing keys in `settings.yml` | Log one WARNING listing them. A missing reference-typed key fails the load through `@Required`, and a missing primitive uses its clamped default |
| Bad file on reload | Keep the old settings and reply with an error |
| Migration fails | Log at SEVERE and disable the plugin |
| Write fails on vanish | Roll back and tell the player |
| Write fails on reappear | Stay visible, log, tell the player |
| Packet filter throws | Log the first error per filter and let the packet through unchanged |
| Module fails | The manager logs it at SEVERE and skips it. The host keeps running |

Errors go through the plugin's `Logger`. `debug: true` logs state changes, hidden pairs, cancelled packets and events.

### Unit tests

JUnit 5 with fakes and seams, under `src/test/java`. MockBukkit is not used.

- `core` rules: all level combinations, chat suffix, command template matching, suggestion name filtering, command lists.
- `SqliteVanishStateMapper` and migrations, against a `@TempDir` database.
- Sleep-message argument rewrite.
- Operator message merge: their wording wins, and missing keys come from the bundled file.
- `PluginDescriptorTest`: main class named, version expanded.
- **Guard tests:** the bundled `settings.yml` parses into `VanishSettings`, and `MessageKeysTest` passes in both directions.

### Live-server tests

JUnit tests in the `live-tests` module, run with `./gradlew :live-tests:liveTest` and never wired into `build`. Three test classes run at once, each on its own server in a reused slot folder. Each test class starts a real Paper 26.3 server (build 238, checksum-verified) with PacketEvents and the built Vanish jar, then connects MCProtocolLib clients that speak protocol 777 natively. A client records every tab entry and player entity the server sends it, so a test can prove a packet never arrived, not only that something is invisible.

**Why not plugwright:** its mineflayer bots cannot join 26.3. mineflayer's protocol data stops at 26.1, and through ViaVersion 5.12.2 the bots were kicked for invalid movement packets. MCProtocolLib has supported 26.3 since 2026-10-14. Revisit plugwright when mineflayer supports the server's version.

`platform:test-companion` is a test-only plugin, never shipped, that provides the Cloud test commands T1 needs: one through Cloud's Brigadier manager, one through its legacy manager with asynchronous completions, and a plain Bukkit command. Partner plugins for M1 (EssentialsX, LibsDisguises, OpenInv, DiscordSRV, LuckPerms, Vault 1.7.3) are downloaded and checked against their published checksums.

| ID | Check |
|---|---|
| J1 | A player joining vanished is never seen by an ordinary viewer already online, in the world or the tab list. The recorder shows no spawn or tab entry |
| J2 | A viewer who joins after a vanished player is online gets no sign of them |
| V1 | Vanish and reappear both update the viewer correctly. No frozen copy of the player remains |
| V2 | Staff with `vanish.see` keep seeing the player |
| L1 | Each section 8 filter blocks its channel |
| L2 | Silent chest gives no lid animation or sound for a nearby player |
| L3 | With spectator marking on, staff see a spectator in tab and the player still renders properly |
| T1 | A viewer without `vanish.see` gets no hidden name in suggestions, both as an op and as a non-op. Covers the test command in Cloud's Brigadier and async modes, with `PlayerParser`, `OfflinePlayerParser`, a selector argument, a custom provider using `getOnlinePlayers()`, a name inside longer text (`team:<name>`) and a tooltip holding a hidden name. Also covers a Bukkit command and a vanilla command such as `/msg`. A native `entity` argument is completed by the client from its own player list, which the L1 tab-list check covers |
| R1 | A reload with bad YAML keeps the previous settings. A good reload keeps vanished players hidden |
| S1 | After shutdown and restart, vanished players stay vanished |
| M1 | Each adapter works with its plugin installed, and the core runs normally with no module jars. With `namebook-adapter`, an offline vanished player who has left the server's player cache is still targeted by name and listed by name. Namebook has no public build, so that case is unit-tested only |

Anything these cannot reach is verified by hand with `runServer` and reported as manually verified.

## 12. Configuration

`settings.yml` loads through Configurate into a `VanishSettings` record of nested `@ConfigSerializable` records, each component with an explicit kebab-case `@Setting`. The plugin owns one `AtomicReference<VanishSettings>`. The bundled file is copied only when the operator's is absent and is never written to again. A reference copy is written to `defaults/settings.yml` on every start.

```yaml
state:
  auto-vanish-on-join: false
  check-permission-on-login: true
  check-permission-on-quit: false
  check-permission-on-world-change: false
  reappear-on-quit: false
  reappear-on-world-change: false

layers:
  enabled: false
  see-permission-enabled: true
  max-level: 100
  strict-setlevel-permissions: false
  hide-invisible-in-commands: false

invisibility:
  disable-push: true
  set-sleeping-ignored: true
  hide-advancements: true
  disable-damage: true
  post-reappear-damage-grace-seconds: 0
  disable-hunger: true
  disable-mob-target: true
  allow-placing-on-vanished: true
  disable-pressure-plates: true
  prevent-sculk-activation: true
  default-item-pickups: false
  open-chests-silently: true
  night-vision: true
  switch-gamemode: true
  mark-as-spectators: false
  require-chat-suffix: "off"   # off, deny, or a suffix such as "/"
  vanish-commands: []
  reappear-commands: []
  custom-command-messages: {}

gameplay:
  fly:
    enable: true
    disable-on-reappear: true
  gamemode:
    require-permission: false
    reapply-on-join: false
    reapply-on-world-change: false
    always-apply-on-join-vanished: false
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
    audience: everyone         # everyone, players-only, staff-only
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
    list: []
    use-as-whitelist: false

server-list:
  adjust-online-count: true
  adjust-player-sample: true

compatibility:
  tab-complete-whitelist: []

debug: false
```

## 13. Known limitations

| Limitation | Why it is accepted | When to revisit |
|---|---|---|
| A database failure at join vanishes staff who were visible | Hiding staff by mistake is safer than revealing them; they are told and can reappear | If storage failures become common |
| Without Namebook, offline players whose names have left the server's player cache can only be targeted by UUID, and are listed by UUID | Names are not stored; Namebook is the answer for servers that need them | Never; install `namebook-adapter` |
| A packet filter that throws lets the packet through | Keeps the server working, and the error is logged, though one packet could reveal a player | If filter errors appear in practice |
| A suggestion containing a word equal to a hidden name is removed, even if it means something else; for example, a hidden player named `list` hides `/vanish list` from suggestions for viewers who cannot see them | Removing a suggestion costs less than revealing a player | If it affects real command names |
| Player names used as literal nodes in a plugin's command tree are sent with the tree and not filtered | Rewriting the command tree packet is fragile, and few plugins do this | If a plugin is found doing it |
| Suggestions changed by another plugin after HIGHEST, or sent by a plugin directly, are caught only by `SuggestionPacketFilter` | The event is the main filter; the packet filter is the backstop | If T1 shows a leak |
| Spectator marking depends on how the client treats other players in spectator mode | It is off by default | If test L3 fails |
| Silent chests switch the player to spectator, which staff could see | A player-info rewrite hides it from staff | If the rewrite proves unreliable |
| `/v` and `/vlist` may be held by another plugin | The name is fixed by choice, and `/vanish` always works | If it causes real conflicts |
| The commands restriction checks the first word only, so aliases pass unless listed | Resolving every plugin's aliases is unreliable | If admins report bypasses |
| A filter clash with another plugin needs a new build, since filters have no switches | Switches would allow accidental leaks | If clashes become common |
| The sleep message's "needed" number is exact only when everyone must sleep | The filter runs on a network thread and cannot read the `playersSleepingPercentage` gamerule | If anyone runs a lower sleep percentage |
| New Minecraft versions may add packet types the filters do not know | Cannot be anticipated, so filters are reviewed on each version bump | Each Minecraft update |
| `plugin-infrastructure` is only published as `1.0.0-SNAPSHOT`, so builds are not fully reproducible | It is the only published version | When a release is published |
| Live tests depend on MCProtocolLib keeping up with new Minecraft versions | It has so far, because Geyser depends on it | Each Minecraft update |
