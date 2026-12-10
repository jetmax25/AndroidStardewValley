# ASV-515: Save the sound and font choices under iOS's keys and apply the font live

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-544 (`app/src/debug/…/ui/shell/ShellActivity.kt`, edited by both) |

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
  - Plain accessors `currentlyMuted(): Boolean` and `currentFontStyle(): FontStyle` (synchronous reads, for a first frame and for ASV-516's `SoundEffectsSetting` / `FontStyleSetting`, which ASV-518 builds over them, so neither ticket waits on the other).
  - `AppSettings.create(context)` (as `ListDisplayOptionsStore.create`, `ui/design/ListDisplayOptions.kt:136-137`).
- `…/ui/shell/ShellTheme.kt` (new): `@Composable fun ShellTheme(settings: AppSettings, content)`: `StardewTheme(fontStyle = <the saved style, collected>)`. The first frame reads `currentFontStyle()` (no pixel-face flash for a saved System choice: iOS `applySavedTheme` runs at launch), then follows the flow, so a choice on More changes every bar and row at once (iOS `select` → `StardewTheme.setFontStyle`).
- `app/src/debug/java/…/ui/shell/ShellActivity.kt` (edit, `StardewTheme {` at about line 106): becomes `ShellTheme(settings) {`, `settings` built once in `onCreate` through a test seam beside `farmStoreProvider` (`settingsProvider: (Context) -> AppSettings`).
- Nothing plays a sound yet: the check-off sound is S8 (MATRIX "Checklists (S4–S5)" row: "check-off sound … (S8)"). S8's player reads `AppSettings` `muted` before it plays, as iOS `CheckSoundHook.isMuted` reads `PropertyManager.isMuted`.

## Out of scope

- The More screen and its rows (ASV-516 model, ASV-518 screen). The check-off sound itself (S8).
- The old screens (D11): neither key changes them. The old app has no sound or font setting (no `"muted"` or `"fontStyle"` string anywhere in `app/src/main` at `c3204d5b`), so nothing carries over and nothing is migrated (D10 untouched).

**Files:** new `…/settings/AppSettings.kt`, new `…/ui/shell/ShellTheme.kt`; edit `app/src/debug/java/…/ui/shell/ShellActivity.kt`; tests new `test/…/settings/AppSettingsTest.kt`, new `app/src/testDebug/java/…/ui/shell/ShellThemeTest.kt`. About 260 lines (main about 110, tests about 150).

## Acceptance criteria

- [ ] `AppSettingsTest.theSoundSettingReadsAndWritesTheMutedKey` (iOS `testTheSoundSettingReadsAndWritesTheLegacyMutedKey`): `PREFS` `muted` = true reads muted, false reads not muted, `setMuted(true)` stores the Boolean `true` under `muted`; an empty file reads not muted.
- [ ] `AppSettingsTest.aMoreSoundFlipChangesWhatTheCheckSoundWillRead` (the key half of iOS `testMoresSoundRowChangesWhatTheCheckSoundReads`): `setMuted(true)` then `isMuted.first()` is true and the stored value is `true` under the literal key `"muted"`; `setMuted(false)` reverses it.
- [ ] `AppSettingsTest.anAbsentOrUnknownSavedValueIsThePixelDefault` (iOS `testAnAbsentOrUnknownSavedValueIsThePixelDefault`): absent, `"comic-sans"` and the Int `42` under `fontStyle` all read `FontStyle.Pixel`.
- [ ] `AppSettingsTest.theSettingSavesTheChoiceUnderItsKey` (iOS `testTheSettingSavesTheChoiceAndAppliesItAtOnce`, its storage half): `setFontStyle(System)` stores `"system"` under `fontStyle`; `setFontStyle(Pixel)` stores `"pixel"`.
- [ ] `AppSettingsTest.aWriteElsewhereReachesTheFlows`: a write through a second `AppSettings` over the same file is emitted by the first one's `isMuted` and `fontStyle`.
- [ ] `ShellThemeTest.launchAppliesTheSavedFontStyle` (iOS `testLaunchAppliesTheSavedFontStyle`): with `"system"` saved, `ShellActivity`'s first frame reads `FontStyle.System` from the theme in scope (a probe composable reading `StardewTheme`'s typography).
- [ ] `ShellThemeTest.aFontChangeReachesTheWholeShellAtOnce` (iOS `testTheSettingSavesTheChoiceAndAppliesItAtOnce` apply half, and `testAFontChangeReachesEveryBarOnTheRealRoot`): in a running `ShellActivity`, `setFontStyle(System)` makes the probe read `System` without recreating the activity; `setFontStyle(Pixel)` restores `Pixel`.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 170 iOS lines: `PropertyManager.swift:52-70, 116-133`, `AppLaunchCoordinator.swift:247-256`, `MoreFeature.swift:4-28`, `ShellHostViewControllerTests.swift:317-363`, `ThemeFontStyleTests.swift:47-62, 81-112`. | Budget (about 500). |
| Keys are iOS's exact strings, `muted` (Boolean) and `fontStyle` (String `pixel` / `system`), in the `PREFS` file. | Persisted names are iOS's (LANES rule 10; D1). iOS keeps both in `UserDefaults.standard`; `PREFS` is Android's one app-wide preferences file. |
| No lock and no race test. | Both writes are blind sets of the chosen value (iOS `setMuted(!isOn)` from the switch's new state, `select(style)`), never a read-modify-write (LANES rule 2 covers read-modify-writes only). |
| The check-off-sound half of `testMoresSoundRowChangesWhatTheCheckSoundReads` (`CheckSoundHook().isMuted()`) is not ported here: S8 ports it with the sound. | No sound player exists before S8 (MATRIX Checklists row). |
| Not ported from `ThemeFontStyleTests.swift`: `:27` and `:38` (font registration: S1's ASV-003 fonts), `:65` (a UIKit bar following a text-size notification: Compose reads the font scale on every composition), `:114` (the Ask bubble: S9 assistant), `:136` (Fishing's placeholder: not More). From `Release880SaveCarryThroughTests.swift:296` (`testEveryUserDefaultsKeyIsStillReadAsBefore`): not ported, iOS's own 8.8.0 `UserDefaults` carry-through; Android's carry-over is Room v4 (D10) and the old Android app never wrote `muted`. | Each belongs to another feature or has no Android counterpart. |
| The shell theme follows the saved font through one new `ShellTheme` composable rather than inside `StardewShell.kt`. | After ASV-500 no feature ticket edits `StardewShell.kt` (routing contract); the theme wraps the shell in `ShellActivity`, which ASV-544 also edits (its first-farm step, `:132-152`), so this ticket runs after it. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
