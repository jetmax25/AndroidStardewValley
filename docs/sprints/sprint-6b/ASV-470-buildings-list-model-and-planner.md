# ASV-470: Port the Buildings list model, the upgrade page facts and the upgrade planner

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-469, ASV-496 (viewed-player helper) |

**Parity row:** `docs/parity/MATRIX.md` → Buildings, tools, renovations
**iOS reference (at `034ccf35`):** `Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsRows.swift:24-31` (sections "Buildings", "Tool upgrades", "House & renovations"; badges "Planned", "Upgraded"; `islandObelisk`), `:48-54` (`allRefs`: non-house buildings, tools, house buildings, renovations, each by `inGameOrder`), `:67-74` (`isDone`), `:77-91` (`relevantNow`: Island Obelisk needs Ginger Island; a building its `upgradesFromID` built; a tool its lower level done; a renovation its `requiresID` built), `:94` (`isToggleable`: no box on a tier shown built by a later one), `:99-111` (`toggle`), `:115-145` (cost and "4,000g · Wood × 300, Stone × 100", "Free" at 0 gold), `:149-170` (rows); `BuildingsText.swift:7-38` (en-US gold grouping, "Name × N" only above 1, "Built by Robin in 3 days" / "overnight" / "in 1 day", "Clint keeps the tool for N days"); `UpgradePlanner.swift:7-47` (`UpgradeCost`, `ShoppingList`: materials summed in first-seen order; a done target still counts), `:51-68` (`ClintReminder`: "ready on Summer 1", ", year 2" when the year differs); `BuildingsViewModels.swift:22-86` (list: `listID = "buildings"` `:24`, "Search buildings", progress plank "Built", the pinned "Upgrade planner" row with "No targets yet" / "N targets · 14,000g" `:248-253`), `:93-201` (page: the done row titled "Built" / "Upgraded" / "Done" by kind, hidden when not toggleable; "In upgrade plan"; planks "About", "Materials"; the facts), `:210-280` (planner: "Upgrade planner", "Targets", "Clint's Blacksmith", "Shopping list", "Gold: Xg", the empty text); tests `BuildingsListViewModelTests.swift:23-169` (10 cases), `UpgradePlannerTests.swift:26-100` (7 cases).

## Scope

- `…/buildings/BuildingsText.kt`, `…/buildings/BuildingsCatalog.kt` (rows, sections, relevant-now, toggleable, cost and cost text, the page facts), `…/buildings/UpgradePlanner.kt` (`UpgradeCost`, `ShoppingList`, `ClintReminder` over `farm/FarmDate.kt`), `…/buildings/BuildingsListModel.kt` (the `StardewTrackerList` state: list id `buildings`, search, sort, show-completed, relevant-now, the planner row summary; a row's box calls ASV-469's toggle for its kind; one source per farm id and viewed player, LANES rule 3), an upgrade page model (facts, done row, plan row, materials opening their items) and a planner model (targets opening their page, Clint lines, gold, shopping list opening items) — all new under `…/buildings/`.
- The page's "In upgrade plan" flip calls ASV-469's `BuildingsProgress.togglePlanned(ref)`, which runs under ASV-469's process-wide per-farm lock and decides from the plan read inside it (LANES rule 2); the model never decides from a plan it read itself.
- **Write player:** every `BuildingsProgress` this ticket builds passes the required `writePlayer = { coop.viewedPlayerId(farmId) }` (through ASV-496's `ChecklistPlayer.forWrite`), never `environment.viewedPlayer` and never `{ playerId }` (sprint-6a README decision 9; added at the sprint-6a close).
- The list, page and planner models read `toolUpgrade` and `renovation` (per-player) for the viewed player per decision 9 of the sprint-6a README, through ASV-496's helper: the model reads the per-farm flow `coop.viewedPlayer(farmId)` (`distinctUntilChanged`), and each write looks up `CoopPlayers.viewedPlayerId(farmId)` at write time; never `ShellEnvironment.viewedPlayer.value`, never a player captured when the source was built. ASV-481 then only mounts the switcher, with no edit here. (Rewritten at the sprint-6a close, review of #256.)

## Out of scope

- Screens (ASV-471, 472). Perfection (ASV-473).

**Files:** new `…/buildings/{BuildingsText,BuildingsCatalog,UpgradePlanner,BuildingsListModel,UpgradePageModel,UpgradePlannerModel}.kt`; tests `test/…/buildings/{BuildingsListModelTest,UpgradePlannerTest,UpgradePageModelTest}.kt`. About 600 lines.

## Acceptance criteria

- [x] `BuildingsListModelTest` ports by name: `theListIdAndPlaceholderAreFixed`, `threeSectionsInTheirOrderWithEachRowsCost`, `bigCoopBecomesRelevantOnceCoopIsTicked`, `toolLevelsAndRenovationsWaitForTheirPrerequisite`, `theIslandObeliskWaitsForGingerIsland`, `searchAndProgress`, `theBundledTablesMakeEveryRowAndNameEveryMaterial`.
- [x] `UpgradePageModelTest` ports `theDetailStatesItsFacts`; plus `twoConcurrentPlanFlipsEndWhereTheyStarted` (two flips on **two threads** end un-planned; fails without the lock or with the decision taken outside it).
- [x] `UpgradePlannerTest` ports by name: `coopAndBigCoopSumTheirMaterialsAndGoldAndRemovingBigCoopTakesOnlyItsShare`, `theShoppingListSumsEveryKindOfTarget`, `clintOnSpring27WithTwoDaysReadsReadyOnSummer1`, `clintRollsOverTheYearAndFollowsTheFarmDate`, `noToolTargetShowsNoReminderAndNoTargetsSaysSo`, `aDoneTargetStillCountsAndSaysDone`, `aMaterialOpensItsItemAndATargetItsDetail`.
- [x] `UpgradePageModelTest.aToolTickWritesForThePlayerViewedAtTheTap`: with Sam viewed after the page model was built for the host, ticking a tool level writes Sam's `toolUpgrade` row; fails with `writePlayer = { playerId }` (recorded).
- [x] Validate command green.
- [x] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `testTheFactoryPushesTheDetailAndThePlanner` and `testTheSearchProviderListsEveryRow` are not ported here: the first is ASV-471's route test, the second is already covered by the existing `BuildingsSearchProvider` tests. | One owner per test. |
| The three models share one source and one write path, `BuildingsReads` (in `BuildingsCatalog.kt`, no new file): reads key on `ChecklistPlayer.keys(store)` (farm id and viewed player, each `distinctUntilChanged`) with the farm's context beside it; every `BuildingsProgress` is built in one place, `BuildingsReads.progress`, with `writePlayer = { player.forWrite(farmId) }`. | LANES rule 3, DECISIONS A20; one place for a later screen to copy. |
| A write (a box, the done row, "In upgrade plan") runs on a `BuildingsProgress` of the farm current **when the write runs** (`store.currentFarm().first()`), as the Machines models (ASV-461), never the farm the state last drew. That write-only progress reads the host's rows, which only the shared `building` answer a write consults (the later-tier check in `BuildingsCatalog.toggle`) uses. | iOS writes on the current farm; the write's player is `forWrite`, not a read key. |
| The page's done box is ignored, on a fresh read, while the row is shown built by a later tier (iOS `toggle`'s `isToggleable` guard). | Parity; the drawn box is never the decision. |
| Item names come from `GuideData.itemGraph()` (the active packs' graph), else the raw id (iOS `items.item(id)?.name ?? id`). | Parity; the bundled test checks no row shows `(O)`. |
| The fixtures (`BuildingsFixtures`, iOS's) and the test bed live in `BuildingsListModelTest.kt` and are shared by the other two tests. | The ticket's Files list has no fixtures file. |
| `UpgradeMaterialRow` (page and planner) lives in `UpgradePageModel.kt`; the iOS-named words are constants on each model (`PLACEHOLDER`, `PROGRESS_TITLE`, `PLAN_TITLE`, `EMPTY_TEXT` …) and `BuildingsCatalog`'s section and badge words. | No resources for 6b's words (alpha; D9's translation pass). |
| iOS's catalog plurals are written as English branches: "1 day", "1 target". | Parity with the en string catalog. |
| Size: about 790 main lines against the ticket's "about 600". The extra is KDoc and the shared `BuildingsReads` source and write path. | Each model would otherwise repeat the source and the write wiring; no split ticket was worth it. |
| Out-of-ticket edit (review of #265): `buildings/BuildingsProgress.kt` (ASV-469's file). Its `lowerLevel` rule moves to a companion `BuildingsProgress.lowerLevel(toolUpgrades, upgrade)`. The instance method delegates to it, and so does `BuildingsCatalog.lowerLevel`. No behaviour change. | Dedupes the one rule. No other open PR edits the file; ASV-473 is not started. |

## Close-out

- Tests: `./gradlew testDebugUnitTest --tests 'com.pickledgames.stardewvalleyguide.buildings.*'`: `BuildingsListModelTest` 7, `UpgradePageModelTest` 3, `UpgradePlannerTest` 7, all pass (with ASV-469's 11).
- Validate command run locally: `assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug performanceTest` BUILD SUCCESSFUL (7 m 12 s); `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check` (79 files match), `build_v4_id_map.py --check` (up to date) all pass.
- `aToolTickWritesForThePlayerViewedAtTheTap`, mutation `writePlayer = { readPlayer }` (the progress's own `playerId`) in `BuildingsReads.progress`: failed `the tick did not land on the player viewed at the tap expected:<[(player-SAM, 1)]> but was:<[(, 1)]>` (the host's row). Restored.
- `twoConcurrentPlanFlipsEndWhereTheyStarted` runs two page models on its own database, a two-thread `io` and a two-thread pool, gated by a query callback on `TrackerProgressDao.find` for `buildingPlan`; each flip is `runBlocking { withTimeout(…) }`; `@After` waits (counted polls) for `BuildingsProgress.lockFor` and `CoopPlayers.lockFor`. Failed both ways: with the page deciding outside the lock (`setPlanned(ref, !snapshot().first().isPlanned(ref))`) `each flip acts on the other's write expected:<[true, false]> but was:<[true]>`; with `BuildingsProgress.togglePlanned`'s `withLock` replaced by `run` (temporary, reverted) the same. Restored. The "outside the lock" mutation's failure depends on thread order: the gate holds the `find` row reads, not the `observeDomains` snapshot read the mutated page decides from. It failed in 6 of 6 runs (one first run, then five `--rerun` runs after the review of #265). The lock-removed mutation is gated directly.
- `twoConcurrentPlanFlipsEndWhereTheyStarted` stops the models' collectors with `scope.coroutineContext.job.cancelAndJoin()` under `withTimeout` before the racing database closes (DECISIONS A15). `BuildingsListModelTest` and `UpgradePlannerTest` also wait (bounded) for `BuildingsProgress.lockFor` in `@After`.
- Outside the ticket's Files: `BuildingsProgress.kt` (`lowerLevel` moved to the companion; see Decisions), and this ticket.
