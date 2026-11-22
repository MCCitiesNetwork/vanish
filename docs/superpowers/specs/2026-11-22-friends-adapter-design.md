# Vanish: Friends adapter design

**Date:** 2026-11-22
**Status:** Agreed (the user chose "a hook in Friends plus an adapter in Vanish" over Friends
reading Vanish's API itself)
**Scope:** the `friends-adapter` module. The hook it uses is specified in the Friends repository,
`docs/superpowers/specs/2026-11-22-friends-presence-design.md`.

## Goal

A vanished player looks offline in Friends to every friend who cannot see them, and online to
every friend who can.

Friends 1.0 decided "online" with `Bukkit.getPlayer`, for no particular viewer, and offered
nothing to hook into. So Friends 1.1 adds a `PresenceFilter`: a plugin answers "is this player
hidden?" and "can this viewer see this target?", and tells Friends when a hidden player appears
or disappears. Vanish stays the only place that knows the vanish rules.

## Behaviour

| When | Friends, for a friend who cannot see the player | For a friend who can |
| --- | --- | --- |
| The player is vanished | Offline in `/friend list`, the menu and `%friends_friendsonline%`; not counted in "N friends are online" | Online |
| The player vanishes | "is now offline", if Vanish sends that friend its fake leave line | Nothing |
| The player reappears | "is now online", if Vanish sends that friend its fake join line | Nothing |
| A vanished player joins or quits | Nothing | Friends' usual notice |
| Last seen | Counts from when the player vanished, or from their last visible session | The same |

"If Vanish sends its fake line" means `fake-quit-on-vanish` or `fake-join-on-reappear` is on, the
change is not silent, and `audience` is not `staff-only`: `BroadcastRule.reachesOrdinaryPlayers`
decides for both, so Friends'
notice and Vanish's line always agree. A player told "Alex left the game" is told "Alex is now
offline", and one told nothing is told nothing.

## Architecture

`platform/adapters/friends-adapter`, built with the `paper-adapter` convention like the other
seven, against `com.minecraftcitiesnetwork:friends-api`.

| Class | Does |
| --- | --- |
| `FriendsModule` | Entry class. Names no Friends type; hooks through `PartnerHook.attach` |
| `FriendsBinding` | Finds `FriendsApi`, registers the filter and the listener, returns what undoes both |
| `VanishPresence` | The `PresenceFilter`: hidden means vanished, or vanished when they quit; a viewer sees a hidden player when `VisibilityChecker.wouldSee` says so |
| `NoticeRecipients` | Which friends get Friends' notice for a vanish or a reappear |
| `FriendsListener` | `PostPlayerHideEvent` to `FriendsApi.announceLeft`, `PostPlayerShowEvent` to `announceJoined` |

Vanish's `paper-plugin.yml` lists Friends as an optional dependency that loads first and joins
the classpath.

**Threads.** Friends asks the filter on the main thread, on its database thread and on
PlaceholderAPI's threads. `VanishPresence` reads only `VanishedPlayers` and `VisibilityChecker`,
which is what the project's rule for code off the main thread allows.

**Join.** Vanish sets a joining player's state at `PlayerJoinEvent`, priority `LOWEST`. Friends
asks whether the player is hidden at `NORMAL`, so auto-vanish and a saved vanish are both known.
No hide event fires at join, so the adapter announces nothing.

**Quit.** With `reappear-on-quit`, Vanish makes the player visible inside its own quit handler,
before Friends chooses who hears of the quit. The filter would then say everybody sees them, and
every friend would be told that a player they never saw online has left. Vanish owns that fact,
so core keeps it: `QuitListener` calls `VanishedPlayers.markQuitting` first, and
`quitWhileVanished` stays true until the quit clean-up five ticks later, or the player's next
join. `VanishPresence` treats such a player as hidden, and the listener skips the reappear that
happens while quitting. An earlier draft kept this in the adapter, cleared at the next pre-login;
a second login arriving before the first connection's quit would then have left a visible player
hidden for a whole session.

## Conventions

`modules` (an adapter jar in `plugins/Vanish/modules/`), `threading` (above), `testing` and
`live-server-testing`. No setting, message, command, permission or stored data is added: the
adapter follows the broadcast settings that already exist.

## Error handling

- Friends missing or disabled: `PartnerHook` logs one line and the module does nothing. If
  Friends is disabled later, the hook removes the filter and the listener.
- Friends enabled without its service: one info line, nothing registered.
- An announce call fails only when Friends' database does; the adapter logs a warning. The
  player's vanish is not affected.

## Testing

- `VanishPresenceTest`, `NoticeRecipientsTest`: the two rules, with real core objects.
- `VanishedPlayersTest`, `BroadcastRuleTest` (core): the quit memory and the shared broadcast rule.
- `FriendsLiveTest` (M2): Friends and MariaDB (Testcontainers) on a real server, three behaviours,
  an op friend as the control in each:
  - a vanished friend looks offline and is announced as leaving, then as back;
  - a vanished player's quit and join reach only a friend who can see them;
  - with reappear-on-quit, a player who quits vanished is not announced as leaving a second time.
  The first two were seen failing with the adapter's registration removed, the third with
  `quitWhileVanished` left out of `VanishPresence.isHidden`. Reappear-on-quit is on for the whole
  class; the first two tests vanish ops, who bypass it.
- Only Friends' API is on Maven and its release jar sits in a private repository, so each
  developer puts the 1.1.0 release jar in `live-tests/partners/`, which git ignores. It is checked
  against its SHA-256 before each run, and the live test is skipped when the jar is missing.

## Known limitations

- While Vanish is being disabled it reveals everyone, but tells Friends nothing: those players
  show as online with an old "online for" time until they rejoin. Vanish is only disabled at
  shutdown or by a plugin manager.
- A vanished player's own "online for" time, and what friends who see them read, counts from the
  last time they were visible (see the Friends spec).
- `hide-real-join-quit: false` makes Vanish show a vanished player's real join and quit lines.
  Friends still treats them as hidden; an operator who turns that setting off has given the
  secret away already.
- A vanish undone because it could not be saved fires no event, so Friends has recorded a "left"
  that no "joined" follows until the player's next visible change or join.
