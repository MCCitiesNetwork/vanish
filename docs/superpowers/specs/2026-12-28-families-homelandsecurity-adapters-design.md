# Vanish: Families and HomelandSecurity adapters design

**Date:** 2026-12-28
**Status:** Agreed (hooks in both plugins plus adapters in Vanish, over both plugins using Bukkit's
`canSee`)
**Scope:** the `families-adapter` and `homelandsecurity-adapter` modules. Each hook is specified in its
own repository, `docs/superpowers/specs/2026-12-28-presence-filter-design.md`.

## Goal

A vanished player looks offline in Families and HomelandSecurity to everyone who cannot see them, and
online to everyone who can.

Why not Bukkit's `canSee`: with `reappear-on-quit` a player is visible again before the partner handles
the quit, a Discord alert has no viewer to ask about, and nothing would tell Families to send "partner
left" with a fake leave line.

## Architecture

Both use the `paper-adapter` convention, `PartnerHook.attach`, and an entry class that names no partner
type. "Hidden" means vanished, or vanished when they quit, as in the Friends adapter.

| Module | Does |
| --- | --- |
| `families-adapter` | Adds a filter to `FamiliesApi`. `PostPlayerHideEvent` calls `announceLeft` and `PostPlayerShowEvent` calls `announceJoined`, for those who get Vanish's fake line and could not see the player |
| `homelandsecurity-adapter` | Registers a `PresenceFilter` with the `ServicesManager`, and unregisters it on unhook. No listener |

The Friends adapter's `VanishPresence` rule and `NoticeRecipients` are now needed three and two times.
They move to the plugin's `module` package, and each adapter wraps them in its partner's interface.

`paper-plugin.yml` lists both partners as optional dependencies that load first and join the classpath.

## Releases

The adapters compile against apis that are not released. Until they are, the build takes snapshots
from the local Maven repository, so this branch must not be merged before both apis are published and
the version catalog names the releases.

## Testing

Unit tests for the shared rule and the recipients. Live tests, each with an op who can see the vanished
player as the control, each seen failing with the adapter's registration removed:

- Families: a vanished partner's join and quit are not announced, a fake leave sends "partner left",
  and `/marry` on a vanished player answers as for an offline name.
- HomelandSecurity: a wanted player who joins vanished is not announced to an officer who cannot see
  them, and `/consent` answers that officer as for an offline name. Tracking starts only from a
  screen, which the test client cannot click, so HomelandSecurity's own unit tests cover it.

## Known limitations

Those of the two hook specs.
