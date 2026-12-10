# ASV-515: Save the sound and font choices under iOS's keys and apply the font live

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-544 (`app/src/debug/…/ui/shell/ShellActivity.kt`, edited by both) |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits)
**iOS reference (at `034ccf35`):**
- `StardewValleyGuide/StardewValleyGuide/PropertyManager.swift:52-61` (`fontStyle`: the String under key `fontStyle`; absent, or a value no build wrote, reads `.pixel`), `:63-70` (`isMuted`: the Bool under key `muted`, absent = `false`), `:89-95` (`getValue` / `store`: `UserDefaults.standard`), `:116-133` (`StoredProperties`: the raw values `muted`, `fontStyle`).
- `StardewValleyGuide/StardewValleyGuide/AppLaunchCoordinator.swift:247-256` (the host's `SoundEffectsSetting` over `PropertyManager.isMuted`, and `FontStyleSetting` whose `select` saves the choice and applies it at once with `StardewTheme.setFontStyle`).
- `Packages/MoreFeature/Sources/MoreFeature/MoreFeature.swift:4-15` (`SoundEffectsSetting`: `isMuted` / `setMuted`), `:17-28` (`FontStyleSetting`: `current` / `select`; the package holds no storage key).
- `Packages/CoreUI/Sources/CoreUI/Foundation/StardewTheme.swift:7-17` (`FontStyle`: `pixel`, `system`; titles "Pixel font", "System font").
- Tests ported: `StardewValleyGuide/StardewValleyGuideTests/ShellHostViewControllerTests.swift:317` `testTheSoundSettingReadsAndWritesTheLegacyMutedKey`, `:337` `testMoresSoundRowChangesWhatTheCheckSoundReads` (its key half; see Decisions); `StardewValleyGuide/StardewValleyGuideTests/ThemeFontStyleTests.swift:47` `testAnAbsentOrUnknownSavedValueIsThePixelDefault`, `:58` `testLaunchAppliesTheSavedFontStyle`, `:81` `testTheSettingSavesTheChoiceAndAppliesItAtOnce`, `:97` `testAFontChangeReachesEveryBarOnTheRealRoot`.

## Scope

- `…/settings/AppSettings.kt` (new): the device settings the More screen shows, over the app's `SharedPreferences` file `StardewApp.PREFS` (`"PREFS"`, `StardewApp.kt:61`, the file `FarmStore` and `ActivePlayerPreference` already use, `ShellActivity.kt:84`):
  - `isMuted: Flow<Boolean>` and `setMuted(Boolean)`: key `muted`, a Boolean; absent reads `false` (iOS `PropertyManager.isMuted`).
  - `fontStyle: Flow<FontStyle>` and `setFontStyle(FontStyle)`: key `fontStyle`, the String `FontStyle.key` (`ui/design/StardewTypography.kt:23-26`: `pixel`, `system`); absent, an unknown string or a non-String value reads `FontStyle.Pixel` (iOS `PropertyManager.fontStyle`).
  - Both flows follow a write made anywhere (an `OnSharedPreferenceChangeListener`, as `FarmStore.kt` about line 395 follows its selected-farm key), so a screen showing the value redraws (iOS `ChecklistHeaderTests.testAChangeMadeElsewhereShowsWhenTheListComesBack`, ported by ASV-518).
  - One plain accessor, `currentFontStyle(): FontStyle` (a synchronous read for `ShellTheme`'s first frame). *Amended (orchestrator, see Decisions):* ASV-516 (#309) built `SoundEffectsSetting(isMuted: Flow<Boolean>, setMuted: (Boolean) -> Unit)` and `FontStyleSetting(current: Flow<FontStyle>, select: (FontStyle) -> Unit)` over the flows, not over synchronous accessors, so ASV-518 passes `settings.isMuted` / `settings::setMuted` and `settings.fontStyle` / `settings::setFontStyle` with no adapter; `currentlyMuted()` has no user in Scope and is dropped.
  - `AppSettings.create(context)` (as `ListDisplayOptionsStore.create`, `ui/design/ListDisplayOptions.kt:136-137`).
- `…/ui/shell/ShellTheme.kt` (new): `@Composable fun ShellTheme(settings: AppSettings, content)`: `StardewTheme(fontStyle = <the saved style, collected>)`. The first frame reads `currentFontStyle()` (no pixel-face flash for a saved System choice: iOS `applySavedTheme` runs at launch), then follows the flow, so a choice on More changes every bar and row at once (iOS `select` → `StardewTheme.setFontStyle`).
- `app/src/debug/java/…/ui/shell/ShellActivity.kt` (edit, `StardewTheme {` at about line 106): becomes `ShellTheme(settings) {`, `settings` built once in `onCreate` through a test seam beside `farmStoreProvider` (`settingsProvider: (Context) -> AppSettings`).
- Nothing plays a sound yet: the check-off sound is S8 (MATRIX "Checklists (S4–S5)" row: "check-off sound … (S8)"). S8's player reads `AppSettings` `muted` before it plays, as iOS `CheckSoundHook.isMuted` reads `PropertyManager.isMuted`.

## Out of scope

- The More screen and its rows (ASV-516 model, ASV-518 screen). The check-off sound itself (S8).
- The old screens (D11): neither key changes them. The old app has no sound or font setting (no `"muted"` or `"fontStyle"` string anywhere in `app/src/main` at `c3204d5b`), so nothing carries over and nothing is migrated (D10 untouched).

**Files:** new `…/settings/AppSettings.kt`, new `…/ui/shell/ShellTheme.kt`; edit `app/src/debug/java/…/ui/shell/ShellActivity.kt`; tests new `test/…/settings/AppSettingsTest.kt`, new `app/src/testDebug/java/…/ui/shell/ShellThemeTest.kt`. About 260 lines (main about 110, tests about 150).

## Acceptance criteria

- [x] `AppSettingsTest.theSoundSettingReadsAndWritesTheMutedKey` (iOS `testTheSoundSettingReadsAndWritesTheLegacyMutedKey`): `PREFS` `muted` = true reads muted, false reads not muted, `setMuted(true)` stores the Boolean `true` under `muted`; an empty file reads not muted.
- [x] `AppSettingsTest.aMoreSoundFlipChangesWhatTheCheckSoundWillRead` (the key half of iOS `testMoresSoundRowChangesWhatTheCheckSoundReads`): `setMuted(true)` then `isMuted.first()` is true and the stored value is `true` under the literal key `"muted"`; `setMuted(false)` reverses it.
- [x] `AppSettingsTest.anAbsentOrUnknownSavedValueIsThePixelDefault` (iOS `testAnAbsentOrUnknownSavedValueIsThePixelDefault`): absent, `"comic-sans"` and the Int `42` under `fontStyle` all read `FontStyle.Pixel`.
- [x] `AppSettingsTest.theSettingSavesTheChoiceUnderItsKey` (iOS `testTheSettingSavesTheChoiceAndAppliesItAtOnce`, its storage half): `setFontStyle(System)` stores `"system"` under `fontStyle`; `setFontStyle(Pixel)` stores `"pixel"`.
- [x] `AppSettingsTest.aWriteElsewhereReachesTheFlows`: a write through a second `AppSettings` over the same file is emitted by the first one's `isMuted` and `fontStyle`.
- [x] `ShellThemeTest.launchAppliesTheSavedFontStyle` (iOS `testLaunchAppliesTheSavedFontStyle`): with `"system"` saved, `ShellActivity`'s first frame reads `FontStyle.System` from the theme in scope (a probe composable reading `StardewTheme`'s typography).
- [x] `ShellThemeTest.aFontChangeReachesTheWholeShellAtOnce` (iOS `testTheSettingSavesTheChoiceAndAppliesItAtOnce` apply half, and `testAFontChangeReachesEveryBarOnTheRealRoot`): in a running `ShellActivity`, `setFontStyle(System)` makes the probe read `System` without recreating the activity; `setFontStyle(Pixel)` restores `Pixel`.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 170 iOS lines: `PropertyManager.swift:52-70, 116-133`, `AppLaunchCoordinator.swift:247-256`, `MoreFeature.swift:4-28`, `ShellHostViewControllerTests.swift:317-363`, `ThemeFontStyleTests.swift:47-62, 81-112`. | Budget (about 500). |
| Keys are iOS's exact strings, `muted` (Boolean) and `fontStyle` (String `pixel` / `system`), in the `PREFS` file. | Persisted names are iOS's (LANES rule 10; D1). iOS keeps both in `UserDefaults.standard`; `PREFS` is Android's one app-wide preferences file. |
| No lock and no race test. | Both writes are blind sets of the chosen value (iOS `setMuted(!isOn)` from the switch's new state, `select(style)`), never a read-modify-write (LANES rule 2 covers read-modify-writes only). |
| The check-off-sound half of `testMoresSoundRowChangesWhatTheCheckSoundReads` (`CheckSoundHook().isMuted()`) is not ported here: S8 ports it with the sound. | No sound player exists before S8 (MATRIX Checklists row). |
| Not ported from `ThemeFontStyleTests.swift`: `:27` and `:38` (font registration: S1's ASV-003 fonts), `:65` (a UIKit bar following a text-size notification: Compose reads the font scale on every composition), `:114` (the Ask bubble: S9 assistant), `:136` (Fishing's placeholder: not More). From `Release880SaveCarryThroughTests.swift:296` (`testEveryUserDefaultsKeyIsStillReadAsBefore`): not ported, iOS's own 8.8.0 `UserDefaults` carry-through; Android's carry-over is Room v4 (D10) and the old Android app never wrote `muted`. | Each belongs to another feature or has no Android counterpart. |
| The shell theme follows the saved font through one new `ShellTheme` composable rather than inside `StardewShell.kt`. | After ASV-500 no feature ticket edits `StardewShell.kt` (routing contract); the theme wraps the shell in `ShellActivity`, which ASV-544 also edits (its first-farm step, `:132-152`), so this ticket runs after it. |
| (Orchestrator amendment) Scope line 20 amended: `currentlyMuted()` dropped, `currentFontStyle()` kept for `ShellTheme`'s first frame only. | ASV-516 (#309) consumes the four flow/setter members directly (`more/MoreModel.kt` `SoundEffectsSetting`, `FontStyleSetting`; its close-out "For ASV-518"), so no synchronous accessor is needed for More; only the first frame needs one. |
| (Implementer) Non-Boolean `muted` reads `false`, as a non-String `fontStyle` reads Pixel. | iOS `getValue(for: .muted) as? Bool ?? false`; `SharedPreferences.getBoolean` would throw `ClassCastException` instead, so both reads go through `preferences.all[key]` with a type check. |
| (Implementer) A null changed key (the file cleared, API 30+) re-reads both flows. | `OnSharedPreferenceChangeListener` reports `clear()` as a null key from API 30; without it a cleared file would leave the flows on the old value. |
| (Implementer) `ShellActivity` gains a second test seam, `themeProbe: (@Composable () -> Unit)?`, drawn inside the shell's theme beside `StardewShell`. | The ticket's `ShellThemeTest` needs "a probe composable reading `StardewTheme`'s typography" inside the running activity's theme; `ShellActivity` is debug-only, and null (the default) draws nothing. |
| (Implementer) Added `AppSettingsTest.aCancelledCollectorLeavesNoListener` (not in the ticket's boxes). | The listener rule (no leak; a strong reference while collected) needed a test: it counts the listeners `SharedPreferencesImpl` holds after a `System.gc()` while collected (1) and after cancellation (0). |
| (Implementer) Started on `origin/master` while ASV-544 (#305) was open; both edit `ShellActivity.kt`. | Orchestrator instruction: proceed. The first push read the settings beside the theme, after `val viewedPlayer = …`, the line #305 follows with `shellViewedPlayer = viewedPlayer`, so the two conflicted in text. The review moved `val settings = settingsProvider(applicationContext)` up beside `val store = farmStoreProvider(applicationContext)`, as Scope says; `git merge-tree` against #305's branch then gave no conflict. Once #305 merged (`c7e77626`), `git merge origin/master` was clean (LANES order ASV-544 → ASV-515 kept), and `ShellActivityStartTest`, `ShellThemeTest` and `AppSettingsTest` pass on the merge. |
| (Implementer, review of #321) Each flow registers its listener before the first read and conflates. | A write between the read and the registration would otherwise be lost; `distinctUntilChanged` drops the repeated value, and `conflate` keeps a slow collector on the latest value. |

## Close-out

**Files.** New `app/src/main/java/…/settings/AppSettings.kt` (87 lines), new `app/src/main/java/…/ui/shell/ShellTheme.kt` (21 lines); `app/src/debug/java/…/ui/shell/ShellActivity.kt` edited (`ShellTheme(settings)` for `StardewTheme`, the settings read beside the store, seams `settingsProvider` and `themeProbe`); new `app/src/test/java/…/settings/AppSettingsTest.kt` (8 cases: the review of #321 added `aNonBooleanMutedReadsNotMuted` and `aClearedFileReachesTheFlows`), new `app/src/testDebug/java/…/ui/shell/ShellThemeTest.kt` (2 cases). No other source file. Main about 120 lines and tests about 280, over the ticket's estimate by the extra leak test and the seams' set-up.

**Commands** (local, `--no-daemon -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g`).
- `testDebugUnitTest --tests '*.settings.AppSettingsTest' --tests '*.ui.shell.ShellThemeTest'`: AppSettingsTest `tests 6 failures 0 errors 0`, ShellThemeTest `tests 2 failures 0 errors 0`.
- Mutation runs: 13 mutations (11, then 2 more after the review of #321: `muted` parsed from any type, a cleared file ignored) of `AppSettings.kt`, `ShellTheme.kt` and `ShellActivity.kt`, each run against both classes; every one fails at least one case (list in the PR body).
- `assembleDebug lintDebug performanceTest`: `BUILD SUCCESSFUL in 2m 24s`.
- `testDebugUnitTest verifyRoborazziDebug`: `BUILD SUCCESSFUL in 8m 6s`, 3611 tests, 0 failures, 0 errors, 0 skipped (summed over `app/build/test-results/testDebugUnitTest/*.xml`). The two runs before it died in the test JVM's C2 compile of `android.database.sqlite.SQLiteDatabase::rawQueryWithFactory` (SIGSEGV in `Node::uncast`, exit 134: the local JDK 21.0.2 crash ASV-136 and ASV-498 record); the green run set `JAVA_TOOL_OPTIONS='-XX:CompileCommand=quiet -XX:CompileCommand=exclude,android.database.sqlite.SQLiteDatabase::rawQueryWithFactory'` (environment only, nothing committed). CI is the reference run.
- `tools/check_reference_data.py`, `scripts/check_item_images.py`, `tools/sync_ios_content.py --check`, `tools/build_v4_id_map.py --check`: exit 0 each ("Reference data ok", "missing 0", "79 files match MANIFEST.json", "v4 id map and seed databases up to date").

**For ASV-518 (checked against `settings/AppSettings.kt` and `more/MoreModel.kt`).**
- Package `com.pickledgames.stardewvalleyguide.settings`. `class AppSettings(preferences: SharedPreferences)`; `AppSettings.create(context)` is the app's `PREFS` file. Members: `val isMuted: Flow<Boolean>`, `fun setMuted(Boolean)`, `val fontStyle: Flow<FontStyle>`, `fun setFontStyle(FontStyle)`, `fun currentFontStyle(): FontStyle`; constants `AppSettings.MUTED` (`"muted"`) and `AppSettings.FONT_STYLE` (`"fontStyle"`). No `currentlyMuted()` (amended Scope).
- `SoundEffectsSetting(settings.isMuted, settings::setMuted)` and `FontStyleSetting(settings.fontStyle, settings::setFontStyle)` type-check as written against `MoreModel.kt`'s `(Flow<Boolean>, (Boolean) -> Unit)` and `(Flow<FontStyle>, (FontStyle) -> Unit)`: no adapter.
- Both flows are cold `callbackFlow`s with `distinctUntilChanged`: each emits the saved value at once, then again on each write to its key from any writer on the file (or on a `clear()`). Each collection registers one listener and unregisters it when cancelled. The listener runs on the main thread (SharedPreferences posts there); the first read runs on the collector's thread (an in-memory map once the file is loaded).
- The font choice is already live: `ShellActivity` wraps the shell in `ShellTheme(settings)`, so `setFontStyle` from the More screen changes every bar and row with no other wiring. ASV-518 needs the same `AppSettings` file, not the same instance: build one with `AppSettings.create(context)` (or pass the shell's down through `ExploreDependencies`). Any instance's write reaches the theme (`aWriteElsewhereReachesTheFlows`).
- Both setters use `apply()` (in-memory at once, disk later); a flow re-read right after a setter sees the new value.
- `ShellActivity.settingsProvider` and `ShellActivity.themeProbe` are test seams (reset them in `@After`, as `ShellThemeTest` does).

**Left.** The check-off sound's read of `muted` (S8, iOS `CheckSoundHook.isMuted`).
