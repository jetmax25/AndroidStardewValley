# ASV-470: Port the Buildings list model, the upgrade page facts and the upgrade planner

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-469, ASV-496 (viewed-player helper) |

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

- [ ] `BuildingsListModelTest` ports by name: `theListIdAndPlaceholderAreFixed`, `threeSectionsInTheirOrderWithEachRowsCost`, `bigCoopBecomesRelevantOnceCoopIsTicked`, `toolLevelsAndRenovationsWaitForTheirPrerequisite`, `theIslandObeliskWaitsForGingerIsland`, `searchAndProgress`, `theBundledTablesMakeEveryRowAndNameEveryMaterial`.
- [ ] `UpgradePageModelTest` ports `theDetailStatesItsFacts`; plus `twoConcurrentPlanFlipsEndWhereTheyStarted` (two flips on **two threads** end un-planned; fails without the lock or with the decision taken outside it).
- [ ] `UpgradePlannerTest` ports by name: `coopAndBigCoopSumTheirMaterialsAndGoldAndRemovingBigCoopTakesOnlyItsShare`, `theShoppingListSumsEveryKindOfTarget`, `clintOnSpring27WithTwoDaysReadsReadyOnSummer1`, `clintRollsOverTheYearAndFollowsTheFarmDate`, `noToolTargetShowsNoReminderAndNoTargetsSaysSo`, `aDoneTargetStillCountsAndSaysDone`, `aMaterialOpensItsItemAndATargetItsDetail`.
- [ ] `UpgradePageModelTest.aToolTickWritesForThePlayerViewedAtTheTap`: with Sam viewed after the page model was built for the host, ticking a tool level writes Sam's `toolUpgrade` row; fails with `writePlayer = { playerId }` (recorded).
- [ ] Validate command green.
- [ ] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `testTheFactoryPushesTheDetailAndThePlanner` and `testTheSearchProviderListsEveryRow` are not ported here: the first is ASV-471's route test, the second is already covered by the existing `BuildingsSearchProvider` tests. | One owner per test. |

## Close-out

(Implementer fills.)
