# ASV-536: Perfection follow-ups: the Villagers grid's farm line, one stardrop status rule, dead code, and the Perfection tests (BACKLOG 13.3.3, 13.4.4, 14.3.5, 13.4.3 part)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] `PerfectionScreenTest.greatFriendsGrid_drawsTheFarmLineInItsFirstFrame`: from Perfection, the Great Friends row pushes the grid; the bar's farm line node holds the farm's name in the first frame after the push (`mainClock.autoAdvance = false`, one frame, as `test/…/ui/villagers/VillagersFarmLineTest.kt` does); it fails without `farmName` (recorded).
- [ ] `grep -rn "rememberPerfectionSource" app/src` finds nothing.
- [ ] `NextBestStepTest.theFeedsStardropStatuses_matchTheCalculators`: over a farm with the museum stardrop's donations complete and every counted fish caught, `NextBestStepFeed.state(farmId).first().stardrops` equals `PerfectionCalculator.stardropStatuses(farmId).first()`; and a source scan `grep -c "StardropProgress.status(" app/src/main/java/com/pickledgames/stardewvalleyguide/perfection/{NextBestStep,PerfectionCalculator}.kt` totals 1.
- [ ] `PerfectionTrackersTest.theBuildingFlagIsRawWithNoTierLogic` names `bigCoop` and `coop` by id and passes; new `PerfectionTrackersTest.aBuildingRowNotCompleted_isNotBuilt` passes and fails if `PerfectionBuildings.tickedIds` reads any stored row as built (recorded).
- [ ] `PerfectionScreenTest.theNextStepsDestinations_followIOS` also asserts `OBELISKS` and `GOLDEN_CLOCK` steps open `PerfectionDestination.Route(BuildingsRoutes.buildings(ShellTab.Checklists))`.
- [ ] `PerfectionScreenTest.aLazilyReadTableThatThrows_showsTheFailureRow`: a `GuideData` whose `Festivals` read throws (every other table bundled); the screen shows `PerfectionTags.LOAD_FAILED` with `PerfectionStrings.LOAD_FAILED`, the test process does not crash; the close-out records whether code changed for it.
- [ ] Every existing `PerfectionScreenTest`, `PerfectionTrackersTest`, `NextBestStepTest` and `PerfectionCalculatorTest` case green; no golden changes.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports no iOS code (backlog follow-up); about 15 iOS lines read to confirm the routes and the caption. No new iOS test; the two cited are already ported. | Budget: far under 500. |
| (Plan) The caption KDoc names no number. | 14.3.5: "8 of 11" went stale when 6b added Obelisks and the Golden Clock; the Island lane will make it 11 of 11. iOS computes it. |
| (Plan) The lazily read table for 13.4.3's test is `Festivals.json`. | `PerfectionData.load` does not read it (`PerfectionCalculator.kt:158-168`); `NextBestStepFeed.state` reads it on first collection (`NextBestStep.kt:202`). |
| (Plan) Lands in sprint 7a before the Island and Map lanes' edits of the same four files. | Sprint-7 brief, feature-lane file list; one owner per file per stage. |

## Close-out

(Implementer fills.)
