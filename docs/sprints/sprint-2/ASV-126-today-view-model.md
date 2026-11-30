# ASV-126: Build Today's view model

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-120, ASV-121, ASV-123, ASV-124, ASV-161 (S3) |

**Parity row:** `docs/parity/MATRIX.md` → Today
**iOS reference (at `034ccf35`):** `Packages/TodayFeature/Sources/TodayFeature/TodayViewModel.swift:8-220`; `TodayFeature.swift:9-131` (dependencies; reload on appear); `TodayView.swift:177-248` (`TodayText`); tests `Packages/TodayFeature/Tests/TodayFeatureTests/TodayViewModelTests.swift`.

## Scope

- `today/TodayViewModel.kt` (new, `ViewModel` + `StateFlow<TodayUiState>`), port of `TodayViewModel`:
  - farm display name (`farm/FarmDisplayName.kt`), date text `"Summer 12, Year 2 · Friday"` (weekday from S3's rule via `FarmContext`);
  - crop count (Crops whose seasons contain the day's season), fish count (Fish rows available that season), forage list (items with a `forage` source available that season, A–Z) with each row's box from ASV-123 `forageRecord` (null = no box);
  - `isForageExpanded` (starts collapsed, kept across days);
  - the day load: a `loadDay: suspend (FarmDate) -> TodayDay` dependency, a generation counter that drops a stale load, the cards kept while the same day reloads, `isLoading`;
  - slider time in `SharedPreferences` key `today.sliderTime`, default 900, snapped with `gameTime`; a move re-reads the loaded day, never the stores;
  - actions: `nextDay()` (ASV-121 `advanceDay`; the repaint comes from the farm flow, as iOS's notification path), `toggleForage`, `toggleTodo`, `toggleGoalItem`, `setSliderTime`, and open callbacks (villager, crops, fishing, item, festival, schedule, todo row: linked item else to-do);
  - reload on every farm-flow emission (date edit, switch, rename) and on screen resume.
- `today/TodayStrings.kt`: every `TodayText` and view-model string, English constants (S9 moves them, D9).

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/today/{TodayViewModel,TodayStrings}.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/today/TodayViewModelTest.kt`.

## Out of scope

- Composables (ASV-134, ASV-135). The real `loadDay` binding (ASV-136).

## Acceptance criteria

- [x] `TodayViewModelTest` ports iOS `TodayViewModelTests.swift` cases 109-283 that are not UIKit-specific, by name, including: Alex's birthday then Next day clears him and reads "Summer 14, Year 1 · Sunday"; Spring 28 → "Summer 1, Year 1 · Monday"; Winter 28 Year 2 → "Spring 1, Year 3 · Monday"; forage in summer is exactly Cactus Fruit, Cave Carrot, Coconut, Grape, Maple Syrup, Oak Resin, Pine Tar, Red Mushroom, Spice Berry, Sweet Pea; Wild Horseradish is `(O)16` in spring and absent in summer.
- [x] Counts per season (crops, fish, forage) on day 1: spring 17, 51, 12; summer 21, 56, 10; fall 19, 56, 13; winter 3, 61, 11 (iOS `testCountsMatchTheTablesInEverySeason`).
- [x] Slider: stored 1347 reads 1340; nothing stored reads 900; a move stores the snapped time; a stale load (farm switched mid-load) is dropped.
- [x] `timeText`: 900 "9:00 AM", 1830 "6:30 PM", 2400 "12:00 AM", 2600 "2:00 AM".
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `TodayText.swift` ported into `TodayStrings.kt` with the view model's strings (loading, weekdays, date line, `timeText`) and the screen's plain labels (Next day, Birthdays today, In season now, Crops, Fish, Forage, caption, Expanded/Collapsed, Time, Today). The `title(GOALS) == "Goal: today"` assertion ASV-124 left out is in `theSectionsSayWhatTheyAre`. | Extra scope from earlier reviews; one strings file means ASV-134/135 add none, and S9 moves one file (D9). Plurals follow the iOS catalog's English variations ("1 bundle item", "1 day left"). |
| Next day ignores a second call while one runs; `TodayUiState.isAdvancing` is true meanwhile, for the screen to disable the button. The flag clears when `advanceDay` returns or fails. | PR #53 review: two overlapping `advanceDay` calls read the same day and lose one. Test `aSecondNextDayWhileOneRunsIsIgnored` (the fake reads before it suspends, as `FarmStore.advanceDay` does). |
| Every farm-flow emission reloads, with no `distinctUntilChanged` on date or season; a switch to a farm on the same day re-reads name, forage boxes and the day. | PR #61 review lesson. Test `aFarmSwitchOnTheSameDayReadsTheNewFarm`. |
| "Keep the cards while the same day reloads" keys on farm id **and** date (iOS keys on date only). | Otherwise a switch to another farm on the same date shows the old farm's cards until the load lands. Test `aLoadForAFarmSwitchedAwayMidLoadIsDropped`. |
| Failures never crash: a table read that throws shows zero counts and no forage with `inSeasonFailed`; a `loadDay` that throws stops loading with `dayFailed` (same-day cards kept); a failing farm flow sets both; a failing Next day or box write is swallowed and the re-read shows what was stored. `CancellationException` is always rethrown. Adds one Android-only string, `TodayStrings.LOAD_FAILED`. | Extra scope. iOS reads cannot throw, so it has no copy for this; the flags let the screen say so instead of showing a misleading "No birthdays today.". Tests check the default uncaught-exception handler saw nothing. |
| Dependencies are a `TodayDependencies` class (iOS `TodayFeatureDependencies`): `farm: Flow<StoredFarm?>`, `guideData`, `advanceDay(farmId)`, `loadDay`, `sliderPreferences`, `forageCheckOff(farm, itemId)`, to-do/goal writes and the open callbacks. No app wiring here. | ASV-136 binds the real ones (`FarmStore.currentFarm()`, `FarmStore.advanceDay`, ASV-125, ASV-123 `forageRecord`/`toggle`). |
| No farm (null emission) reads as a new farm's day ("Unnamed Farm", Spring 1); Next day does nothing. | iOS always has a context; this is the nearest equivalent. |
| iOS `testAppearingReadsARename` is ported as a flow rename plus `reload()` (the resume hook) reading the day again; the bar-title, tracking-screen, window-repaint and caption-height cases are not ported. | Room re-emits a renamed farm, unlike iOS; the skipped cases test UIKit hosting, which ASV-134/135 own. |
| Tests run under Robolectric with `Dispatchers.Main` = `UnconfinedTestDispatcher` and the shipped tables on an unconfined `GuideData`. | `SharedPreferences` needs an Android context; the rest is synchronous so `waitForLoad()` is the only wait. |

## Close-out

- `today/TodayViewModel.kt`: `TodayViewModel`, `TodayUiState`, `TodayDependencies`, `TodayForageRow`, `TodayCheckOff`.
- `today/TodayStrings.kt`: every `TodayText`, view-model and screen-label string.
- `TodayViewModelTest`: 39 cases: the 14 non-UIKit `TodayViewModelTests` cases and 15 view-model `TodayScreenTests` cases by name, plus same-day reload, farm switch mid-load, Next day double tap, same-day farm switch re-read and six failure cases. A mutation run (guard, catch and generation check removed) failed 4 of them.
- Validate command green locally (`BUILD SUCCESSFUL`, reference data ok, guidedata check ok, v4 id map up to date).
