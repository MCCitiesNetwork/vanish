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

## Layout in platform:paper-plugin

| Package | Holds |
|---|---|
| `config` | Loading operator files: bundled copy, `defaults/` mirror, missing-key warning |
| `settings` | `VanishSettings` records and `SettingsLoader` for `settings.yml` |
| `message` | `MessageKeys` and `MessagesLoader` for `messages.yml` |
| `storage` | SQLite: `VanishStateRepository`, mapper, migrator. Migrations in `src/main/resources/sql/migrations/` |
| `names` | `PlayerNames` and the server-cache default |
| `vanish` | `VanishService` (the only code that changes vanish state), `VanishSteps` and its server implementation `BukkitVanishSteps`, `PlayerEffects`, `VanishApiService` |
| `listener` | Connection (reads state while configuring), join, quit and world change |
| `permission` | `LevelPermissions`: registers level nodes from `max-level` |
| `reload` | `ReloadService`: loads every file off the main thread, then swaps |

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
