# Vanish Plan 8: The other modules and the last live tests

**Goal:** the four remaining modules of spec section 3 (`essentials-adapter`, `libsdisguises-adapter`, `discordsrv-adapter`, `openinv-adapter`), and the live tests not yet written: R1 (reload), S1 (restart), T1 (suggestions across Cloud parsers and tooltips), and the no-plugin half of M1.
**Spec:** [docs/superpowers/specs/2026-11-01-vanish-paper-plugin-design.md](../specs/2026-11-01-vanish-paper-plugin-design.md), sections 3, 8.1 and 11.
**Builds on:** [plan 7](2026-11-03-vanish-7-tags-modules.md), merged to `main` as `1258c2c`.

## Series

| Plan | Scope |
|---|---|
| 1 to 7 | Done |
| **8. The other modules and the last live tests** (this plan) | Four adapters, R1, S1, T1, M1 without partner plugins |

## Design settled here

- **Each adapter is shaped like plan 7's:** an entry class that names no partner type, a binding that does and returns a `Runnable` undoing everything, `isPluginEnabled` and `catch (LinkageError)` around it, and one INFO line when the partner is missing. Rules that need no partner type live in a plain class with unit tests.
- **Essentials and AFK.** The spec's line "if an AFK player vanishes, they are un-hidden for one tick" had the direction wrong. Running a command takes a player out of AFK, and Essentials announces that unless the player is hidden. So when an AFK player who may vanish runs `/vanish` or `/v` while visible, the adapter hides them in Essentials first, and un-hides them one tick later only if the vanish did not happen. This is what SuperVanish's Essentials hook does. The spec is corrected.
- **Essentials' own vanish is turned off** when Vanish hides a player (`User#setVanished(false)`), so two vanish systems never fight over one player.
- **`essentials.vanish.interact`** is Essentials' own permission and needs no code; the spec line stays as a note.
- **DiscordSRV:** `sendLeaveMessage` and `sendJoinMessage` take the in-game message text, which DiscordSRV puts in its own template. The adapter passes the plain text of `integration.discord-fake-quit` and `integration.discord-fake-join` with the player's tags. `sendLeaveMessage` does not check vanish metadata itself, so calling it after the vanish works.
- **OpenInv:** a small `SilentContainerLedger` remembers which players the adapter turned silent-container status on for, so it only turns off what it turned on.
- **Partner-plugin live tests were first left out (see changes below).** Running EssentialsX, LibsDisguises, OpenInv, DiscordSRV, LuckPerms and VaultUnlocked in a test server executes downloaded third-party code; that needs the owner's approval first. Each adapter is unit-tested where it has rules, compiles against the real API, and is live-tested loading without its plugin. Download coordinates and SHA-512 checksums for 26.3-compatible builds are recorded below for when it is approved.

## Versions

| Library | Version | Repository |
|---|---|---|
| EssentialsX | 2.21.2 | `https://repo.essentialsx.net/releases/` |
| LibsDisguises | 26.10.24 | `https://mvn.lib.co.nz/public/` |
| DiscordSRV | 1.30.5 | `https://nexus.scarsz.me/content/groups/public/` |
| OpenInv | 5.3.5 | `https://jitpack.io` (`com.github.Jikoo:OpenInv`) |

Plugin builds for a later partner-plugin live test (not downloaded by the build yet):

| Plugin | URL | SHA-512 starts |
|---|---|---|
| EssentialsX 2.22.0 | `https://cdn.modrinth.com/data/hXiIvTyT/versions/nY6VN1XH/EssentialsX-2.22.0.jar` | `472ecf71924801723643` |
| LibsDisguises 26.10.24 | `https://github.com/libraryaddict/LibsDisguises/releases/download/v26.10.24/LibsDisguises-26.10.24-Github.jar` | `0b6349e5905910219107` |
| OpenInv 5.3.5 | `https://cdn.modrinth.com/data/1UlvXbzL/versions/DtpGKTg8/OpenInv.jar` | `cf0afc1c7459eeaa7135` |
| DiscordSRV 1.30.5 | `https://cdn.modrinth.com/data/UmLGoGij/versions/ATlquwiT/DiscordSRV-Build-1.30.5.jar` | `ef31c7dd8962c7f907bc` |
| LuckPerms 5.5.71 | `https://cdn.modrinth.com/data/Vebnzrzj/versions/b0mk8uS6/LuckPerms-Bukkit-5.5.71.jar` | `188a91f0a543d23bfda3` |
| VaultUnlocked 2.20.3 | `https://cdn.modrinth.com/data/ayRaM8J7/versions/qZgRzoYs/VaultUnlocked-2.20.3.jar` | `0eedea1591459e7e3273` |

## Changes made while building

- **Partner-plugin live tests were approved and added** (`PartnerLiveTest`), with plain Vault 1.7.3 in place of VaultUnlocked, at the owner's choice. Vault 1.7.3 has no published checksum; its SHA-512 is pinned. LibsDisguises uses GitHub's published SHA-256.
- **Bug found by the partner test:** DiscordSRV disables itself a second after enabling when it has no bot token. The adapter had already hooked in, and every later vanish threw `NoClassDefFoundError`. The host now has `PartnerHook`, which every module uses: hook only into an enabled partner, catch `LinkageError`, and unhook on the partner's `PluginDisableEvent`. This also replaced seven copies of the same module body. DiscordSRV sends also wait for `DiscordSRV.isReady`.
- **Essentials test changed:** `/list` already leaves out players Bukkit hides, so a `/list` test passed with the adapter's hidden flag removed. The test now uses Essentials' AFK announcement, which checks only the hidden flag, and a second test covers the AFK-before-vanish rule; both fail without the adapter.
- **Task 1, `VanishCommandLine`:** naming `VanishCommands.ROOT` made the compiler load Cloud, which adapters do not compile against, so the two labels are repeated with a comment.
- **Task 1, Essentials hides on `PostPlayerHideEvent`,** not `PlayerHideEvent`: a vanish can still fail after the hide event, which would leave a visible player hidden in Essentials.
- **Task 5, S1 sensitivity:** emptying the vanished set at enable did not fail S1, because a joining player's state is read from the database while connecting. Making the database write do nothing fails it.
- **Task 6, two suggestion layers:** T1 passed with the suggestion event filter disabled, because the suggestion packet filter also removes hidden names. With both disabled, eleven forms leak (selector for the op; custom provider, `team:<name>`, tooltips, async custom provider and the Bukkit command for both); with either one alone, none do. Cloud's `PlayerParser` and `OfflinePlayerParser` check `canSee` themselves.
- **Live tests run three at a time.** Each test JVM claims a slot folder with a file lock and keeps it across runs, Paper unpacks once into a shared folder, and plugin jars are linked. A first attempt keyed folders on Gradle's worker number, which changes every run: it generated a new world per run and grew the disk by about 800 MB a run. Four servers at once left the machine swapping and ran slower than one at a time.
- **Not covered live:** `namebook-adapter` with Namebook installed, since Namebook has no public build.
- **Result:** 253 unit tests and 39 live tests, all passing; the live suite takes about 1 minute 40 seconds.

## Baseline

`main` at `1258c2c`: 246 unit tests and 29 live tests, all passing.

---

## Task 1: `essentials-adapter`

**Files:** `platform/adapters/essentials-adapter/`: `build.gradle.kts`, `module-manifest.yml`, `EssentialsModule`, `EssentialsBinding`, `EssentialsListener`, `VanishCommandLine`; test `VanishCommandLineTest`. Catalog `essentialsx`; repository `repo.essentialsx.net/releases` limited to group `net.essentialsx`. Essentials' Bukkit and Spigot dependencies are excluded.

- [ ] Write the failing test:

```java
class VanishCommandLineTest {

    @Test
    void theVanishCommandAndItsAliasAreRecognised() {
        Assertions.assertTrue(VanishCommandLine.isVanishCommand("/vanish"));
        Assertions.assertTrue(VanishCommandLine.isVanishCommand("/v on"));
        Assertions.assertTrue(VanishCommandLine.isVanishCommand("/VANISH"));
        Assertions.assertTrue(VanishCommandLine.isVanishCommand("/vanish:vanish off"));
    }

    @Test
    void otherCommandsAreNot() {
        Assertions.assertFalse(VanishCommandLine.isVanishCommand("/vanishing"));
        Assertions.assertFalse(VanishCommandLine.isVanishCommand("/essentials:vanish"));
        Assertions.assertFalse(VanishCommandLine.isVanishCommand("/msg v hi"));
        Assertions.assertFalse(VanishCommandLine.isVanishCommand(""));
    }
}
```

`/essentials:vanish` is Essentials' own command and is left alone.

- [ ] Run it; expect FAIL. Implement `VanishCommandLine.isVanishCommand(String)`: the first word without its `/`, lower-cased; with a namespace, only `vanish:`; then `vanish` or `v`.
- [ ] Implement the binding and listener:
  - `PlayerJoinEvent` at `MONITOR`: `setHidden(vanished)`, so a player who reappeared while offline is not left hidden.
  - `PlayerHideEvent` at `MONITOR`, ignoring cancelled: turn off Essentials' vanish if on, forget any pending AFK hide, `setHidden(true)`.
  - `PostPlayerShowEvent`: `setHidden(false)`.
  - `PlayerCommandPreprocessEvent` at `HIGHEST`, ignoring cancelled: a visible player with `vanish.command.toggle` who is AFK and runs the vanish command is hidden now and, one tick later, un-hidden unless they vanished.
  - A task every 100 ticks re-hides every online vanished player Essentials shows, because other Essentials features can clear the flag.
  - The returned `Runnable` unregisters the listener, cancels the task, and un-hides nobody: on shutdown Vanish reveals everyone itself.
- [ ] `./gradlew build`; commit `Add essentials-adapter`.

## Task 2: `libsdisguises-adapter`

**Files:** `platform/adapters/libsdisguises-adapter/`: `LibsDisguisesModule`, `LibsDisguisesBinding`, `DisguiseListener`. Catalog `libsdisguises`; repository `mvn.lib.co.nz/public` limited to group `me.libraryaddict.disguises`.

- `DisguiseEvent` at `LOW`, ignoring cancelled: if the disguised entity is a vanished player, cancel and tell the command sender (or the player) `integration.disguise-denied-vanished`.
- `PlayerHideEvent` at `LOW`, ignoring cancelled: if `DisguiseAPI.isDisguised(player)`, cancel and tell the player `integration.vanish-denied-disguised`.
- No rule here needs more than one condition, so this adapter has no unit test; it is checked by compiling against the real API and by the module live test.
- [ ] `./gradlew build`; commit `Add libsdisguises-adapter`.

## Task 3: `discordsrv-adapter`

**Files:** `platform/adapters/discordsrv-adapter/`: `DiscordSrvModule`, `DiscordSrvBinding`, `DiscordAnnouncer`, `FakeAnnouncement`; test `FakeAnnouncementTest`. Catalog `discordsrv`; repository `nexus.scarsz.me/content/groups/public` limited to group `com.discordsrv`.

- [ ] Test first: `FakeAnnouncement.shouldSend(boolean silent, boolean enabled)` is true only when not silent and enabled.
- [ ] `DiscordAnnouncer` listens to `PostPlayerHideEvent` and `PostPlayerShowEvent` at `MONITOR`. When `fake-quit-on-vanish` or `fake-join-on-reappear` is on and the change is not silent, it sends `sendLeaveMessage` or `sendJoinMessage` with the plain text of the integration message, filled with `messageTags().forSubject(player)`.
- [ ] `./gradlew build`; commit `Add discordsrv-adapter`.

## Task 4: `openinv-adapter`

**Files:** `platform/adapters/openinv-adapter/`: `OpenInvModule`, `OpenInvBinding`, `SilentContainerListener`, `SilentContainerLedger`; test `SilentContainerLedgerTest`. Catalog `openinv`; jitpack limited to `com.github.Jikoo`.

- [ ] Test first, `SilentContainerLedger`:
  - `turnOn(id, alreadyOn)` returns true (the adapter should turn it on) only when it was off, and remembers that it did.
  - `turnOff(id)` returns true only for a player the ledger turned on, and forgets them.
  - A second `turnOn` for a remembered player returns false.
- [ ] `SilentContainerListener`: on `PostPlayerHideEvent` and on `PlayerJoinEvent` at `MONITOR` for a vanished player with `vanish.silentchest`, turn on OpenInv's silent-container status through the ledger. On `PostPlayerShowEvent` and `PlayerQuitEvent`, turn it off through the ledger.
- [ ] The binding calls `plugin.silentChests().disable()` and returns a `Runnable` that turns off every status the ledger still holds, unregisters, and calls `enable()`.
- [ ] `./gradlew build`; commit `Add openinv-adapter`.

## Task 5: Reload and restart live tests (R1, S1)

**Files:** `LiveServer` (keep `Setup` for `restart()`, `vanishFolder()`), `ReloadLiveTest`, `RestartLiveTest`.

- [ ] `LiveServer.restart()`: stops the server and starts it again with the same setup, without wiping `plugins/Vanish`.
- [ ] R1: Alex vanishes. `messages.yml` gets a new `vanish.vanished` text and `settings.yml` is broken; `vanish reload` from the console logs the failure, and Alex's next vanish message is still the old text. With `settings.yml` restored, a second reload succeeds, the new text is used, and throughout Sam never sees Alex. The expected reload error is the only Vanish problem allowed.
- [ ] S1: Alex vanishes and leaves; the server restarts; Alex joins and Sam never sees Alex.
- [ ] Prove each can fail: make `ReloadService` swap even when loading failed; make the vanished set start empty on enable.
- [ ] Commit `Add reload and restart live tests`.

## Task 6: Suggestions across Cloud (T1)

**Files:** `platform/test-companion` gains Cloud (shaded, test-only) and `/vtcloud`; `TestClient.suggestionTooltips`; `CloudSuggestionLiveTest`.

- [ ] `/vtcloud` subcommands with Cloud's Paper manager: `player <PlayerParser>`, `offline <OfflinePlayerParser>`, `selector <SinglePlayerSelectorParser>`, `custom <name>` (a provider over `getOnlinePlayers()`), `team <team:name>` and `tooltip <word>` (a suggestion `hi` whose tooltip names each online player). A Bukkit `/vtbukkit <name>` command completes online names the Bukkit way.
- [ ] The test: Sam (non-op) and an op, with `see-permission-enabled: false`, are offered Alex in every form before the vanish, and none after it, with Lee as the visible control in every form.
- [ ] Prove it can fail: disable `SuggestionFilterListener`.
- [ ] Commit `Add the Cloud suggestion live test`.

The client-completed `entity` argument is completed from the client's own player list, which the tab-list filter already empties of hidden players (packet live tests).

## Task 7: M1 without partner plugins

- [ ] Extend `ModuleLiveTest`: all seven modules log their "not installed" line.
- [ ] Commit `Cover every module in the module live test`.

## Task 8: Docs

- [ ] Spec: Essentials AFK line; adapters' rule classes; partner-plugin live tests pending.
- [ ] `CLAUDE.md`: the seven adapters.
- [ ] Record changes made while building; run `./gradlew build` and `./gradlew :live-tests:liveTest`; commit `Document the remaining modules`.
