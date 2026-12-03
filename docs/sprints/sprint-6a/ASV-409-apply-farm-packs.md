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
  - `…/calendar/CalendarEngine.kt` (its villager list, `:237`) and `…/villagers/BirthdayModels.kt` (`load`, `:79`): a pack villager's birthday shows in Birthdays and the calendar (8.2.5).
  - `…/today/TodayViewModel.kt`: reloads the day when the generation changes (no `FarmTodayDataSource.kt` edit: it already reads `guideData.villagers()` per load, `:224`).
  - `…/search/SearchViewModel.kt`: the prepared engine (`preparedEngine`, `:95`) is rebuilt when the generation changed since it was built.
- FarmCalc's catalog (ASV-415) and save import's mapping (6b) read the tables per use; their tickets note the generation if they cache.

## Out of scope

- The pack villager's avatar (ASV-410). Widgets (S8; they will read `vanillaVillagers()`). More → About attributions (S7).

**Files:** new `…/ui/shell/ContentPackApplier.kt`; `app/src/debug/…/ui/shell/ShellActivity.kt`, `…/calendar/CalendarEngine.kt`, `…/villagers/BirthdayModels.kt`, `…/today/TodayViewModel.kt`, `…/search/SearchViewModel.kt`; tests new `test/…/ui/shell/ContentPackApplierTest.kt`, additions to `test/…/calendar/CalendarEngineTest.kt`, `test/…/villagers/BirthdayModelsTest.kt` (or its existing test), `test/…/search/SearchViewModelTest.kt`. About 350 lines.

## Acceptance criteria

- [ ] `ContentPackApplierTest` (`RoomTestDb`, `GuideData(includeFixturePacks = true)`): `testFarmsWithAndWithoutThePackLoadDifferentCountsAndASwitchReloadsEachTime`, `testTurningThePackOnForTheFarmMergesItAtOnceAndADayAdvanceKeepsIt` (one `packGeneration` bump, none on Next day), `testWithFixturesHiddenThePackIsNotOfferedListedOrMerged`.
- [ ] Calendar and Birthdays: with the fixture pack on, "Pack Fixture" has a birthday on Summer 9; off, it is absent (8.2.5).
- [ ] Search: with the pack on, `pack fixture` finds the villager; after turning it off it does not, without restarting the search screen.
- [ ] Today reloads once per change of the active set (a counting fake data source).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
