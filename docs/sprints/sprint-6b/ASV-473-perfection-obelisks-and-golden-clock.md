# ASV-473: Count Perfection's Obelisks and Golden Clock, and open Buildings from them

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-469, ASV-471 (the Buildings list route), S6a-ASV-413 (`PerfectionRoutes.kt`), S6a-ASV-414 (`PerfectionCalculator.kt`), ASV-496 (`PerfectionRoutes.kt` order) |

**Parity row:** `docs/parity/MATRIX.md` → Buildings, tools, renovations (+ Perfection's Obelisks and Golden Clock counts and their "Buildings" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionFeature.swift:131-134` (`obeliskBuildingIDs` = earthObelisk, waterObelisk, desertObelisk, islandObelisk; `goldClockBuildingID = "goldClock"`), `:171-175` (`buildingCount`: built of present, nil when the table has none), `:181-182` (the two providers); `Packages/AppShell/Sources/AppShell/PerfectionCounts.swift:49-52` (`isBuilt`: nil for an id `Buildings.json` lacks, else the **raw** `building` flag, no tier logic); `AppShellCoordinator.swift:1183-1184` (`.obelisks` and `.goldenClock` push `makeBuildingsScreen`); tests `PerfectionWiringTests.swift:106` `testObelisksAndTheGoldClockReadTheBuildingFlags`, `PerfectionCalculatorTests.swift:198` `testObelisksAndTheGoldClockReadTheBuildingFlags`, `NextBestStepTests.swift:29` `testAFreshFarmsNextStepIsNotTheGoldClock`, `:44` `testOnlyTheGoldClockLeftSuggestsTheGoldClock`, `:59` `testTheHighestGainWinsAndTheGoldClockWaits`.

Replaces sprint 5's deferral (sprint-5 README "Deferred", row 1): Android shows both rows "Unavailable" through iOS's nil-count mechanism because no `building` writer existed. ASV-469 is that writer.

## Scope

- `…/perfection/PerfectionTrackers.kt` (`object PerfectionBuildings`, about lines 225-248): drop `NOT_TRACKED` (`val NOT_TRACKED: (String) -> Boolean? = { null }`) and its KDoc; `isBuilt` answers null for an id `BuildingsTables` (ASV-469) lacks, else the raw `building` completion flag (ASV-469's `BUILDING` constant), shared scope (host row). `count(ids, isBuilt)` stays.
- `…/perfection/PerfectionCalculator.kt`: the doc bullet "Obelisks, Golden Clock: … NOT_TRACKED" (about line 167), the two `put(...)` lines (`OBELISKS`, `GOLDEN_CLOCK`, about 206-207) and `buildingCount` (about 276-278) read the `building` domain of the farm: observe it so a tick on Buildings updates Perfection at once. `summary` (about line 194) is already a five-flow `combine` (`fishMuseumStardrops`, `perUnitCounts`, `hostCounts`, the Community Center bundles, `LostBooks`), the largest typed overload, and S6a-ASV-448 changed only `NextBestStep`'s reads, not this one: add the `building` completed ids **inside `hostCounts`** (about line 260; `building` is shared, so it is a host read like the others there), so `summary` keeps its five typed flows (recorded in Decisions); `PerfectionData` (about 135) carries the building ids present in the table. On a co-op farm `building` is shared, so S6a-ASV-414's highest-player rule sees the same count for every player.
- `…/ui/perfection/PerfectionScreen.kt` `PerfectionDestinations.route` (about 83-92): `OBELISKS` and `GOLDEN_CLOCK` return the Buildings list route on the Checklists tab (the `BuildingsRoutes` builder S6a-ASV-400 defined, registered on every tab); `GOLDEN_WALNUTS` stays null (S7). The rows gain their arrow and tap.
- `…/ui/perfection/PerfectionRoutes.kt`: only if the route call needs wiring there (after S6a-ASV-413).
- `NextBestStep.kt` needs no change: its last-resort rule for the two kinds (about 86-90, labels 161-162) already holds; its tests now run with real counts.

## Out of scope

- Golden Walnuts (S7). Milestones (S8). Any Buildings screen change (ASV-471).

**Files:** `…/perfection/PerfectionTrackers.kt`, `…/perfection/PerfectionCalculator.kt`, `…/ui/perfection/PerfectionScreen.kt`, `…/ui/perfection/PerfectionRoutes.kt` (if needed); tests `test/…/perfection/PerfectionTrackersTest.kt`, `test/…/perfection/PerfectionCalculatorTest.kt`, `test/…/ui/perfection/PerfectionScreenTest.kt`, `test/…/ui/perfection/PerfectionScreenshotTest.kt` goldens that change (`perfection_{light,dark}.png`, `perfection_progress_light.png`, listed in the PR). About 250 lines.

## Acceptance criteria

- [x] `PerfectionTrackersTest`: `obelisksAndGoldClockReadTheBuildingFlagsAndAreUnavailableUntilTracked` (about line 186) is replaced by `obelisksAndTheGoldClockReadTheBuildingFlags` (ports the iOS case: `earthObelisk` and `goldClock` ticked → Obelisks 1 / 4, Golden Clock 1 / 1); an id missing from the table is left out of both numbers.
- [x] `PerfectionCalculatorTest.emptyFarmCountsPerCategory` (about line 236): Obelisks `ProgressCount(0, 4)`, Golden Clock `ProgressCount(0, 1)`, only Golden Walnuts null; `trackedWeight` 95 (81 + 4 + 10, `PerfectionCategories.json` weights), "10 of 11 categories tracked in this app". New `aTickOnBuildingsUpdatesThePerfectionSummary` (a `building` write after the first emission re-emits with the new count, no rebuild).
- [x] `PerfectionScreenTest.obelisksClockAndWalnuts_readUnavailable_withNoClickAction` (about line 180) becomes `walnutsReadUnavailable_withNoClickAction_andObelisksAndClockOpenBuildings`: Golden Walnuts still "Unavailable" with no click action; tapping Obelisks and Golden Clock each lands on the Buildings list route on the Checklists tab (`ShellNavigator.currentRoute()`).
- [x] `NextBestStepTest`: the three iOS Gold Clock cases still pass by name (`aFreshFarmsNextStepIsNotTheGoldClock`, `onlyTheGoldClockLeftSuggestsTheGoldClock`, `theHighestGainWinsAndTheGoldClockWaits`) with real building counts.
- [x] The re-recorded `perfection_*` goldens are listed in the PR; no other golden changes.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan, PR #204 review) The `building` flow joins `hostCounts`, not `summary`'s top-level `combine`. | `summary` already uses the five-flow typed `combine`, the largest typed overload; nesting it in `hostCounts` (a shared-domain host read, like `building`) keeps the typed form and needs no array `combine`. |
| Perfection reads the raw `building` flag, not `BuildingsProgress.isBuilt` with tiers. | 6b README decision 9; `PerfectionCounts.swift:49-52`. |
| `PerfectionBuildings.isBuilt(tableIds, tickedIds)` is a pure function over two id sets, and `PerfectionBuildings.tickedIds(store, farmId)` is the one Room flow of the domain's completed ids. No `BuildingsProgress`, `BuildingsReads` or Buildings model is built. | Orchestrator note: counts come from Room flows, never from a Buildings model or holder. A set of ids cannot carry tier logic, so the raw-flag rule holds by construction (`theBuildingFlagIsRawWithNoTierLogic`). |
| `PerfectionData.buildingIds` (a `Set<String>` from `BuildingsTables.of`) is a required field with no default. | A default of "no ids" would turn both rows "Unavailable" without a compile error. `PerfectionData(` is constructed only in `PerfectionData.load`. |
| On a co-op farm the building counts are a fifth flow of `coopSummary`'s outer `combine` and are added after `CoopPerfection.highest`, not passed through each player's counts. | The single-player path has them inside `hostCounts` (the plan row above); the co-op path never calls `hostCounts` (it reads each player by one `progressByDomain` query). A shared category reads the same for every player, so it is counted once; `CoopPerfection.kt` is not this ticket's file and stays unedited. |
| The route is `BuildingsRoutes.buildings(ShellTab.Checklists)`, called in `PerfectionDestinations.route`; `PerfectionRoutes.kt` is not edited. | Perfection is registered on the Checklists tab only (`perfectionTabDestinations`), so no other tab can show it (LANES rule 5). The push creates that stack's own `buildingsGroup` entry and holder. |
| The mutation "a farmhand's rows read instead of the host's" was not run as such. | `FarmStore.progress` maps a shared domain to the host's rows itself (`ProgressScope.storedPlayerId`), so no caller can read a farmhand's `building` rows. The co-op mutation run instead drops the building counts on the co-op path (M2); `theBuildingFlagsAreTheHostsRowsForEveryPlayer` and `aFarmhandReadsTheHostsBuildingFlags` pin the host's rows. |
| Out-of-ticket edit, `test/…/perfection/CoopPerfectionTest.kt` (ASV-414's): the hand-computed figures restated over the tracked weight 95 (was 81): `24.0 / 81.0` → `24.0 / 95.0` and whole percent 29 → 25 in `aCoopFarmScoresEachCategoryAtTheHighestAnyOnePlayerReached`, `4.0 / 81.0` → `4.0 / 95.0` in `aSinglePlayerFarmScoresAsBefore`, and the KDoc lines that say 81 (24 / 95 = 25.2 % → 25; 4 / 95 = 4.2 % → 4). No assertion is removed or weakened. Authorized by the orchestrator; no other ticket claims the file. | The two cases read the overall fraction through the real calculator, whose tracked weight now includes Obelisks (4) and the Golden Clock (10). PROCESS "Edits outside the ticket". |

## Close-out

- `PerfectionTrackers.kt`: `NOT_TRACKED` removed; `PerfectionBuildings.tickedIds` (the farm's raw `building` flags, the host's rows) and `isBuilt` (null for an id the Buildings table lacks).
- `PerfectionCalculator.kt`: `PerfectionData.buildingIds`; `buildingCounts(farmId)` joins `hostCounts` (single player; `summary` keeps five typed flows) and `coopSummary`'s `combine` (co-op); `sharedCounts()` removed. Tracked weight 95, "10 of 11".
- `PerfectionScreen.kt`: Obelisks and Golden Clock route to `tab/Checklists/buildings`; Golden Walnuts still null.
- `NextBestStep.kt` unchanged; `NextBestStepTest`'s three Gold Clock cases pass by name.
- Tests: `PerfectionTrackersTest` (`obelisksAndTheGoldClockReadTheBuildingFlags` replaces the old case; `theBuildingFlagIsRawWithNoTierLogic`; `theBuildingFlagsAreTheHostsRowsForEveryPlayer`), `PerfectionCalculatorTest` (`emptyFarmCountsPerCategory` restated; `obelisksAndTheGoldClockReadTheBuildingFlags`, `anObeliskMissingFromTheTableIsLeftOutOfBothNumbers`, `onlyTheirOwnBuildingFlagsCount`, `aTickOnBuildingsUpdatesThePerfectionSummary`, `aBuildingPlanOrToolUpgradeWriteReEmitsNothing`, `aFarmhandReadsTheHostsBuildingFlags`, `aTickOnBuildingsUpdatesACoopFarmsSummary`), `PerfectionScreenTest` (`walnutsReadUnavailable_withNoClickAction_andObelisksAndClockOpenBuildings`, `buildingsTickedWhileOpen_recountObelisksAndTheClock`).
- Goldens re-recorded and looked at: `perfection_light.png`, `perfection_dark.png`, `perfection_progress_light.png` (Obelisks "0 / 4 · 0%" and Golden Clock "0 / 1 · 0%" with a bar and an arrow; "10 of 11 categories tracked in this app"; footer "95%"). No other golden changed.
- Mutation proof (each applied, the three owned test classes run, failing, reverted):

| Mutation | Failing tests |
|---|---|
| M1 tier logic in `isBuilt` (Barn built when Big Barn is ticked) | `PerfectionTrackersTest.theBuildingFlagIsRawWithNoTierLogic` |
| M2 the co-op path drops the building counts | `PerfectionCalculatorTest.aFarmhandReadsTheHostsBuildingFlags`, `aTickOnBuildingsUpdatesACoopFarmsSummary`, `aFarmhandsCompletedMonsterSlayerScoresOneWhileTheHostHasElevenOfTwelve` |
| M3 Golden Clock not counted | 10 `PerfectionCalculatorTest` cases (among them `emptyFarmCountsPerCategory`, `obelisksAndTheGoldClockReadTheBuildingFlags`) and both new `PerfectionScreenTest` cases |
| M4 an id the table lacks is counted | `PerfectionTrackersTest.obelisksAndTheGoldClockReadTheBuildingFlags`, `PerfectionCalculatorTest.anObeliskMissingFromTheTableIsLeftOutOfBothNumbers`, `emptyPerfectionTablesAreUnavailable` |
| M5 the Golden Clock row has no route | `PerfectionScreenTest.walnutsReadUnavailable_withNoClickAction_andObelisksAndClockOpenBuildings` |
| M6 the flags are read once, not observed (`take(1)`) | `PerfectionCalculatorTest.aTickOnBuildingsUpdatesThePerfectionSummary`, `aTickOnBuildingsUpdatesACoopFarmsSummary`, `aBuildingPlanOrToolUpgradeWriteReEmitsNothing`, `PerfectionScreenTest.buildingsTickedWhileOpen_recountObelisksAndTheClock` |

- Divergence from iOS, unchanged by this ticket: Golden Walnuts stay "Unavailable" until S7, so the tracked weight is 95, not 100.
