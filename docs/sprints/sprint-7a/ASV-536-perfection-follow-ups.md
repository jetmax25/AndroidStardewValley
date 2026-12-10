# ASV-536: Perfection follow-ups: the Villagers grid's farm line, one stardrop status rule, dead code, and the Perfection tests (BACKLOG 13.3.3, 13.4.4, 14.3.5, 13.4.3 part)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.3.3, 13.4.4, 14.3.5 (all but the `ui/buildings/BuildingsRoutes.kt:42` KDoc, which is ASV-545), and the Perfection half of 13.4.3 ("no test pins Perfection's failure row for a lazily read table"; the holders' half is ASV-537) (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Perfection calculator (fixes on a ticked row)
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionViewController.swift:424` (the caption "N of M categories tracked in this app", counted, never a fixed number); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:1182-1192` (`perfectionRoutes(on:)`: `.obelisks` and `.goldenClock` both `makeBuildingsScreen(on:)`, `.greatFriends` `makeVillagersScreen(on:)`); `Packages/PerfectionFeature/Tests/PerfectionFeatureTests/NextBestStepTests.swift:44` (`testOnlyTheGoldClockLeftSuggestsTheGoldClock`) and `PerfectionCalculatorTests.swift:198` (`testObelisksAndTheGoldClockReadTheBuildingFlags`), both ported in sprint 6 and kept.

**Feature-lane files (order):** this ticket edits `perfection/PerfectionCalculator.kt`, `perfection/NextBestStep.kt`, `ui/perfection/PerfectionRoutes.kt` and `ui/perfection/PerfectionScreen.kt`, which the Island lane edits in sprint 7b (Golden Walnuts count and route) and the Map lane edits (`PerfectionRoutes.kt`'s `showOnMap = null`). It lands in sprint 7a, before both.

## Scope

- **13.3.3** `…/ui/perfection/PerfectionRoutes.kt` `PerfectionVillagersScreen` (`:103-116` on `c3204d5b`; `VillagersDependencies(` at `:106`, row said `:107-114`) builds the grid's dependencies without `farmName`, so `VillagersDependencies.farmName` stays its default `MutableStateFlow(null)` (`…/ui/villagers/VillagersNavGraph.kt:80`) and the bar's farm line draws one frame late (the 10.1.8 regression on that path). Pass the shell's `LocalShellEnvironment.current.farmName`, as `rememberVillagersDependencies` does (`VillagersNavGraph.kt:151`, `farmName = environment.farmName`). `showOnMap = null` (`:112`) stays for the Map lane.
- **13.4.4** `…/ui/perfection/PerfectionRoutes.kt:249-252` `rememberPerfectionSource` has no caller (`grep -rn rememberPerfectionSource app/src` finds only KDoc links, `PerfectionRoutes.kt:79` and `…/ui/perfection/PerfectionScreen.kt:160`; row said `:155`). Delete it and point both KDocs at `rememberPerfectionHolder` (`:238`), the read path the screen uses (`PerfectionScreen.kt:176`, `holder.loadFailed`).
- **13.4.4** One stardrop status rule. `…/perfection/NextBestStep.kt:212-216` (`NextBestStepFeed.state`: `allFishCaught = PerfectionCounting.count(countedFish, caught)?.isComplete == true`, then `StardropProgress.status(it, ticked, museum…, allFishCaught)`) and `…/perfection/PerfectionCalculator.kt:327-330` (`statuses(ticked, museum, fish)`: the same call with `fish?.isComplete == true`; row said `:316-318`) each build the per-stardrop status. Make one `internal` function in `PerfectionCalculator`'s companion (`stardropStatuses(rows, ticked, museum, fishComplete)`) and call it from both.
- **14.3.5** `…/perfection/PerfectionCalculator.kt:105` KDoc says `"8 of 11 categories tracked in this app"`: on `c3204d5b` 10 of 11 are tracked (Golden Walnuts is the one with no count). Write the KDoc without a fixed number ("tracked of all categories", iOS counts it, `PerfectionViewController.swift:424`), so the Island lane's walnut count does not make it stale again.
- **14.3.5** `test/…/perfection/PerfectionTrackersTest.kt` `theBuildingFlagIsRawWithNoTierLogic` (`:231-247`) picks `buildings.first { it.upgradesFromId != null }` and calls it `bigCoop`: name the rows by id (`"bigCoop"` upgrading `"coop"`, `Buildings.json`) and assert the table holds that pair. Add `aBuildingRowNotCompleted_isNotBuilt`: a stored `building` row for `goldClock` with `completed = false` (another slot set, so the row exists) reads Golden Clock 0 / 1 and Obelisks unchanged.
- **14.3.5** `test/…/ui/perfection/PerfectionScreenTest.kt` `theNextStepsDestinations_followIOS` (`:299-320`) pins the stardrop, shipping, fish and walnut steps but not Obelisks or the Golden Clock, whose route is `BuildingsRoutes.buildings(ShellTab.Checklists)` (`PerfectionScreen.kt:100`; the step's label and last-resort rule are `NextBestStep.kt:89-90, 162`). Add both.
- **13.4.3 (Perfection half)** The existing `PerfectionScreenTest.aLoadThatThrows_showsTheFailureNotABlankGroup` (`:368`) breaks `PerfectionCategories`, read eagerly by `PerfectionData.load` (`PerfectionCalculator.kt:158-168`). No test breaks a table read lazily, after the source is built: `Festivals.json`, first read inside `NextBestStepFeed.state` (`NextBestStep.kt:202`) when the screen collects the next step. Pin that such a failure ends in the failure row (through `sourcePerPlayer`'s `catch`, `…/ui/shell/CoopViewer.kt:79`, and the holder's `onFailure`, `PerfectionRoutes.kt:144-149`), not a crash or a blank group; if it does not, make the holder's flows end in `loadFailed` and record how.

## Out of scope

- Golden Walnuts' count and route (Island lane, sprint 7b). "Show on map" (`showOnMap`, Map lane).
- The other holders' `onFailure` (13.4.3's first half) and `PerfectionSource`'s `NonCancellable` farm read (13.4.2): ASV-537.
- The Villagers grid's `coop` and `feedback` (`VillagersDependencies.coop`, `.feedback` are not passed either): no row. Checked at the sprint-7a gate review: `VillagersGridScreen.kt:50-58` reads no per-player rows, and the pages it pushes build their own dependencies, `coop` included. iOS mounts no switcher on a pushed page either.

**Files:** `…/ui/perfection/PerfectionRoutes.kt`, `…/ui/perfection/PerfectionScreen.kt` (KDoc), `…/perfection/PerfectionCalculator.kt`, `…/perfection/NextBestStep.kt`; tests `test/…/ui/perfection/PerfectionScreenTest.kt`, `test/…/perfection/PerfectionTrackersTest.kt`, `test/…/perfection/NextBestStepTest.kt`. No golden change. About 190 lines (about 40 main, 150 tests).

## Acceptance criteria

- [x] `PerfectionScreenTest.greatFriendsGrid_drawsTheFarmLineInItsFirstFrame`: from Perfection, the Great Friends row pushes the grid; the bar's farm line node holds the farm's name in the first frame after the push (`mainClock.autoAdvance = false`, one frame, as `test/…/ui/villagers/VillagersFarmLineTest.kt` does); it fails without `farmName` (recorded).
  - Evidence: passes. The shell's line ("Shell Farm") differs from the store's farm ("Test"), so only the shell's can pass. Mutation M1 (drop `farmName = farmName,` from `PerfectionVillagersScreen`): fails, "the grid's bar in its first frame (after 2 frames) expected:<Villagers[, Shell Farm]> but was:<Villagers[]>". The test steps the held clock one frame at a time and asserts the first frame that draws the grid's bar (Navigation needs two frames to compose the pushed entry; see Close-out).
- [x] `grep -rn "rememberPerfectionSource" app/src` finds nothing.
  - Evidence: the grep prints nothing (exit 1). Both KDocs now name `rememberPerfectionHolder`.
- [x] `NextBestStepTest.theFeedsStardropStatuses_matchTheCalculators`: over a farm with the museum stardrop's donations complete and every counted fish caught, `NextBestStepFeed.state(farmId).first().stardrops` equals `PerfectionCalculator.stardropStatuses(farmId).first()`; and a source scan `grep -c "StardropProgress.status(" app/src/main/java/com/pickledgames/stardewvalleyguide/perfection/{NextBestStep,PerfectionCalculator}.kt` totals 1.
  - Evidence: passes; it also asserts the hand tick reads and that the museum and Master Angler stardrops are proven, so the two maps are not both all-false. Mutation M3 (the feed passes `false` for every fish caught): fails, the maps differ. The grep prints `PerfectionCalculator.kt:1` and `NextBestStep.kt:0` (total 1). The test calls the instance `PerfectionCalculator(store, guideData, data).stardropStatuses(farmId)`; the shared rule is the companion's `internal fun stardropStatuses(rows, ticked, museum, fishComplete)`.
- [x] `PerfectionTrackersTest.theBuildingFlagIsRawWithNoTierLogic` names `bigCoop` and `coop` by id and passes; new `PerfectionTrackersTest.aBuildingRowNotCompleted_isNotBuilt` passes and fails if `PerfectionBuildings.tickedIds` reads any stored row as built (recorded).
  - Evidence: both pass; the first asserts `Buildings.json` holds `bigCoop` upgrading from `coop`. Mutation M2 (`tickedIds` = `store.progress(farmId, BUILDING).map { it.keys }`, every stored row): `aBuildingRowNotCompleted_isNotBuilt` fails, "expected:<(0, 1)> but was:<(1, 1)>".
- [x] `PerfectionScreenTest.theNextStepsDestinations_followIOS` also asserts `OBELISKS` and `GOLDEN_CLOCK` steps open `PerfectionDestination.Route(BuildingsRoutes.buildings(ShellTab.Checklists))`.
  - Evidence: passes. Mutation M5 (`OBELISKS, GOLDEN_CLOCK -> null` in `PerfectionDestinations.route`): fails, "OBELISKS's step expected:<Route(route=tab/Checklists/buildings)> but was:<null>".
- [x] `PerfectionScreenTest.aLazilyReadTableThatThrows_showsTheFailureRow`: a `GuideData` whose `Festivals` read throws (every other table bundled); the screen shows `PerfectionTags.LOAD_FAILED` with `PerfectionStrings.LOAD_FAILED`, the test process does not crash; the close-out records whether code changed for it.
  - Evidence: passes with no main-code change; it also asserts every table `PerfectionData.load` reads (recorded on a GuideData of its own) was read before `Festivals`, and that `load` reads no `Festivals` (so the throw comes after the source is built; mutation M7, `Festivals` read in `load` right after the categories, fails it) and that no next step draws. Mutation M6 (drop `failed.value = true` from the holder's `onFailure`): fails with a timeout waiting for the failure row (and the process still does not crash, since `sourcePerPlayer`'s `catch` holds the error).
- [x] Every existing `PerfectionScreenTest`, `PerfectionTrackersTest`, `NextBestStepTest` and `PerfectionCalculatorTest` case green; no golden changes.
  - Evidence: 0 failures (81 tests across `PerfectionScreenTest`, `PerfectionTrackersTest`, `NextBestStepTest`, `PerfectionCalculatorTest`, in the full run). No file under `app/src/test/screenshots/` changed (`git diff --stat` lists none); `verifyRoborazziDebug` green.
- [x] Validate command green (`.claude/sprint-config.json`).
  - Evidence: run in three parts with the local SDK: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (3530 tests, 0 failures); `check_reference_data.py` ("Reference data ok"), `check_item_images.py` ("missing 0"), `sync_ios_content.py --check` ("79 files match MANIFEST.json"), `build_v4_id_map.py --check` ("up to date"), all exit 0.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports no iOS code (backlog follow-up); about 15 iOS lines read to confirm the routes and the caption. No new iOS test; the two cited are already ported. | Budget: far under 500. |
| (Plan) The caption KDoc names no number. | 14.3.5: "8 of 11" went stale when 6b added Obelisks and the Golden Clock; the Island lane will make it 11 of 11. iOS computes it. |
| (Plan) The lazily read table for 13.4.3's test is `Festivals.json`. | `PerfectionData.load` does not read it (`PerfectionCalculator.kt:158-168`); `NextBestStepFeed.state` reads it on first collection (`NextBestStep.kt:202`). |
| (Plan) Lands in sprint 7a before the Island and Map lanes' edits of the same four files. | Sprint-7 brief, feature-lane file list; one owner per file per stage. |
| (Implementer) AC1's "one frame" is read as the first frame that draws the grid's bar: after the tap the held clock is stepped one frame at a time, and the bar first exists on frame 2 after the push. | Navigation needs a frame to take the new back-stack entry and another to compose it, so no single frame after the tap draws the grid. The first frame that draws it is the one the 10.1.8 rule is about: a store read cannot have landed there, so only the shell's `farmName` can fill the line (M1 fails it). |

## Close-out

**Changes**

- `ui/perfection/PerfectionRoutes.kt`: `PerfectionVillagersScreen` passes `LocalShellEnvironment.current.farmName` to the grid's `VillagersDependencies` (keyed in its `remember`); `showOnMap = null` stays. `rememberPerfectionSource` deleted; the `PerfectionRoutes.group` KDoc names `rememberPerfectionHolder`.
- `ui/perfection/PerfectionScreen.kt`: KDoc only, names `rememberPerfectionHolder`.
- `perfection/PerfectionCalculator.kt`: new companion `internal fun stardropStatuses(rows, ticked, museum, fishComplete)`, the one call of `StardropProgress.status(`; the private `statuses` calls it. `trackedCaption`'s KDoc names no number.
- `perfection/NextBestStep.kt`: `NextBestStepFeed.state` calls the companion rule; its KDoc says so.
- Tests: the five named cases above, plus the two assertions added to `theNextStepsDestinations_followIOS`.

**13.4.3 (Perfection half): no code changed.** A `Festivals` read that throws inside `NextBestStepFeed.state` fails a coroutine of the source's `shareIn` (the source's scope is `sourcePerPlayer`'s per-player `channelFlow`), so the `channelFlow` fails, `sourcePerPlayer`'s `catch` hands the error to the holder's `onFailure`, and `loadFailed` turns true. The failure row draws and nothing is thrown into the test process. The holder's `group` keeps its last value (the built source), so the summary the source had emitted before the throw may still draw under the failure row; the test pins the row and the absent next step, not the sections.

**The first-frame test** steps the held clock one frame at a time after the tap: the push needs 2 frames before the grid's bar exists (Navigation's back-stack state, then the entry's first composition). It asserts the bar in the first frame that draws it, the same "no frame can let a store read land" reading as `VillagersFarmLineTest`. The tab strip's own "Villagers" tab is counted before the tap so it is not mistaken for the bar.

**Mutations (each run, each killed its test, all reverted):** M1 no `farmName` → `greatFriendsGrid_drawsTheFarmLineInItsFirstFrame`; M2 `tickedIds` reads every stored row → `aBuildingRowNotCompleted_isNotBuilt`; M3 the feed's fish flag `false` → `theFeedsStardropStatuses_matchTheCalculators`; M5 Obelisks / Golden Clock route `null` → `theNextStepsDestinations_followIOS` (and the existing `walnutsReadUnavailable_…`); M6 `onFailure` sets no flag → `aLazilyReadTableThatThrows_showsTheFailureRow` (and the existing `aLoadThatThrows_…`). The renamed `theBuildingFlagIsRawWithNoTierLogic` keeps its assertions; its new pair check is pinned by the bundled table.

**Locks.** No read-modify-write is added or changed, so no lock and no two-thread test; the new tests take no process-wide lock (`PerfectionListModels.toggleLock` is not reached by any of them).

**Notes for ASV-525 (teardown lock check).** `PerfectionScreenTest` and `PerfectionTrackersTest` (its fallout files from this ticket) take no lock in any new case. `PerfectionScreenTest.greatFriendsGrid_drawsTheFarmLineInItsFirstFrame` sets `mainClock.autoAdvance = false` and restores it in a `finally` before the composition is torn down; `aLazilyReadTableThatThrows_showsTheFailureRow` ends with the source's per-player scope failed (its `channelFlow` closed by the throw) and the holder's `viewModelScope` live until the activity is torn down.

**Notes for S7b-ASV-589 (Golden Walnuts).** Verified at this branch's head:
- `PerfectionDestinations.route` still maps `GOLDEN_WALNUTS -> null` (`PerfectionScreen.kt:101`); 589 changes it.
- `PerfectionScreenTest.theNextStepsDestinations_followIOS` asserts `assertNull(… GOLDEN_WALNUTS …)` (`PerfectionScreenTest.kt:385`); `walnutsReadUnavailable_withNoClickAction_andObelisksAndClockOpenBuildings` asserts "10 of 11 categories tracked in this app" and `overallFooter(10, 95)` (`:212`, `:215`). These move to the walnut route, "11 of 11" and `(11, 100)` with 589.
- `PerfectionSummary.trackedCaption`'s KDoc (`PerfectionCalculator.kt:105-108`) names no number, so 589 needs no KDoc change there.
- The stardrop rule is the companion's `stardropStatuses` at the end of `PerfectionCalculator`; 589's `PerfectionData`/`buildingCounts` edits do not touch it.
- `PerfectionRoutes.kt` was edited here (the grid's `farmName`, the dead helper); `showOnMap = null` is untouched for the Map lane.
