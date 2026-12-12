# ASV-589: Count Perfection's Golden Walnuts, and open Ginger Island from them

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-580 (`IslandCounter`, `IslandDomains`, `IslandTables`), ASV-586 (the island root behind the route), S7a-ASV-500 (`ui/island/IslandRoutes.kt`'s `island(tab)`), S7a-ASV-536 (`perfection/PerfectionCalculator.kt`, `ui/perfection/PerfectionScreen.kt`, `PerfectionScreenTest`: BACKLOG 13.4.4, 14.3.5 first), S7a-ASV-534 (`perfection/PerfectionTrackers.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Ginger Island (+ Perfection's Golden Walnuts count and its "Ginger Island" route, deferred by S5 ASV-318 / ASV-320)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/PerfectionCounts.swift:44-47` (`goldenWalnuts`: `IslandCounter` over the `walnuts` flags, found of total, nil when the table is empty); `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionFeature.swift:194` (the provider), `:231-233` (next step "Find a Golden Walnut" while walnuts are doable); `AppShellCoordinator.swift:1191` (`.goldenWalnuts` pushes `makeGingerIslandScreen`); `Packages/IslandFeature/Sources/IslandFeature/IslandProgress.swift:58-92` (`IslandCounter`); tests `Packages/AppShell/Tests/AppShellTests/PerfectionWiringTests.swift:28` `testTheDefaultDependenciesCarryTheBundledTables` (line 37: 0 / 130; the empty loader's nil), `:59` `testGoldenWalnutsReadTheWalnutTracker` (1 / 130), `:140` `testEachOtherFeatureCategoryOpensItsTracker` (walnut entry `:153`); `Packages/PerfectionFeature/Tests/PerfectionFeatureTests/CoopPerfectionTests.swift:50` `testACoopFarmScoresEachCategoryAtTheHighestAnyOnePlayerReached` (65 / 130 shared, counted once, 26), `:69` `testASinglePlayerFarmScoresAsBefore` (6).

Replaces sprint 5's deferral (ASV-318 / ASV-320): Golden Walnuts read "Unavailable" with no tap, through iOS's nil-count form, because Android had no `walnuts` writer. ASV-580 is that writer. This follows ASV-473's pattern for Obelisks and the Golden Clock.

## Scope

- `…/perfection/PerfectionCalculator.kt`:
  - `PerfectionData` (about lines 143-169) gains a required `walnuts: List<IslandWalnut>` (ASV-580's table) loaded in `load`; no default (a default of none would read "Unavailable" with no compile error, ASV-473's reasoning).
  - `buildingCounts` (about 272-281) becomes the shared-categories flow: the `building` flags as now, plus Golden Walnuts = `IslandCounter` found of total over the farm's `walnuts` completed ids (`FarmStore.completedIds`, the host's rows: `walnuts` is shared, `farm/ProgressScope.kt:127`), through `ProgressCount.counted` (null for an empty table). It already feeds both paths: `hostCounts` (single player, about 352-368; `summary` keeps its five typed flows) and `coopSummary`'s `combine` (about 243-266, counted once outside `CoopPerfection.highest`). Rename it `sharedCounts` and update its KDoc and the class KDoc's "Golden Walnuts: null (no walnut tracker until S7)" (about 181).
- `…/perfection/PerfectionTrackers.kt`: the `PerfectionBuildings` KDoc's sentence on Golden Walnuts (about 228-229) only.
- `…/ui/perfection/PerfectionScreen.kt` `PerfectionDestinations.route` (about 83-104): `GOLDEN_WALNUTS -> IslandRoutes.island(ShellTab.Checklists)`; the route KDoc (86-89) loses "Golden Walnuts: Ginger Island, S7". The row gains its arrow and tap; the next best step "Find a Golden Walnut" opens the same route (`nextStep`'s `Category` branch).
- `NextBestStep.kt` needs no change (its candidate, about 159-160, already reads `walnutsDoable`). `CoopPerfection.kt` needs no change (its KDoc, about line 65, already says Golden Walnuts are shared and not counted per player). `ui/perfection/PerfectionRoutes.kt` is **not** edited (the Map lane's file in sprint 7): Perfection is registered on the Checklists tab only, and the island root is registered on every tab by S7a-ASV-500.

## Out of scope

- The Goal Planner's Qi's Walnut Room (S8) and the Perfection widget (S8). Any island screen (ASV-586..588).

**Files (exact, for ordering against sprint-7a's Perfection edits):** `app/src/main/java/com/pickledgames/stardewvalleyguide/perfection/PerfectionCalculator.kt`, `…/perfection/PerfectionTrackers.kt` (KDoc only), `…/ui/perfection/PerfectionScreen.kt`; tests `test/…/perfection/PerfectionCalculatorTest.kt`, `test/…/perfection/CoopPerfectionTest.kt` (out-of-ticket, see Decisions), `test/…/ui/perfection/PerfectionScreenTest.kt`, `test/…/ui/perfection/PerfectionScreenshotTest.kt` goldens that change (`perfection_{light,dark}.png`, `perfection_progress_light.png`, listed in the PR). About 250 lines.

## Acceptance criteria

- [x] `PerfectionCalculatorTest.emptyFarmCountsPerCategory` (about line 249): Golden Walnuts `ProgressCount(0, 130)`; every category tracked (no untracked kind); `trackedWeight` 100 (95 + 5); "11 of 11 categories tracked in this app". `emptyPerfectionTablesAreUnavailable` (about 347) keeps Golden Walnuts null over an empty walnut table (the empty-loader half of iOS `PerfectionWiringTests:28`).
  - Evidence: both pass (`PerfectionCalculatorTest` 36 tests, 0 failures); mutations M1 (no walnut entry), M7 (loader reads no walnuts) fail `emptyFarmCountsPerCategory`; M8 (total hard-coded 130) fails `emptyPerfectionTablesAreUnavailable`.
- [x] New, by iOS name: `goldenWalnutsReadTheWalnutTracker` (`PerfectionWiringTests:59`: one count-1 walnut ticked → 1 / 130); plus `aWalnutTickUpdatesThePerfectionSummary` (a `walnuts` write after the first emission re-emits, no rebuild), `aFarmhandReadsTheHostsWalnuts` (co-op: a walnut ticked while viewing a farmhand lands on the host's row and every player's summary reads it once), `aTickOnAnotherIslandDomainReEmitsNothingForWalnuts`.
  - Evidence: all four in `PerfectionCalculatorTest`, passing; M3 (walnuts read from `parrotUnlocks`) fails all four. Extra cases: `aWalnutWorthSeveralCountsAddsThemAll` (M2: rows counted, not `count`), `goldenWalnutsScorePerWalnutAndIgnoreSpentOnes`.
- [x] `PerfectionScreenTest`: `walnutsReadUnavailable_withNoClickAction_andObelisksAndClockOpenBuildings` (about 195) becomes `walnutsObelisksAndClockOpenTheirScreens` (Golden Walnuts "0 / 130 · 0%" and tapping it lands on `tab/Checklists/island`; overall "11 of 11 categories tracked in this app"); `eachRoutedRow_pushesItsRoute` (about 256) includes Golden Walnuts (iOS `testEachOtherFeatureCategoryOpensItsTracker`, walnut entry); `theNextStepsDestinations_followIOS` (about 299): the walnut `Category` step opens `IslandRoutes.island(ShellTab.Checklists)` (was `assertNull`, about 319).
  - Evidence: the three cases pass (`PerfectionScreenTest` 15 tests); M5 (route null) and M6 (route on the Map tab) fail all three. Added `walnutsTickedWhileOpen_recountGoldenWalnuts` (a tick while the screen is open recounts the row in place).
- [x] `CoopPerfectionTest` restated to iOS's figures: both players with walnuts summing 65 (stored once, shared) → `aCoopFarmScoresEachCategoryAtTheHighestAnyOnePlayerReached` whole percent 26, fraction 0.265, Golden Walnuts `ProgressCount(65, 130)` "counted once" (replaces `assertNull`, about 155); `aSinglePlayerFarmScoresAsBefore` 6 (fraction 0.065). The class KDoc's "tracked weight 95" paragraph (about 59-61) is removed.
  - Evidence: `CoopPerfectionTest` 6 tests pass with 26 / 0.265 / `ProgressCount(65, 130)` and 6 / 0.065; M4 (the co-op path drops the shared counts) fails `aCoopFarmScoresEachCategoryAtTheHighestAnyOnePlayerReached`.
- [x] `NextBestStepTest.walnutsAreACandidateOnlyWithGingerIsland` and `PerfectionTrackersTest`'s walnut doable cases still pass unchanged.
  - Evidence: `NextBestStepTest` 18 and `PerfectionTrackersTest` 19 pass; neither file is in the diff.
- [x] Re-recorded `perfection_*` goldens listed in the PR; no other golden changes.
  - Evidence: `perfection_light.png`, `perfection_dark.png`, `perfection_progress_light.png` (`recordRoborazziDebug` on `PerfectionScreenshotTest`); `git status` showed no other golden changed; `verifyRoborazziDebug` green over the whole suite.
- [x] Validate command green (`.claude/sprint-config.json`).
  - Evidence: see the PR body (`assembleDebug lintDebug performanceTest`, then `testDebugUnitTest verifyRoborazziDebug`, then the four Python checks) and CI `build`.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 60 iOS lines (`PerfectionCounts.swift:44-47`, `AppShellCoordinator.swift:1191`, the walnut parts of three `PerfectionWiringTests` cases and two `CoopPerfectionTests` cases); the Kotlin is mostly restated tests. | PROCESS ticket size. |
| The walnut count joins the existing shared-categories flow (renamed `sharedCounts`), not `summary`'s top-level `combine`. | ASV-473's plan decision: `summary` already uses the five-flow typed `combine`; the shared flow already feeds both the single-player and the co-op path, counted once. |
| Perfection reads the walnut ids through `FarmStore.completedIds` and `IslandCounter` over id sets, never the island source or holder. | Sprint-6b's rule for Buildings counts (ASV-473 Decisions): counts come from Room flows, never from a feature model. |
| The route is `IslandRoutes.island(ShellTab.Checklists)`, called in `PerfectionDestinations.route`; `PerfectionRoutes.kt` is not edited. | Perfection draws on the Checklists tab only; the push creates that stack's own `islandGroup` entry (ASV-586); `PerfectionRoutes.kt` is the Map lane's file this sprint. |
| Out-of-ticket edit, `test/…/perfection/CoopPerfectionTest.kt` (ASV-414's): the figures restated from the tracked weight 95 to iOS's 100 (25 → 26, 4 → 6) with walnuts at 65 / 130. No assertion is removed or weakened; the `assertNull` on Golden Walnuts becomes iOS's `ProgressCount(65, 130)`. | The two cases read the overall through the real calculator, whose tracked weight now includes Golden Walnuts (5). PROCESS "Edits outside the ticket"; ASV-473 made the same kind of edit. |
| `PerfectionData.walnuts` is `IslandTables.walnuts`; the count is `IslandCounter.of(walnuts, emptyList(), foundIds, emptySet())` through `ProgressCount.counted`. | iOS passes the Parrot unlocks too, but `found` and `total` read only the walnuts; no unlock is loaded for Perfection. |
| The walnut ids go through a private `walnutIds` flow (`FarmStore.completedIds(farmId, IslandDomains.WALNUTS).distinctUntilChanged()`), combined with the `building` ids in `sharedCounts`. | One `combine` of two flows keeps `summary`'s typed five-flow `combine` and the co-op `combine` unchanged; a write to another island domain re-emits nothing (`aTickOnAnotherIslandDomainReEmitsNothingForWalnuts`). |
| The route is not gated on the island source's load: Perfection pushes `IslandRoutes.island(ShellTab.Checklists)` always. | The island root draws its own failure row (`rememberIslandHolder`, `loadFailed`, ASV-586), so a failed island load reads there, as on the Explore hub's row. |
| No `menu.reload()` on return, unlike `FestivalsListScreen`. | The Perfection screen has no list model to reload: its summary is a live Room flow over the group's one source, and `walnutsTickedWhileOpen_recountGoldenWalnuts` shows a walnut ticked while it is open recounts the row. |

## Close-out

- **Done.** `perfection/PerfectionCalculator.kt`: `PerfectionData.walnuts` (required, loaded in `load`), `buildingCounts` renamed `sharedCounts` (Obelisks, Golden Clock and Golden Walnuts), private `walnutIds` and `walnutCount`; KDocs updated. `perfection/PerfectionTrackers.kt`: the `PerfectionBuildings` KDoc only. `ui/perfection/PerfectionScreen.kt`: `PerfectionDestinations.route` maps `GOLDEN_WALNUTS` to `IslandRoutes.island(ShellTab.Checklists)`; the row's arrow and tap and the next step "Find a Golden Walnut" follow from `route`, so no other production line changed.
- **Tests:** `PerfectionCalculatorTest` +6 (`goldenWalnutsReadTheWalnutTracker`, `aWalnutWorthSeveralCountsAddsThemAll`, `goldenWalnutsScorePerWalnutAndIgnoreSpentOnes`, `aWalnutTickUpdatesThePerfectionSummary`, `aTickOnAnotherIslandDomainReEmitsNothingForWalnuts`, `aFarmhandReadsTheHostsWalnuts`) and the 95 → 100 figures restated in the cases that divide by the tracked weight; `CoopPerfectionTest` restated to iOS's figures; `PerfectionScreenTest` +1 (`walnutsTickedWhileOpen_recountGoldenWalnuts`), `walnutsObelisksAndClockOpenTheirScreens` renamed, `eachRoutedRow_pushesItsRoute` and `theNextStepsDestinations_followIOS` extended; 3 goldens re-recorded.
- **Mutations:** 8 of 8 killed (table in the PR body); a ninth, `ProgressCount(found, total)` in place of `ProgressCount.counted`, is equivalent (`PerfectionSummary.of` re-reads every count through `counted`), so it is not listed.
- **Validate:** see PR body.

### Notes for dependent tickets

- Close-out extraction (sprint close): the progress bar is drawn by private copies (`PerfectionProgressBar` in `PerfectionScreen.kt:382`, `IslandProgressBar` in `IslandCounterCard.kt:64` on this base; the sprint review counts a third elsewhere); no copy was added here, and the extraction is the close-out's.
- Sprint 8's Perfection widget and Goal Planner Qi's Walnut Room read the same `PerfectionData.walnuts` and `sharedCounts`; the Walnut Room goal is the island counter's `qiFraction`, not Perfection's count.
- A new `PerfectionData(...)` caller must pass `walnuts` (no default): only `PerfectionData.load` constructs one today.
