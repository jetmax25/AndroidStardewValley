# ASV-565: Build the floor browser and treasure list models, with focus on one floor

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-564 (`caveguide/MinesFloorRow.kt`: the row and its builder) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesListViewModels.swift:15-127` (`MinesFloorBrowserViewModel`: `listID` `caveGuide.floors` :17, placeholder "Search floors", screen name "Floor browser"; sections by band "Earth", "Frozen", "Lava", "Bottom"; menu with the Completed section only (no sort); hide completed hides reached floors (floor ≤ deepest) except the focused one; search over the row's words; `emptyState` no matches / all done and `resolve`; `expanded`, `toggleExpanded`; `focus(floor)` :108-113 sets the focus, expands it and sets `scrollTarget`), `:136-231` (`MinesTreasureViewModel`: `listID` `caveGuide.treasure` :138, placeholder "Search treasure", screen name "Treasure"; every chest of the table, reached or not; subtitle "Floor 40 · Not reached yet"; menu with Sort (in-game / A–Z) and Completed; `toggle(floor)` writes `treasure.<floor>`; `emptyState`, `resolve`; `openItem`). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesScreenTests.swift:196` `testTheFloorBrowserHidesReachedFloorsOnlyWhenHideCompletedIsOn`, `:215` `testTheFloorBrowserSearchesAndExpandsARow`, `:228` `testTreasureListsEveryTreasureFloorAndChecksPersistPerFarm`, `:249` `testTreasureOnTheRealTableIsAllElevenChestsHideCompletedAndAToZ`, `:347` `testTheFocusedFloorIsShownEvenWhenReachedFloorsAreHidden`, and the model halves of `:418` `testTheFloorBrowserShowsTheSharedEmptyStateAndItsTapActs` and `:457` `testTreasureShowsTheSharedEmptyStateAndItsTapActs` (the rendered halves are ASV-570's).

## Scope

- `…/caveguide/FloorBrowserModel.kt` (new): the floor browser over `MinesProgress.observe()` and the device-wide display options (`ui/design/ListDisplayOptions.kt` `ListDisplayOptionsStore`: `:90` on `c3204d5b`, about `:95` once S7a-ASV-500's KDoc lands, list id `caveGuide.floors`), with `ListDisplayOptionsMenu` built with `showsSortSection = false`; `search`, `expanded`, `focus(floor)`, `scrollTarget`, `emptyState` (`ui/design/StardewList.kt:94` `ListEmptyState`) and `resolve`.
- `…/caveguide/TreasureListModel.kt` (new): the treasure list (list id `caveGuide.treasure`), `toggle(floor)` through ASV-562's `toggleTreasure` (one transaction), sort in-game / A–Z by item name, hide completed, search, empty state.
- Both take the viewed player at write time (DECISIONS A20).

## Out of scope

- The screens and the floor route (ASV-570).

**Files:** new `…/caveguide/{FloorBrowserModel,TreasureListModel}.kt`; test `test/…/caveguide/FloorBrowserAndTreasureModelTest.kt` (new). About 400 lines.

## Acceptance criteria

- [x] `FloorBrowserAndTreasureModelTest.theFloorBrowserHidesReachedFloorsOnlyWhenHideCompletedIsOn`: at deepest 37 every floor 1–120 shows; bands "Earth", "Frozen", "Lava", "Bottom"; the menu has only a "Completed" section; "Hide completed" shows 38–120 and is saved under `caveGuide.floors`; a new model reads it; "Show completed" restores 1–120.
- [x] Same test: `theFloorBrowserSearchesAndExpandsARow` ("Iron" first shows 41; 41 expands and collapses), `theFocusedFloorIsShownEvenWhenReachedFloorsAreHidden` (deepest 50, hide on: 31 hidden; `focus(31)` shows 31 only, not 30; `expanded` is {31} and `scrollTarget` 31).
- [x] Same test: `treasureListsEveryTreasureFloorAndChecksPersistPerFarm` (fixture chests every 10th floor; "Floor 30" reached, "Floor 40 · Not reached yet", name `(T)40`; toggling 10 stores `treasure.10`; farm 2 has none and "Floor 10 · Not reached yet"; farm 1 keeps 10), `treasureOnTheRealTableIsAllElevenChestsHideCompletedAndAToZ` (floors 10, 20, 40 … 120; all not reached at 0; the last is "Skull Key"; after toggling 10 and hide completed, 10 is gone; A–Z sorts by name).
- [x] Same test: `theFloorBrowserEmptyStates` (search `zzz` gives no matches, `resolve` clears the search; at 120 with hide on, all done, `resolve` saves show completed under `caveGuide.floors`) and `theTreasureEmptyStates` (the same over the chests, saved under `caveGuide.treasure`).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 400 iOS lines: `MinesListViewModels.swift` 231, five cases about 80, two empty-state model halves about 90. | Budget. |
| The two empty-state cases are split: the model half here (`theFloorBrowserEmptyStates`, `theTreasureEmptyStates`), the rendered rows and their taps in ASV-570, which names its cases after the iOS ones (`:418` `testTheFloorBrowserShowsTheSharedEmptyStateAndItsTapActs`, `:457` `testTreasureShowsTheSharedEmptyStateAndItsTapActs`). | iOS tests both through the hosted list; Android tests the model with a unit test and the row with Compose. |
| The treasure toggle is `FarmStore.toggleCompleted` (one transaction), though iOS reads, then sets. | LANES rule 2; same result. |
| Constructors follow ASV-564: `FloorBrowserModel(tables, store, farmId, displayOptions, scope, player = HOST, openItem, showMonster = null)` and `TreasureListModel(tables, store, farmId, displayOptions, scope, player = HOST, openItem)`. Keyed on `farmId` (A13): iOS's `store.switchFarm(key: 1)` + `reload()` is a second model on farm 2 in the test. Reads are the host's (`mines` is shared); the treasure toggle goes through `MinesProgress.toggleTreasure`, which asks `player.forWrite(farmId)` at write time (A20). The floor browser writes no progress; it takes `player` for its `MinesProgress` so both models share one shape. | ASV-564's pattern; A13, A20. |
| Each `state` is one `combine` (floor browser: Mines progress, menu options, `search`, focused floor; treasure: Mines progress, menu options, `search`) with `isLoaded` false until the first read (LANES rule 6). `expanded` and `scrollTarget` are separate flows, as iOS's separate `@Published` values; `scrollTarget` is a `MutableStateFlow` the screen clears. | Rule 6; iOS shape. |
| Search uses the design system's `StardewListSearch` (trimmed, case- and accent-insensitive), as ASV-241 decided for the tracker lists (`docs/sprints/sprint-4/ASV-241-tracker-list-rules.md:36`); iOS `localizedCaseInsensitiveContains` is accent-sensitive. | One search rule across Android lists. |
| A–Z sorts by `(name, floor)` with Kotlin's `String` order, as Swift's tuple `<` (no collator). | iOS `MinesListViewModels.swift:204-206`. |
| `toggle` writes past the screen (it is `suspend`; ASV-570 runs it through `launchEdit`, A13) and carries the rule-17 comment: a check-off (iOS counts the box through its wrapper). | LANES rule 17. |
| Three Android-only cases: `aCollectedChestDropsFromItsFloorsRow` (a collected chest leaves its floor's row, via `MinesPlanner.detail`), `neitherListIsLoadedUntilTheFirstReadAnswers` (rule 6, on a `StandardTestDispatcher` held back), `theListIdsAndWordsAreIoss` (pins `caveGuide.floors`, `caveGuide.treasure`, placeholders, screen names and `treasure.10` as literals). The iOS `:347` case also asserts `expanded == {31}` and `scrollTarget == 31` (iOS's `:326` `makeFloor` case's model half). | Ticket brief; persisted names pinned as literals. |

## Close-out

- **Done.** `caveguide/FloorBrowserModel.kt`: `FloorBrowserState` (`isLoaded`, `sections`, `emptyState`, `search`, `focusFloor`, `options`, `shownFloors`) and `FloorBrowserModel` (`Section`, `search`, `menu` with `showsSortSection = false`, `expanded`, `scrollTarget`, `state`, `resolve`, `focus`, `isExpanded`, `toggleExpanded`, `openItem`, `showMonster`, `perform`, `monstersOpen`; `LIST_ID` `caveGuide.floors`, `PLACEHOLDER` "Search floors", `SCREEN_NAME` "Floor browser"). `caveguide/TreasureListModel.kt`: `TreasureListState` and `TreasureListModel` (`Row` with `subtitle` "Floor 40 · Not reached yet", `search`, `menu` Sort + Completed, `state`, `resolve`, `toggle(floor)`, `openItem`; `LIST_ID` `caveGuide.treasure`, `PLACEHOLDER` "Search treasure", `SCREEN_NAME` "Treasure", `NOT_REACHED`, `floorTitle`).
- **Tests added.** `FloorBrowserAndTreasureModelTest` (11): the seven iOS names in the acceptance boxes (`:196`, `:215`, `:228`, `:249`, `:347`, and the model halves of `:418` / `:457`), `aCollectedChestDropsFromItsFloorsRow`, `neitherListIsLoadedUntilTheFirstReadAnswers`, `theListIdsAndWordsAreIoss`, `treasureAtTheDeepestFloorIsReachedAndSearchesByFloor` (review of #360; the review also added the "Normal Frozen" search and the focused floor under search `zzz`).
- **Evidence.** Targeted `testDebugUnitTest --tests '*FloorBrowserAndTreasureModelTest'`: 10 tests, 0 failures. Validate: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL, 427 classes, 4200 tests, 0 failures. Python: `Reference data ok`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- **Mutations** (each applied alone, the named test run, file restored; 15 of 15 killed):

  | # | Mutation | Killed by (message) |
  |---|---|---|
  | M1 | the focused floor is not exempt from hide completed | `theFocusedFloorIsShownEvenWhenReachedFloorsAreHidden` ("the focused floor is hidden") |
  | M2 | `showsSortSection = true` | `theFloorBrowserHidesReachedFloorsOnlyWhenHideCompletedIsOn` ("floors offer no A–Z") |
  | M3 | item names left out of the search | `theFloorBrowserSearchesAndExpandsARow` (no floor shown) |
  | M4 | No matches' way out does nothing (floor browser) | `theFloorBrowserEmptyStates` ("the no-matches way out did not clear the search") |
  | M5 | treasure `toggle` writes nothing | `treasureListsEveryTreasureFloorAndChecksPersistPerFarm` ("the box did not write the store") |
  | M6 | every chest reads reached | `treasureListsEveryTreasureFloorAndChecksPersistPerFarm` ("Floor 40 · Not reached yet") |
  | M7 | A–Z ignored | `treasureOnTheRealTableIsAllElevenChestsHideCompletedAndAToZ` |
  | M8 | All done's way out does nothing (treasure) | `theTreasureEmptyStates` (12 rows expected, 0) |
  | M9 | floor browser loaded before the first read | `neitherListIsLoadedUntilTheFirstReadAnswers` |
  | M10 | `focus` does not expand | `theFocusedFloorIsShownEvenWhenReachedFloorsAreHidden` (`expanded` {31}) |
  | M11 | the floor browser ignores collected chests | `aCollectedChestDropsFromItsFloorsRow` ("a collected chest still shows") |
  | MA (review) | treasure reached is `<` deepest, not `<=` | `treasureAtTheDeepestFloorIsReachedAndSearchesByFloor` |
  | MB (review) | treasure search ignores "Floor <n>" | `treasureAtTheDeepestFloorIsReachedAndSearchesByFloor` |
  | MC (review) | monster names left out of the floor search | `theFloorBrowserSearchesAndExpandsARow` |
  | MD (review) | the focused floor skips the search | `theFocusedFloorIsShownEvenWhenReachedFloorsAreHidden` |

- **A19.** The merge-base diff lists the ticket's three Files and this ticket file only.

### Notes for dependent tickets

- **ASV-570 (screens, floor route):** build each model on `rememberKeyedScope(farmId, …)` (A14; `state` uses `SharingStarted.Eagerly`); pass `displayOptions` (the app's `ListDisplayOptionsStore`), `player = ChecklistPlayer(coop)`, `openItem`, and for the floor browser `showMonster = { deps(tab).push(MonstersRoutes.monster(tab, it)) }` (the route alone navigates nowhere). The floor route calls `focus(floor)` once after building the model; scroll to `scrollTarget` and set it to null only once `state.isLoaded` and the target is in `state.shownFloors` (before that the row is not drawn). Call `model.menu.reload()` each time the screen comes back (iOS `CaveGuideFeature.swift:340-344`; Android `ui/calendar/FestivalsListScreen.kt:154`, `ui/buildings/BuildingsListScreen.kt:81`), so a choice saved by another copy of the list is not overwritten. Draw the header alone while `!state.isLoaded`. The empty row goes through `StardewListScreen(emptyState = state.emptyState, onEmptyState = { onSearchChange(""); model.resolve(it) })`, as `ui/calendar/FestivalsListScreen.kt:120-124` (the screen's `rememberSaveable` search is cleared too, not only `model.search`). Run `TreasureListModel.toggle` through `launchEdit`. Expanded rows: `model.expanded` (collect it), `toggleExpanded(floor)`. Bind `search` to the field (A13: `rememberSaveable` on the screen, pushed into `model.search`). The rendered halves of iOS `:418` / `:457` (taps on the empty rows) are ASV-570's.
- **ASV-569 (fixtures):** `FloorBrowserAndTreasureModelTest` copies `REAL`, `NAMES`, `MONSTERS` and `fixtureTables` from `MinesHomeModelTest` (private there; A19 kept that file out of this diff). ASV-569 should move them into the test `caveguide/MinesFixtures.kt` and have both tests use the one copy.
