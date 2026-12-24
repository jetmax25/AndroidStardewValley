# ASV-604: Play the check-off sounds and start the shell's services

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#398) | logic | ASV-603 (`farm/FarmWrite.kt`), ASV-622 (edits `ShellActivity.kt` first) |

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

- [x] `CheckSoundPlayerTest` (fake player) ports: a check-on plays check and an un-check uncheck; neither when muted; More's sound row changes what the check sound reads; no sound on silent ringer; `changed = false` and imports are silent. Fails if ticking a box makes no sound.
- [x] `bothSoundFilesShip`: both raw resources open; the player requests no audio focus.
- [x] `LaunchCounterTest`: one increment per process, existing value kept.
- [x] A `ShellActivity` test: ticking a box in the running shell reaches the player.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51456941255 passed on `9a9e0bb3`, the head merged as #398 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ringer mode stands in for the iOS silent switch. | D5 platform equivalent. |
| Reuse `NUMBER_OF_LOGINS`. | It is the shipped app's launch count; a new key would restart every user's ad-free launches. |
| `LaunchCounter` repeats the key's string instead of editing `LoginManager` (its constant is private). | `LaunchCounterTest` reads the new value back through `LoginManager`, so the two cannot drift. |
| `ShellServices` takes a defaulted third argument, the `CheckSoundPlayer`. | The test seam; callers still write `ShellServices(activity, store)`. |
| The player reads `AppSettings.isMuted.first()` at each write. | A change on More counts at once, with no new accessor on `AppSettings`. |
| The `SoundPool` is loaded per activity and released on `ON_DESTROY`. | Nothing of the shell outlives its activity (A22). |
| `raw/check.m4a` and `raw/uncheck.m4a` are the iOS app's own `Assets/Sounds` files at `034ccf35`, byte-identical (same git blobs), with no separate licence note on either side (added by ASV-632). | The same stance as the sprites and font (D6, A7). |

## Close-out

Tests added: `checkoff/CheckSoundPlayerTest` (9), `pro/LaunchCounterTest` (2), `ui/shell/ShellCheckSoundTest` (1, in `testDebug` because `ShellActivity` is debug-only).

Each was seen to fail with the code broken on purpose, then restored:
- dropping the `changed`, muted and ringer guards, requesting audio focus, emptying `check.m4a`, removing the once-per-process cache and removing the collector failed eight of them;
- playing on an import, swapping the two sounds and lowering the volume failed the check-on, import and device-sound tests;
- reading another preferences key failed both `LaunchCounterTest` tests.

Commands, after merging `origin/master` with ASV-622:
- `./gradlew testDebugUnitTest --tests` on `CheckSoundPlayerTest`, `LaunchCounterTest`, `ShellCheckSoundTest`, `ShellFarmDayTest`, `ShellActivityTest`, `ShellActivityStartTest`, `ShellPlayerSwitchTest`, `ShellThemeTest`, `ShellScreenshotTest`, then `assembleDebug lintDebug`: `BUILD SUCCESSFUL in 20m 29s`, 53 tests, 0 failures.
- `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`: all pass.

Left open: the old `MainActivity` also adds to `NUMBER_OF_LOGINS`, so a debug process that opens both apps counts two. The sounds were not heard on a device.

The full validate command was not run locally (the Mac is shared and loaded); CI runs it, so that box stays unticked.
