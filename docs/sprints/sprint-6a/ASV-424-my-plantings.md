# ASV-424: Port and build My plantings

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-423 (`CropsRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Crops (my plantings)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/PlantingsViewModel.swift:8-170` (list id `crops.plantings` :42, placeholder "Search plantings", screen "My plantings" :44; sorts "Next harvest" (stored as in-game) / A–Z; hide-completed is the default; row "Crop ×N"; statuses :125-140 "Ready today", "Ready in N days", "Ready to harvest", "Next regrow: X (in N days)", "Season over", "Harvested"; the Harvested box only on a one-shot crop :17, :37; `toggleHarvested` :146, a check-off; `remove` :152 "Remove planting"; a row opens its crop item; empty text "No plantings yet. Add one from a crop's harvest calculator."), `PlantingsView.swift:7-110` (`StardewListScreen` with a context-menu remove; bar = screen name + farm line); tests `CropsPlanningTests.swift` (`testReadyTodayArrivesWithTheFarmsDate`, `testARegrowingPlantingShowsItsNextRegrowAndAnOutdoorOneEndsWithItsSeason`, `testAHarvestedOneShotIsHiddenByHideCompleted`, `testTheListsPlantingsRowPushesMyPlantingsWithTheFarmLine`, `testAPlantingRowIsOneElementWithItsActions`).

## Scope

- `…/crops/PlantingsModel.kt`: rows from `PlantingsStore` (ASV-418) and `PlantingHarvests`, the statuses and sorts above over `ListDisplayOptionsStore` id `crops.plantings` (in the id record since ASV-400), search, hide-completed; `toggleHarvested` and `remove` through the store (its lock).
- `ui/crops/PlantingsScreen.kt`: `StardewTrackerList` (`ui/design/StardewTrackerList.kt`) with a box only on one-shot rows, "Remove planting" as a long-press menu item and a custom accessibility action, a row tap opening the crop's item page on the same tab. Header-only while loading (LANES rule 6). Bar "My plantings" + `rememberShellFarmName()`.
- `ui/crops/CropsRoutes.kt`: `crops/plantings` renders it on every tab (pushed from the Crops list and the calculator).

## Out of scope

- Editing a planting (iOS has none). The co-op switcher (sprint 6b ASV-481).

**Files:** new `…/crops/PlantingsModel.kt`, `ui/crops/PlantingsScreen.kt`, `ui/crops/CropsRoutes.kt`; tests `test/…/crops/PlantingsModelTest.kt`, `test/…/ui/crops/{PlantingsScreenTest,PlantingsScreenshotTest}.kt`, goldens `plantings_{light,dark}.png`, `plantings_empty_light.png`. About 500 lines.

## Acceptance criteria

- [x] `PlantingsModelTest` ports `testReadyTodayArrivesWithTheFarmsDate`, `testARegrowingPlantingShowsItsNextRegrowAndAnOutdoorOneEndsWithItsSeason`, `testAHarvestedOneShotIsHiddenByHideCompleted`; each status string once; the list id is `crops.plantings`.
- [x] `PlantingsScreenTest` (`RoomTestDb`): ports `testTheListsPlantingsRowPushesMyPlantingsWithTheFarmLine` and `testAPlantingRowIsOneElementWithItsActions`; ticking Harvested writes the completed slot and removing deletes the index entry; a row opens `…/item/(O)…` on the same tab.
- [x] Goldens `plantings_light`, `plantings_dark`, `plantings_empty_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Remove is not confirmed, as iOS. | D1 (README decision 7's rule for deletes). |
| **Orchestrator note 1 (edit outside the ticket):** new `PlantingsStore.toggleHarvested(farmId, id, allow)` in `…/crops/PlantingsStore.kt`. Under the store's per-farm lock (`lockFor`) it reads the domain fresh, checks the planting is still listed and passes `allow` (the model passes "one-shot crop"), then writes `!completed` with `setCompleted`. It returns the new flag, or null when nothing was written. `PlantingsModel.toggleHarvested` calls it with the farm read when the write runs. | `PlantingsStore` offered only `setHarvested(value)`. A value worked out by the screen would come from drawn state. `FarmStore.toggleCompleted` flips inside its own Room transaction, but it cannot also check that the planting is still listed. With it, the per-farm lock would guard nothing a test could show. The fresh read and the flip under `lockFor` match `add` and `remove`. Proof: `PlantingsModelTest.twoTogglesOnTwoThreadsEndWhereTheyBegan` uses its own database, a store on `Dispatchers.IO`, a two-thread pool and a query-callback gate that is armed after setup. With the lock replaced by `run {}`, it failed (`AssertionError` at "two toggles end where they began": both writers read "not harvested" and both wrote "harvested"). The code was restored. |
| **Orchestrator note 2:** a loaded list with nothing to show never draws its header alone. With no planting on the farm (or no farm), it shows "No plantings yet. Add one from a crop's harvest calculator." (`PlantingsState.hasNone`). When the filters hide every planting, it shows the shared empty-state row: "All done" with Harvested hidden, or "Nothing matches" for a search. | iOS `PlantingsRows`: the empty state, else `hasNone`'s centred row. Tests: `aLoadedEmptyListDrawsItsEmptyRow` and `testAPlantingRowIsOneElementWithItsActions` (All done → Harvested → none yet). Golden: `plantings_empty_light`. |
| The list is `StardewListScreen` with the model's own rows, not `StardewTrackerList` (the ticket's Scope). | iOS `PlantingsView` draws `StardewListScreen`, not the tracker list. `StardewTrackerList` has no row sprite, no per-row remove action and no "none yet" line. Its `TrackerListRules` sort by title and return no empty state for an empty list (orchestrator note 2). The model ports iOS `reload()`: next harvest, then crop name; or A–Z by crop name, then id. |
| **Orchestrator note 3:** "Remove planting" is offered three ways: the long-press menu, a leftward swipe that shows a "Remove planting" button beside the row, and the row's custom accessibility action. None asks for confirmation. | iOS `PlantingRowView` has `.contextMenu` and `.accessibilityAction(named: "Remove planting")`, and no confirmation. The swipe follows ASV-428's Notes rows (orchestrator's instruction); iOS's plantings row has no swipe. The gesture code copies the Notes `NotesDeletable` with this list's words. It reuses Notes' `NotesPopupMenu` (module-internal, unedited). Tests: `aLongPressRemovesThePlanting`, `aSwipeShowsRemove`, `testAPlantingRowIsOneElementWithItsActions`. |
| **Orchestrator note 4:** the bar ("My plantings" and the shell's farm line) is drawn from the first frame. Only the list waits for the tables. | `theFirstFrame_hasThePagesOwnTitle` holds the clock (ASV-413 / ASV-421 / ASV-423 pattern). |
| **Orchestrator note 5:** in every test that writes, the test waits for the write's stored end state. Each `runBlocking` is wrapped in `withTimeout`. Each test's `@After` waits for every farm's plantings lock to be free. | UI tests poll `Mutex.isLocked` on the main looper (`compose.waitUntil`). A write's coroutine resumes on the main thread to release the lock, so a blocking `withLock {}` on the test thread deadlocked; a first draft of `twoQuickTicksEndWhereTheyBegan` showed this. The model test blocks with `withLock {}` under `withTimeout`, because its writers never use the main thread. |
| **Orchestrator note 6:** a quick second tap reads the first tap's write. | The box goes through `PlantingsModel.toggleHarvested` → `PlantingsStore.toggleHarvested`, which reads under the lock and never uses the drawn row. `twoQuickTicksEndWhereTheyBegan` fires "Mark done" twice before a redraw. It waits for the two counted writes (a counting `FarmStore` clock), then for the lock, and the flag ends where it began. `toggleHarvestedOnlyTicksALiveOneShotPlanting` makes two calls in a row with no redraw; they return `true`, then `false`. |
| The model takes no `playerId`. | `plantings` is a shared domain (persisted names table). LANES rule 12 covers per-player domains. |
| The model's source keys on `currentFarm().map { it?.id }.distinctUntilChanged()`. The date comes from the same farm flow, filtered on that id, so one farm's plantings never draw with another farm's day. Writes read the current farm when they run. | LANES rule 3, A14. The page holds the model in a `ViewModel` in its own back-stack entry (`rememberPlantingsSource`, A18), like the Crops list. |
| The row's tap opens the crop's item page (`deps.openItem`, `…/item/(O)190` on the same tab). Long-press and swipe never open it. | iOS `open(_:)` → `openItemScreen`. `aRowOpensTheCropsItemPageOnTheSameTab` asserts `tab/Today/item/(O)190`. |
| My plantings' words are in `PlantingsText` (in `PlantingsModel.kt`), not `CropsText`. The regrow date uses `CropsText.date`. | `CropsText.kt` is not on this ticket's Files line. |
| No Report button. | Only the crop page is a `ReportableScreen` (LANES rule 7). |

## Close-out

Done. New files:

- `…/crops/PlantingsModel.kt`: `PlantingsModel`, `PlantingsState`, `PlantingRow`, `PlantingsText`.
- `…/ui/crops/PlantingsScreen.kt`: the screen, the row, the remove gestures, `PlantingsHolder` and `PlantingsMetric`.

`…/ui/crops/CropsRoutes.kt` now renders the screen on `crops/plantings` on every tab. The edit outside the ticket is `…/crops/PlantingsStore.kt` (`toggleHarvested`; see Decisions).

New goldens (exact, no threshold, `w410dp-h900dp-xhdpi`; 48 dp sprites = 96 px):

- `plantings_light`, `plantings_dark`: Spring 12 with Cauliflower ×12, Green Bean ×6 and Parsnip ×3.
- `plantings_empty_light`.

Tests:

- `PlantingsModelTest`: 9/9.
  - The three iOS ports.
  - Every status string once.
  - The list id and words.
  - Sorts and search.
  - An unknown crop, and no farm.
  - The toggle's guards.
  - The two-thread race. It failed without the lock (see Decisions).
- `PlantingsScreenTest`: 10/10 (`RoomTestDb`).
  - The two iOS ports.
  - The planting row's half of `testTheChipsAndThePlantingRowOpenTheirItems`.
  - The row opens `tab/Today/item/(O)190`.
  - A regrowing row has no box.
  - Long-press remove.
  - Swipe remove.
  - The empty row.
  - Two quick ticks.
  - The first frame.
  - UI waits use only the plural `fetchSemanticsNodes()`.
- `PlantingsScreenshotTest`: 3/3.

Checks: `crops.*` and `ui.crops.*` (16 suites), `verifyRoborazziDebug` and `lintDebug` pass with a 4 GB heap.
