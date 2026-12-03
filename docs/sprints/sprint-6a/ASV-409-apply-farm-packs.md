# ASV-409: Apply the current farm's packs, and let the calendar, birthdays, Today and search follow them (BACKLOG 8.2.5)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-405 (`ShellActivity.kt`), ASV-408 |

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

- [ ] `ContentPackApplierTest` (`RoomTestDb`, `GuideData(includeFixturePacks = true)`): `testFarmsWithAndWithoutThePackLoadDifferentCountsAndASwitchReloadsEachTime`, `testTurningThePackOnForTheFarmMergesItAtOnceAndADayAdvanceKeepsIt` (one `packGeneration` bump, none on Next day), `testWithFixturesHiddenThePackIsNotOfferedListedOrMerged`.
- [ ] `CalendarEngineTest.aPackVillagersBirthdayShowsWhileItsPackIsOn` (no engine edit: `CalendarEngine.from` over a `GuideData` with the fixture pack on has "Pack Fixture" on Summer 9; off, absent) and `BirthdayModelsTest.aPackVillagersBirthdayFollowsThePackGeneration` (8.2.5).
- [ ] `SearchViewModelTest.thePreparedIndexRebuildsOnAPackGeneration`: with the pack on, `pack fixture` finds the villager; after turning it off it does not, without restarting the search screen.
- [ ] `TodayViewModelTest.todayReloadsOncePerChangeOfTheActiveSet` (a counting fake loader; none on Next day).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| No `CalendarEngine.kt` edit (review of #204). | The engine is rebuilt per Today load from `guideData`, so merged villagers reach it without a cache to drop; the test proves it. |

## Close-out

(Implementer fills.)
