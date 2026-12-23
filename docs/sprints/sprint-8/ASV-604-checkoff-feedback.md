# ASV-604: Play the check-off sounds and start the shell's services

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-603 (`farm/FarmWrite.kt`), ASV-622 (edits `ShellActivity.kt` first) |

**Parity row:** `docs/parity/MATRIX.md` → More (the sound is stored, played now)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/ShellHostViewController.swift` (`CheckSound`, `CheckSoundHook`); `StardewValleyGuide/StardewValleyGuide/Assets/Sounds/{Check,Uncheck}.m4a`; `AppDelegate.swift` (`updateLogins`); tests `ShellHostViewControllerTests.swift`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

- Copy the two iOS sounds (`git show 034ccf35:… >`) to `app/src/main/res/raw/check.m4a` and `uncheck.m4a`.
- `…/ui/shell/ShellServices.kt`: `class ShellServices(activity: ComponentActivity, store: FarmStore)` plus `@Composable fun Provide(navController, content)`. It follows the activity lifecycle, collects `store.writes` while started and is the single seam later Pro tickets extend; a release activity (Sprint 9) constructs it and calls `Provide` the same way. Debug `ShellActivity` does both, with a companion factory seam for tests.
- `…/checkoff/CheckSoundPlayer.kt`: `changed` check-on plays check, un-check plays uncheck, at volume 1.0; nothing when More's "Muted" setting (`settings/AppSettings.isMuted`) is on or the ringer mode is not normal. `SoundPool` with `USAGE_ASSISTANCE_SONIFICATION`, no audio focus (music keeps playing).
- `…/pro/LaunchCounter.kt`: the session number. Once per process, on the first `ShellServices`, add 1 to `NUMBER_OF_LOGINS` in `StardewApp.PREFS` (the key `managers/LoginManager.kt` already keeps), so upgrading users keep their count.

**Files:** new `…/ui/shell/ShellServices.kt`, `…/checkoff/CheckSoundPlayer.kt`, `…/pro/LaunchCounter.kt`, `app/src/main/res/raw/{check,uncheck}.m4a`, `test/…/checkoff/CheckSoundPlayerTest.kt`, `test/…/pro/LaunchCounterTest.kt`; edited `app/src/debug/java/com/pickledgames/stardewvalleyguide/ui/shell/ShellActivity.kt`. About 250 lines.

## Out of scope

- Ads and review (ASV-605 to 607). Old screens (no sound there). Haptics.

## Acceptance criteria

- [ ] `CheckSoundPlayerTest` (fake player) ports: a check-on plays check and an un-check uncheck; neither when muted; More's sound row changes what the check sound reads; no sound on silent ringer; `changed = false` and imports are silent. Fails if ticking a box makes no sound.
- [ ] `bothSoundFilesShip`: both raw resources open; the player requests no audio focus.
- [ ] `LaunchCounterTest`: one increment per process, existing value kept.
- [ ] A `ShellActivity` test: ticking a box in the running shell reaches the player.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ringer mode stands in for the iOS silent switch. | D5 platform equivalent. |
| Reuse `NUMBER_OF_LOGINS`. | It is the shipped app's launch count; a new key would restart every user's ad-free launches. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
