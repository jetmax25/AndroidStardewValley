# ASV-589: Count Perfection's Golden Walnuts, and open Ginger Island from them

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-580 (`IslandCounter`, `IslandDomains`, `IslandTables`), ASV-586 (the island root behind the route), S7a-ASV-500 (`ui/island/IslandRoutes.kt`'s `island(tab)`), S7a-ASV-536 (`perfection/PerfectionCalculator.kt`, `ui/perfection/PerfectionScreen.kt`, `PerfectionScreenTest`: BACKLOG 13.4.4, 14.3.5 first), S7a-ASV-534 (`perfection/PerfectionTrackers.kt`) |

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

- [ ] `PerfectionCalculatorTest.emptyFarmCountsPerCategory` (about line 249): Golden Walnuts `ProgressCount(0, 130)`; every category tracked (no untracked kind); `trackedWeight` 100 (95 + 5); "11 of 11 categories tracked in this app". `emptyPerfectionTablesAreUnavailable` (about 347) keeps Golden Walnuts null over an empty walnut table (the empty-loader half of iOS `PerfectionWiringTests:28`).
- [ ] New, by iOS name: `goldenWalnutsReadTheWalnutTracker` (`PerfectionWiringTests:59`: one count-1 walnut ticked → 1 / 130); plus `aWalnutTickUpdatesThePerfectionSummary` (a `walnuts` write after the first emission re-emits, no rebuild), `aFarmhandReadsTheHostsWalnuts` (co-op: a walnut ticked while viewing a farmhand lands on the host's row and every player's summary reads it once), `aTickOnAnotherIslandDomainReEmitsNothingForWalnuts`.
- [ ] `PerfectionScreenTest`: `walnutsReadUnavailable_withNoClickAction_andObelisksAndClockOpenBuildings` (about 195) becomes `walnutsObelisksAndClockOpenTheirScreens` (Golden Walnuts "0 / 130 · 0%" and tapping it lands on `tab/Checklists/island`; overall "11 of 11 categories tracked in this app"); `eachRoutedRow_pushesItsRoute` (about 256) includes Golden Walnuts (iOS `testEachOtherFeatureCategoryOpensItsTracker`, walnut entry); `theNextStepsDestinations_followIOS` (about 299): the walnut `Category` step opens `IslandRoutes.island(ShellTab.Checklists)` (was `assertNull`, about 319).
- [ ] `CoopPerfectionTest` restated to iOS's figures: both players with walnuts summing 65 (stored once, shared) → `aCoopFarmScoresEachCategoryAtTheHighestAnyOnePlayerReached` whole percent 26, fraction 0.265, Golden Walnuts `ProgressCount(65, 130)` "counted once" (replaces `assertNull`, about 155); `aSinglePlayerFarmScoresAsBefore` 6 (fraction 0.065). The class KDoc's "tracked weight 95" paragraph (about 59-61) is removed.
- [ ] `NextBestStepTest.walnutsAreACandidateOnlyWithGingerIsland` and `PerfectionTrackersTest`'s walnut doable cases still pass unchanged.
- [ ] Re-recorded `perfection_*` goldens listed in the PR; no other golden changes.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 60 iOS lines (`PerfectionCounts.swift:44-47`, `AppShellCoordinator.swift:1191`, the walnut parts of three `PerfectionWiringTests` cases and two `CoopPerfectionTests` cases); the Kotlin is mostly restated tests. | PROCESS ticket size. |
| The walnut count joins the existing shared-categories flow (renamed `sharedCounts`), not `summary`'s top-level `combine`. | ASV-473's plan decision: `summary` already uses the five-flow typed `combine`; the shared flow already feeds both the single-player and the co-op path, counted once. |
| Perfection reads the walnut ids through `FarmStore.completedIds` and `IslandCounter` over id sets, never the island source or holder. | Sprint-6b's rule for Buildings counts (ASV-473 Decisions): counts come from Room flows, never from a feature model. |
| The route is `IslandRoutes.island(ShellTab.Checklists)`, called in `PerfectionDestinations.route`; `PerfectionRoutes.kt` is not edited. | Perfection draws on the Checklists tab only; the push creates that stack's own `islandGroup` entry (ASV-586); `PerfectionRoutes.kt` is the Map lane's file this sprint. |
| Out-of-ticket edit, `test/…/perfection/CoopPerfectionTest.kt` (ASV-414's): the figures restated from the tracked weight 95 to iOS's 100 (25 → 26, 4 → 6) with walnuts at 65 / 130. No assertion is removed or weakened; the `assertNull` on Golden Walnuts becomes iOS's `ProgressCount(65, 130)`. | The two cases read the overall through the real calculator, whose tracked weight now includes Golden Walnuts (5). PROCESS "Edits outside the ticket"; ASV-473 made the same kind of edit. |

## Close-out

(filled at close)
