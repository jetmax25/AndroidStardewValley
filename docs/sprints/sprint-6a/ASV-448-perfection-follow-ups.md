# ASV-448: Perfection follow-ups: a failed load ends in an error, not a blank group; Next best step reads in one query; the Perfection tests

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 11.6.1, 11.6.2 (second half: the seven live queries; the label strings stay S9), 11.9.4, and the `PerfectionSource.kt` part of 11.10.2 (deleted from the backlog by the sprint-6a plan; 11.6.2's first half stays as its own row).
**Parity row:** Perfection calculator (fixes on a ticked row)
**iOS reference (at `034ccf35`):** `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionFeature.swift:204-252` (the next-best-step candidates); `NextBestStepTests.swift` (iOS's cases, ported by ASV-353).

## Scope

- **11.6.1** `ui/perfection/PerfectionRoutes.kt` `PerfectionSourceHolder.source` (about lines 116–120: `flow { emit(PerfectionSource.load(…)) }.stateIn(…)`) has no `catch`: a throwing load (an unreadable table) ends the flow and the group draws nothing forever. Catch it into a failed state the screen shows (the shared load-failed message the other S4/S5 screens use, or the bar and an empty-state row; record which), and log it.
- **11.6.2 (second half)** `perfection/NextBestStep.kt` `state(farmId)` (about lines 195–209) combines `calculator.stardropStatuses`, `ShippedProgress(…).shippedIds()`, `store.completedIds(…FISH…)`, `FriendshipProgress(…).spouseId()` and `counting.museumDonations` (seven Room observers in all). Read the domains it needs through one `FarmStore.progressByDomain(farmId, domains, playerId)` (ASV-347) and derive the five inputs from that one map; the shared/per-player scope of each domain stays as `progressByDomain` resolves it.
- **11.9.4** Perfection tests:
  - `test/…/perfection/PerfectionCalculatorTest.kt` `completedItemsAreCountedPerCategory` (about lines 261–284): its KDoc says "a dish" but the test cooks none; cook one dish through the cooking write path and assert the dishes count (or fix the KDoc if iOS's case has no dish; check `testCompletedItemsAreCountedPerCategory` and record).
  - A day change on the same farm does not rebuild the summary (the source keyed on the farm id, sprint-5 lesson 3): advance the day, assert the summary flow emitted no rebuild (same instance / no reload count).
  - Next best step: a farm switch pairs each emission with its own farm (never farm A's suggestion with farm B's counts); a day change re-picks (a candidate gated by the date changes); the gain label formats with `Locale.ROOT` under a comma-decimal default locale (`NextBestStep.kt:114`, `String.format(Locale.ROOT, "%.2f", …)`).
- **11.10.2 (this part)** `perfection/PerfectionSource.kt` KDoc (about lines 22–25): the lists read and write through `PerfectionSourceListTrackers` (ASV-321), not `toggleStardrop` / `toggleShipped` directly; say so.

## Out of scope

- Moving the labels into `PerfectionText` (11.6.2 first half, S9). The overall card type sizes (11.6.3, S9). Co-op counts (ASV-414) and the Obelisks / Golden Clock counts (6b ASV-473), which follow this ticket in the same files.

**Files:** `…/ui/perfection/PerfectionRoutes.kt`, `…/perfection/NextBestStep.kt`, `…/perfection/PerfectionSource.kt` (KDoc), tests `test/…/perfection/{PerfectionCalculatorTest,NextBestStepTest,PerfectionSourceTest}.kt` (whichever hold these cases), `test/…/ui/perfection/PerfectionScreenTest.kt` (the failed-load case). About 220 lines.

## Acceptance criteria

- [ ] `PerfectionScreenTest.aLoadThatThrows_showsTheFailureNotABlankGroup` (a `GuideData` whose Perfection table throws): the failure shows; fails on the old holder (recorded).
- [ ] `NextBestStepTest.readsItsDomainsInOneQuery` (a counting `TrackerProgressDao` or a spy on `observeDomains`): one observer per farm; the existing `NextBestStepTest` cases green and unchanged.
- [ ] The 11.9.4 cases pass; each is shown to fail on a broken version (recorded per case): `PerfectionCalculatorTest.completedItemsAreCountedPerCategory` (now cooks a dish, or its KDoc fixed, recorded); new `PerfectionSourceTest.aDayChange_doesNotRebuildTheSummary`; new `NextBestStepTest.aFarmSwitch_pairsEachSuggestionWithItsOwnFarm`, `NextBestStepTest.aDayChange_rePicksTheSuggestion`, `NextBestStepTest.theGainLabel_usesLocaleRoot_underACommaDecimalLocale`.
- [ ] No golden changes. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
