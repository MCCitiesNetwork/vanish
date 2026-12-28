# Vanish

Paper plugin that makes staff undetectable to ordinary players. Spec:
`docs/superpowers/specs/2026-11-01-vanish-paper-plugin-design.md`; the Friends adapter has its own,
`2026-11-22-friends-adapter-design.md`, and so do
the Families and HomelandSecurity ones, `2026-12-28-families-homelandsecurity-adapters-design.md`. Plans: `docs/superpowers/plans/`.

Follows `paper-plugin-playbook`.

## Build

- `./gradlew build`: everything, Checkstyle included
- `./gradlew test`: every module's tests
- `./gradlew :platform:paper-plugin:runServer`: Paper 26.3 test server with PacketEvents
- `./gradlew :live-tests:liveTest`: live tests against real Paper 26.3 servers with real 26.3 clients (MCProtocolLib), three test classes at once. Never part of `build`; about two minutes. Downloads Paper, PacketEvents and the partner plugins once, checksum-verified. `FriendsLiveTest` also needs Docker running (Friends uses MariaDB) and the Friends release jar in `live-tests/partners/`; without the jar it is skipped. `FamiliesLiveTest` and `HomelandSecurityLiveTest` (Docker too) likewise need their jars there

Java 25, Paper 26.3, PacketEvents 2.14.0 or later (required, not shaded).

## Modules

| Module | Holds |
|---|---|
| `api` | `VanishApi` and events. Depends on Paper |
| `core` | Rules with no Paper dependency |
| `platform:paper-plugin` | The plugin. Jar: `vanish-paper-<version>.jar` |
| `platform:test-companion` | Test-only plugin with `/vtest`, which sends crafted packets around Paper for the packet live tests. Never shipped |
| `platform:adapters:*` | One module jar per partner plugin (`essentials`, `libsdisguises`, `discordsrv`, `openinv`, `placeholderapi`, `vault`, `namebook`, `friends`, `families`, `homelandsecurity`, each `-adapter`), built with the `paper-adapter` convention. Installed in `plugins/Vanish/modules/` |
| `live-tests` | `LiveServer` (a real Paper server), `TestClient` (a real 26.3 client), and the live tests |

## Layout in platform:paper-plugin

| Package | Holds |
|---|---|
| `config` | Loading operator files: bundled copy, `defaults/` mirror, missing-key warning |
| `settings` | `VanishSettings` records and `SettingsLoader` for `settings.yml` |
| `message` | `MessageKeys`, `MessagesLoader` for `messages.yml`, and `MessageTags` (spec section 9's tags, plus the `MessageTagRegistry` modules add tags through) |
| `storage` | SQLite: `VanishStateRepository`, mapper, migrator. Migrations in `src/main/resources/sql/migrations/` |
| `names` | `PlayerNames` and the server-cache default |
| `vanish` | `VanishService` (the only code that changes vanish state), `VanishSteps` and its server implementation `BukkitVanishSteps`, `PlayerEffects`, `VanishApiService` |
| `listener` | Connection (reads state while configuring), join, quit and world change |
| `permission` | `LevelPermissions`: registers level nodes from `max-level` |
| `reload` | `ReloadService`: loads every file off the main thread, then swaps |
| `feature` | Protections, restrictions, chat suffix, command list and custom replies, broadcasts, action bar, state-change commands, server list, suggestion filter |
| `packet` | `PacketGate` (the one PacketEvents listener), the seven filters, `PositionListener` feeding `PlayerPositions` |
| `module` | `PartnerHook`: how every adapter hooks into its partner plugin and unhooks when the partner is disabled. `VanishPresence` and `NoticeRecipients`: who a partner may show a vanished player to, and who gets its own left and joined notices |
| `spy` | Silent chests (`SilentChestListener`, also the `SilentChestController` host interface for the OpenInv module), double-shift switching, night vision |

## Layout in core

| Package | Holds |
|---|---|
| `visibility` | `VisibilityRules`, `VisibilityChecker`, `VisibilityRegistry`, levels |
| `state` | `VanishedPlayers`, `Sessions`, quit and world-change rules |
| `permission` | Every permission node, and `AccessResolver` |
| `join` | The join decision and states read during configuration |
| `suggestion`, `chat`, `command`, `compat` | Rules for plans 3 and 4, and the PacketEvents version check |

## Two-part changes

- A migration script and its `MigrationStep` in `VanishSchemaMigrator.MIGRATIONS`
- A message key in `messages.yml` and its constant in `MessageKeys`
- A permission check and its declaration in `paper-plugin.yml`
- A mapper and its `addMapper` line in `SqliteDatabase`
- A new `VanishSteps` method and its implementations in `BukkitVanishSteps` and the test fake `RecordingSteps`
- A newly shaded library and its package in `vanish-shared-relocation`. Check with `jar tf` that nothing but `com/minecraftcitiesnetwork/vanish/`, `META-INF/` and plugin resources sits at the jar root

## Traps

- YAML reads keys named `on`, `off`, `yes` and `no` as booleans. Never use them as message or settings keys.
- `MessageContainer` treats an empty message as missing. Write `<reset>` for a message that shows nothing.
- `runServer` passes plugin jars with `-add-plugin`, not through `run/plugins/`, and downloads PacketEvents on every run.
- Every change to who sees whom goes through `VanishService`: registry first, then `hidePlayer`, because `hidePlayer` queues packets a network thread may send later.
- Code off the main thread (configuration threads, packet filters, suggestion events) reads only `VanishedPlayers`, `Sessions`, `VisibilityRegistry` and `VisibilityChecker`, never Bukkit state.
- Paper deprecates the metadata API. The `vanished` metadata is kept on purpose for other plugins, under `@SuppressWarnings("deprecation")`.
- Minecraft 26.3 turns the whitelist on by default. Any test server sets `white-list=false`.
- Live tests wipe `plugins/Vanish` on every server start, and share one server per test class, so each test uses its own player names.
- A new vanish behaviour needs a live test, and the test must be seen failing once with the behaviour removed. J2 and the other join tests cover different code paths in `VanishService`.
- Cloud's `greedyFlagYieldingStringParser` reports an empty value when a flag follows straight on. Treat blank as absent.
- The suggestion filter's live test needs `see-permission-enabled: false`: ops see vanished players by default, and ops also bypass vanilla's own suggestion filter, so only that setting produces the leak the filter exists for.
- Packet filters run on network threads: they read only `VisibilityRegistry`, `PlayerPositions` and the settings reference, never Bukkit.
- Every packet filter needs a live test that sends its packet through `/vtest` with a visible player as control, and that fails when the filter is disabled.
- A silent chest is ended on `PlayerShowEvent`, before the reappear sequence, so its game-mode and flight rules see the player's real mode.
- The live-test client sends `ServerboundPlayerLoadedPacket`; without it the server ignores the client's interactions for its first seconds.
- A message about an online player passes `messageTags().forSubject(player)`, not `MessageContainer.value("player", ...)`; only an offline player gets the plain name. `forSubject` runs on the main thread.
- An adapter's entry class, and its fields, name no partner-plugin type: the binding class does, and returns a `Runnable` that undoes everything. A field typed as a partner class can make the JVM load it with the entry class.
- Modules start last in `onEnable` and stop first in `onDisable`. The host interfaces they use are `messageTags()`, `playerNames()` and `silentChests()`, and the state accessors `vanishedPlayers()`, `checker()`, `sessions()` and `settings()`.
- PlaceholderAPI asks for placeholders from any thread, so `%vanish_*%` reads only thread-safe state, and works out only what the asked placeholder needs.
- An adapter module hooks through `PartnerHook.attach`, never `isPluginEnabled` alone: partners get disabled at runtime (DiscordSRV does when it has no bot token), and calling a disabled plugin throws `NoClassDefFoundError`.
- An adapter module must not name a class that names Cloud, such as `VanishCommands`: the compiler then needs Cloud, which only the plugin compiles against.
- Live-test servers run in `live-tests/build/live-server/slot-N`, claimed with a file lock and reused across runs; Paper unpacks once into `paper-repo`, and plugin jars are linked, not copied. More than three servers at once left a 16 GB machine swapping.
- A partner test must fail without the adapter, not just pass with it: Essentials' `/list` already hides players Bukkit hides, so the Essentials test uses its AFK announcement, which checks only Essentials' own hidden flag.
- Live tests install every adapter module. `LiveServer.Setup` replaces lines in `settings.yml` and `messages.yml` and installs extra plugins, such as the downloaded PlaceholderAPI.
- A team entry the team filter withheld must have its removal withheld too, even after the player reappears: a vanilla client disconnects on removing a name it never had in that team. `WithheldTeamEntries` remembers them, and the packet gate keeps filtering while any exist.
- Reappear-on-quit makes a player visible inside Vanish's own quit handler, before other plugins' quit handlers run. `VanishedPlayers.quitWhileVanished` stays true from the quit until a few ticks later (or the next join); code that handles a quit after Vanish, such as `VanishPresence`, asks it and not `isVanished` alone.
- Friends' API is `friends-api` 1.1 or later (the `PresenceFilter` hook). Only Friends' API is on Maven and its release jar sits in a private repository, so the plugin jar the live test installs is one each developer puts in `live-tests/partners/` (ignored by git): the release asset `friends-paper-<version>.jar`, checked against `friends-plugin-sha256` in the version catalog. A newer Friends needs the catalog version, the new jar and its checksum.
- `families-api` and `homelandsecurity-api` with the presence filter are unreleased, so the build takes both from the local Maven repository only: run `./gradlew :api:publishToMavenLocal` in each. Do not merge until both are released; then drop the `exclusiveContent` block in `vanish-conventions`, name the releases in the version catalog, and pin the plugin jars' checksums as for Friends.
- HomelandSecurity finds presence filters through Bukkit's `ServicesManager`, not through its own api service, which it registers only when its asynchronous start-up ends.
