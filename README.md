# Vanish

A Paper plugin that makes staff undetectable to ordinary players. A vanished player is gone from the
world, the tab list, command suggestions and the server list, and makes no sounds, particles or sculk
signals that would give them away. Staff with permission still see them.

Requires Paper 26.3, Java 25 and [PacketEvents](https://modrinth.com/plugin/packetevents) 2.14.0 or
later. Folia is not supported, and vanish state is not shared between servers.

## Install

1. Put `vanish-paper-<version>.jar` from the
   [releases](https://github.com/MCCitiesNetwork/vanish/releases) in `plugins/`, with PacketEvents.
2. Put the [adapter](#adapters) for each partner plugin you use in `plugins/Vanish/modules/`.
3. Start the server. Each adapter that finds its plugin logs a line such as `Hooked into Essentials.`

Operators can vanish and can see vanished players by default. To check what players see, look from an
account that is not an operator.

## Adapters

Without its adapter, a partner plugin may still reveal a vanished player. An adapter whose plugin is
not installed does nothing.

| Adapter | What it does |
| --- | --- |
| `discordsrv-adapter` | Posts the fake leave and join messages to Discord |
| `essentials-adapter` | Hides vanished players from `/list` and `/near`, and stops their AFK announcements |
| `families-adapter` | Vanished players look offline in Families (2.0.0 or later) |
| `friends-adapter` | Vanished players look offline to friends in [Friends](https://github.com/MCCitiesNetwork/friends) (1.1.1 or later) |
| `homelandsecurity-adapter` | Vanished players look offline in [HomelandSecurity](https://github.com/MCCitiesNetwork/homeland-security) (2.2.0 or later) |
| `libsdisguises-adapter` | Stops a player being disguised and vanished at once, because a disguise shows them to everyone |
| `namebook-adapter` | Looks names up in [Namebook](https://github.com/MCCitiesNetwork/namebook), so commands work on players the server has forgotten |
| `openinv-adapter` | Lets OpenInv open containers silently, in place of Vanish's own silent chests |
| `placeholderapi-adapter` | Adds the [placeholders](#placeholders) below, and `<papi:name>` in `messages.yml` |
| `vault-adapter` | Adds `<vault_group>`, `<vault_prefix>` and `<vault_suffix>` in `messages.yml` |

## Commands

`/v` works in place of `/vanish`.

| Command | What it does | Permission |
| --- | --- | --- |
| `/vanish` | Vanish or reappear | `vanish.command.toggle` |
| `/vanish <player>` | Vanish or reveal someone else, online or offline | `vanish.command.toggle.others` |
| `/vanish on\|off [player] [--silent]` | The same, to a chosen state. `--silent` tells nobody | As above, and `vanish.command.toggle.silent` for `--silent` |
| `/vanish list`, `/vlist` | List vanished players | `vanish.command.list` |
| `/vanish pickups` | Turn item pickups while vanished on or off | `vanish.command.pickups` |
| `/vanish setlevel <level>` | Change your vanish level | `vanish.command.setlevel` |
| `/vanish reload` | Reload both configuration files | `vanish.command.reload` |
| `/vanish help` | List the commands and permissions | `vanish.command.help` |

`vanish.see` lets a player see vanished players. Every permission defaults to operators;
[paper-plugin.yml](platform/paper-plugin/src/main/resources/paper-plugin.yml) describes them all.

For several ranks of staff, turn on `layers` in `settings.yml`. A viewer with `vanish.see.level<N>`
then sees only players whose `vanish.use.level<N>` is the same or lower.

## Configuration

Both files are in `plugins/Vanish/`, and `/vanish reload` reloads them.

- `settings.yml`: what happens on join and quit, protections, restrictions, fake join and leave
  messages, game modes and the server list. Every key is there with its default.
- `messages.yml`: every message, in [MiniMessage](https://docs.advntr.dev/minimessage/format.html).

## Placeholders

| Placeholder | Value |
| --- | --- |
| `%vanish_isvanished%` | Whether the player is vanished |
| `%vanish_vanishprefix%`, `%vanish_vanishsuffix%` | Text from `messages.yml` while vanished, otherwise empty |
| `%vanish_vanishedplayers%` | Vanished players this player can see |
| `%vanish_playercount%` | Players online, without those this player cannot see |
| `%vanish_uselevel%`, `%vanish_seelevel%` | The player's levels |

## API

The API is not on a Maven repository yet. To build against it, run `./gradlew :api:jar` and add the jar
from `api/build/libs/` as a compile-only dependency. Then add `Vanish` to your `paper-plugin.yml`
dependencies and load the service:

```java
VanishApi vanish = Bukkit.getServicesManager().load(VanishApi.class);

if (vanish != null && !vanish.canSee(viewer.getUniqueId(), target.getUniqueId())) {
    // treat the target as offline
}
```

- Queries read memory only and are safe from any thread.
- `vanish` and `reappear` may be called from any thread. They run on the main thread, and their
  futures complete there with a `VanishChange`.
- Events are in `com.minecraftcitiesnetwork.vanish.api.event`. `PlayerHideEvent` and `PlayerShowEvent`
  can be cancelled; the `Post` events fire once the change is done.

## Building

```
./gradlew build                # jars, unit tests and Checkstyle
./gradlew :live-tests:liveTest # real Paper servers with real clients
```

The live tests need Docker for the partner plugins that use MariaDB. Families is not public, so its
live test is skipped unless you have its jar.

The design documents are in [docs/superpowers/specs](docs/superpowers/specs). If you find a way to
detect a vanished player, please [open an issue](https://github.com/MCCitiesNetwork/vanish/issues).

## Licence

[MIT](LICENSE)
