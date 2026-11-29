# ASV-126: Build Today's view model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-120, ASV-121, ASV-123, ASV-124, ASV-161 (S3) |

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

- [ ] `TodayViewModelTest` ports iOS `TodayViewModelTests.swift` cases 109-283 that are not UIKit-specific, by name, including: Alex's birthday then Next day clears him and reads "Summer 14, Year 1 · Sunday"; Spring 28 → "Summer 1, Year 1 · Monday"; Winter 28 Year 2 → "Spring 1, Year 3 · Monday"; forage in summer is exactly Cactus Fruit, Cave Carrot, Coconut, Grape, Maple Syrup, Oak Resin, Pine Tar, Red Mushroom, Spice Berry, Sweet Pea; Wild Horseradish is `(O)16` in spring and absent in summer.
- [ ] Counts per season (crops, fish, forage) on day 1: spring 17, 51, 12; summer 21, 56, 10; fall 19, 56, 13; winter 3, 61, 11 (iOS `testCountsMatchTheTablesInEverySeason`).
- [ ] Slider: stored 1347 reads 1340; nothing stored reads 900; a move stores the snapped time; a stale load (farm switched mid-load) is dropped.
- [ ] `timeText`: 900 "9:00 AM", 1830 "6:30 PM", 2400 "12:00 AM", 2600 "2:00 AM".
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
