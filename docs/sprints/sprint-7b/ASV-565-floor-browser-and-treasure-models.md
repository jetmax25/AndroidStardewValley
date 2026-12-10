# ASV-565: Build the floor browser and treasure list models, with focus on one floor

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-564 (`caveguide/MinesFloorRow.kt`: the row and its builder) |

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

- [ ] `FloorBrowserAndTreasureModelTest.theFloorBrowserHidesReachedFloorsOnlyWhenHideCompletedIsOn`: at deepest 37 every floor 1–120 shows; bands "Earth", "Frozen", "Lava", "Bottom"; the menu has only a "Completed" section; "Hide completed" shows 38–120 and is saved under `caveGuide.floors`; a new model reads it; "Show completed" restores 1–120.
- [ ] Same test: `theFloorBrowserSearchesAndExpandsARow` ("Iron" first shows 41; 41 expands and collapses), `theFocusedFloorIsShownEvenWhenReachedFloorsAreHidden` (deepest 50, hide on: 31 hidden; `focus(31)` shows 31 only, not 30; `expanded` is {31} and `scrollTarget` 31).
- [ ] Same test: `treasureListsEveryTreasureFloorAndChecksPersistPerFarm` (fixture chests every 10th floor; "Floor 30" reached, "Floor 40 · Not reached yet", name `(T)40`; toggling 10 stores `treasure.10`; farm 2 has none and "Floor 10 · Not reached yet"; farm 1 keeps 10), `treasureOnTheRealTableIsAllElevenChestsHideCompletedAndAToZ` (floors 10, 20, 40 … 120; all not reached at 0; the last is "Skull Key"; after toggling 10 and hide completed, 10 is gone; A–Z sorts by name).
- [ ] Same test: `theFloorBrowserEmptyStates` (search `zzz` gives no matches, `resolve` clears the search; at 120 with hide on, all done, `resolve` saves show completed under `caveGuide.floors`) and `theTreasureEmptyStates` (the same over the chests, saved under `caveGuide.treasure`).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 400 iOS lines: `MinesListViewModels.swift` 231, five cases about 80, two empty-state model halves about 90. | Budget. |
| The two empty-state cases are split: the model half here, the rendered rows and their taps in ASV-570, both named after the iOS case. | iOS tests both through the hosted list; Android tests the model with a unit test and the row with Compose. |
| The treasure toggle is `FarmStore.toggleCompleted` (one transaction), though iOS reads, then sets. | LANES rule 2; same result. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
