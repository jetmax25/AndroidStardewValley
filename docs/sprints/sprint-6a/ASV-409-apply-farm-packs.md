# ASV-409: Apply the current farm's packs, and let the calendar, birthdays, Today and search follow them (BACKLOG 8.2.5)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-405 (`ShellActivity.kt`), ASV-408 |

**Parity row:** `docs/parity/MATRIX.md` → Content packs toggle
**Backlog:** `docs/sprints/BACKLOG.md` 8.2.5 (content-pack birthdays in the calendar; deleted from the backlog by the sprint-6 plan).
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellContentPacks.swift:23-35` (apply at launch and on every `.farmChanged`; a day advance changes nothing; when the set changed, drop the snapshots), `AppShellCoordinator.swift:1808-1816` (`dropContentSnapshots`: Today's facts and calendar engine, the FarmCalc catalog, save import's caches), `:2125-2127` (the search index rebuilds on `packGeneration`); `Packages/CalendarFeature/Sources/CalendarFeature/CalendarEngine.swift:48, 105-106` and `Packages/BirthdaysFeature/Sources/BirthdaysFeature/BirthdaysViewModel.swift:58` (both read the loader's villagers, so a pack villager's birthday shows; the fixture's "Pack Fixture" is Summer 9); tests `AppShellTests/ContentPackWiringTests.swift:70-161`.

## Scope

- New `…/ui/shell/ContentPackApplier.kt`: collects `FarmStore.currentFarm()` mapped to `(id, context.enabledPacks)` with `distinctUntilChanged` (so a day advance does nothing) and calls `GuideData.setActivePacks`; started once by `app/src/debug/…/ui/shell/ShellActivity.kt` (after ASV-405) before the shell's first frame, so the first read already has the farm's packs.
- Readers that keep a snapshot re-read on `GuideData.packGeneration`:
  - `…/villagers/BirthdayModels.kt` (`load`, about `:79`): a pack villager's birthday shows in Birthdays (8.2.5).
  - The calendar needs **no edit**: `CalendarEngine` is immutable and built only by `CalendarEngine.from(guideData)` (`CalendarEngine.kt` about `:234`), whose one caller, `FarmTodayDataSource` (about `:81`), is built fresh for each Today load (`TodayRoute.kt` `loadTodayDay`, about `:159-162`); so once `guideData.villagers()` is merged, the next engine has the pack villager's birthday. A test pins it (below).
  - `…/today/TodayViewModel.kt`: reloads the day when the generation changes (no `FarmTodayDataSource.kt` edit: it already reads `guideData.villagers()` per load, `:224`).
  - `…/search/SearchViewModel.kt`: the prepared engine (`preparedEngine`, `:95`) is rebuilt when the generation changed since it was built.
- FarmCalc's catalog (ASV-415) reads the tables per use. Sprint 6b's save-import mapping caches per `GuideData`: **its cache must key on `packGeneration`** (iOS `dropContentSnapshots` drops save import's caches, `AppShellCoordinator.swift:1808-1816`); the 6b mapping ticket owns that, this ticket only exposes the generation.

## Out of scope

- The pack villager's avatar (ASV-410). Widgets (S8; they will read `vanillaVillagers()`). More → About attributions (S7).

**Files:** new `…/ui/shell/ContentPackApplier.kt`; `app/src/debug/…/ui/shell/ShellActivity.kt`, `…/villagers/BirthdayModels.kt`, `…/today/TodayViewModel.kt`, `…/search/SearchViewModel.kt`; tests new `test/…/ui/shell/ContentPackApplierTest.kt`, additions to `test/…/calendar/CalendarEngineTest.kt`, `test/…/villagers/BirthdayModelsTest.kt` (or its existing test), `test/…/search/SearchViewModelTest.kt`. About 350 lines.

## Acceptance criteria

- [x] `ContentPackApplierTest` (`RoomTestDb`, `GuideData(includeFixturePacks = true)`): `testFarmsWithAndWithoutThePackLoadDifferentCountsAndASwitchReloadsEachTime`, `testTurningThePackOnForTheFarmMergesItAtOnceAndADayAdvanceKeepsIt` (one `packGeneration` bump, none on Next day), `testWithFixturesHiddenThePackIsNotOfferedListedOrMerged`.
- [x] `CalendarEngineTest.aPackVillagersBirthdayShowsWhileItsPackIsOn` (no engine edit: `CalendarEngine.from` over a `GuideData` with the fixture pack on has "Pack Fixture" on Summer 9; off, absent) and `BirthdayModelsTest.aPackVillagersBirthdayFollowsThePackGeneration` (8.2.5).
- [x] `SearchViewModelTest.thePreparedIndexRebuildsOnAPackGeneration`: with the pack on, `pack fixture` finds the villager; after turning it off it does not, without restarting the search screen.
- [x] `TodayViewModelTest.todayReloadsOncePerChangeOfTheActiveSet` (a counting fake loader; none on Next day).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| No `CalendarEngine.kt` edit (review of #204). | The engine is rebuilt per Today load from `guideData`, so merged villagers reach it without a cache to drop; the test proves it. |
| The applier applies once inside the shell's first-frame step (`ShellActivity.firstFarmName`, the same IO step as the farm name, bounded by its 1 s wait), then follows `packSets(currentFarm())` on `Dispatchers.IO` in `lifecycleScope`. | "Before the first frame" without a second blocking wait; past the bound the follower applies and every reader reloads on the generation. |
| Birthdays follows the generation through a new `BirthdaysModel.follow(guideData)` flow, collected by `ui/villagers/BirthdaysScreen.kt` (one `produceState` line). **Edit outside the Files line.** | `load` is one-shot and the screen's `produceState` ran it once, so a pack change while Birthdays sits on a back stack would not show. `ui/villagers/**` is next edited by ASV-410, which depends on this ticket. |
| Search's generation is wired by a new `SearchViewModel(providers, guideData, dispatcher)` constructor, used by `SearchProviders.viewModel` and the old `SearchViewModel(guideData)`. **Edit outside the Files line:** `search/providers/SearchProviders.kt`. | LANES gives PK "`search/` index rebuild (`SearchViewModel.kt` or the engine holder)"; `SearchProviders.viewModel` is where the app builds the model. The index already rebuilt on `indexVersion`; nothing passed the generation. |
| `GuideData.mergedView` returns null before taking `mergeLock` while no pack is active. **Edit outside the Files line:** `guidedata/GuideData.kt` (ASV-408's, merged). | Optional note 3 of the ASV-408 review: a vanilla reader no longer waits behind a build of an older generation. Three lines. |
| No `FarmTodayDataSource.kt` edit for the FarmCalc catalog cache (ASV-418's `builtCatalog`). | `FarmTodayDataSource` is built per Today load (`loadTodayDay`, `TodayRoute.kt`), so its `builtCatalog` and `builtEngine` live one load; Today reloads on every generation, which is iOS's `dropContentSnapshots` for both. The Scope's "FarmCalc reads the tables per use" is stale (ASV-418 caches per data source); the conclusion holds. |
| iOS's search-entity assertion (from ASV-408) is in `SearchViewModelTest.thePreparedIndexRebuildsOnAPackGeneration`. | ASV-408's Decisions moved it here. |

## Close-out

- `ContentPackApplier` (new, `ui/shell/`): `applyCurrent()` and `start(scope)` over `packSets` (`(id, enabledPacks)`, `distinctUntilChanged`); `ShellActivity` builds it over the app's `GuideData` and `FarmStore`.
- Readers on `packGeneration`: Today (`TodayViewModel` reloads the day and drops its season lists), Birthdays (`BirthdaysModel.follow`), search (index version). Calendar and FarmCalc catalog: per Today load, so the reload is their drop.
- Tests: `ContentPackApplierTest` (3), `CalendarEngineTest.aPackVillagersBirthdayShowsWhileItsPackIsOn`, `BirthdayModelsTest.aPackVillagersBirthdayFollowsThePackGeneration`, `SearchViewModelTest.thePreparedIndexRebuildsOnAPackGeneration` (with iOS's search-entity assertion), `TodayViewModelTest.todayReloadsOncePerChangeOfTheActiveSet`.
- No lock or read-modify-write is added (the applier only calls `setActivePacks`, which decides under `GuideData`'s own lock), so LANES rule 2 has no race test to add.
- Follow-up: FarmCalc's catalog still reads the plain `Items` table (`FarmCalcCatalog.load`'s `items` seam); iOS reads `allItems`, the merged list. The fixture pack adds no item, so nothing shows today; a pack with items would have no FarmCalc price.

