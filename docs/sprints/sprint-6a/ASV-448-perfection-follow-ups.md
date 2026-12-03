# ASV-448: Perfection follow-ups: a failed load ends in an error, not a blank group; Next best step reads in one query; the Perfection tests

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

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

- [x] `PerfectionScreenTest.aLoadThatThrows_showsTheFailureNotABlankGroup` (a `GuideData` whose Perfection table throws): the failure shows; fails on the old holder (recorded).
- [x] `NextBestStepTest.readsItsDomainsInOneQuery` (a counting `TrackerProgressDao` or a spy on `observeDomains`): one observer per farm; the existing `NextBestStepTest` cases green and unchanged.
- [x] The 11.9.4 cases pass; each is shown to fail on a broken version (recorded per case): `PerfectionCalculatorTest.completedItemsAreCountedPerCategory` (now cooks a dish, or its KDoc fixed, recorded); new `PerfectionSourceTest.aDayChange_doesNotRebuildTheSummary`; new `NextBestStepTest.aFarmSwitch_pairsEachSuggestionWithItsOwnFarm`, `NextBestStepTest.aDayChange_rePicksTheSuggestion`, `NextBestStepTest.theGainLabel_usesLocaleRoot_underACommaDecimalLocale`.
- [x] No golden changes. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| **Edit outside the ticket (BACKLOG 11.0.1, The Developer's decision of 2026-12-03, "Match iOS"):** `perfection/PerfectionCalculator.kt` `summary` now counts the Community Center row over the **standard** bundle set on every farm, a remixed one included (`standardBundles(farm)`: `CommunityCenterRooms.rooms` read with `remixedBundles = false`). `PerfectionCalculatorTest.aRemixedFarmCountsItsRemixedBundleSet` (ASV-318, which pinned the old behaviour) is replaced by `aRemixedFarmCountsTheStandardBundleSet`; `PerfectionSourceTest.turningRemixedBundlesOnRecountsTheCommunityCenter` by `turningRemixedBundlesOn_keepsCountingTheStandardSet`. | iOS `PerfectionProgressCalculator.otherGoals()` reads `communityCenterService.rooms().flatMap(\.bundles)` (`Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionProgress.swift:231-240`); `SDCommunityCenterService.rooms()` lists the farm's seeded rooms (`StardewValleyGuide/StardewValleyGuide/SwiftData/SDCommunityCenterService.swift:24-28`), and the seed holds the standard bundles only (`ContentFarmSeeder.swift:47-55`, `content.bundles().filter(\.isStandard)`), at `034ccf35`. A standard bundle's rows are `ccStandard` on either set, so one ticked on the remixed screen counts, as on iOS's standard records; a remixed-only bundle (`ccRemixed`) never does. Recorded here, not in `docs/parity/DECISIONS.md` (LANES "Single-writer hotspots": DECISIONS has no S6 editor; the impl template forbids it): it is parity, not a deliberate difference. BACKLOG 11.0.1 marked resolved. |
| `PerfectionSource.summaryKey` is keyed on the farm id alone (was id + Remixed Bundles). | With the standard set on every farm no setting changes the summary; LANES rule 3 keys a source on the farm id, so a day change, a rename or a settings change never rebuilds it. |
| 11.6.1: the failed load shows **the bar and one centred row** "Perfection could not be loaded." (`StardewCenteredRow`, tag `perfection.loadFailed`), not a shared message. | There is no shared load-failed string across S4/S5 screens: Today's "Today could not be loaded." is Today's own, and the Perfection lists draw the bar alone. The centred row follows Today's form (Android-only text, no iOS counterpart: iOS loads its tables synchronously). The holder logs with `Log.e("PerfectionSource", …)`. |
| Edit outside the Files line: `ui/perfection/PerfectionScreen.kt` (the failure row, its string and tag; the screen reads the holder once, `rememberPerfectionHolder` now `internal`). | The failure must be drawn by the screen; reading `source` and `loadFailed` through two holder lookups broke `aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain` (A14: the group entry is read once), so both come from one remembered holder. ASV-413 edits this file next (bar lines). |
| Edit outside the Files line: `perfection/PerfectionCounting.kt` (companion `countedFishIds`, `museumDonationIds`, `count`, used by both the counting flows and `NextBestStepFeed`). | One fact, one place: the feed now derives the fish and museum counts from the one query's map with the very id lists `fishCaught` / `museumDonations` use. LANES names ASV-448 the first editor of this file (then ASV-441, ASV-414). |
| `NextBestStepFeed` keeps its `calculator` parameter (it reads `calculator.data.stardrops`). | The existing `NextBestStepTest` cases build it as `NextBestStepFeed(store, guideData, calculator)` and stay unchanged (criterion 2). |
| `completedItemsAreCountedPerCategory` now cooks a dish (through `CookingModel.toggle`, the Cooking list's write path) and asserts cooking 1 / 81; the KDoc keeps "a dish". | iOS `testCompletedItemsAreCountedPerCategory` (`PerfectionProgressTests.swift:100-116`) cooks dish 3 and asserts cooking 1 / 4. |
| `readsItsDomainsInOneQuery` counts reads with a Room query callback on a database of its own, not a counting `TrackerProgressDao`. | `TrackerProgressDao` is an abstract class with protected abstract members, and ASV-405 adds methods to it: a hand-written spy would break on that merge. The callback counts what Room actually runs. |

## Close-out

Done. Files: `…/ui/perfection/PerfectionRoutes.kt` (holder `catch` + log + `loadFailed`), `…/ui/perfection/PerfectionScreen.kt` (failure row; outside Files, recorded), `…/perfection/NextBestStep.kt` (`NextBestStepFeed.state` over one `progressByDomain`), `…/perfection/PerfectionSource.kt` (KDoc 11.10.2; key on the farm id), `…/perfection/PerfectionCalculator.kt` and `…/perfection/PerfectionCounting.kt` (11.0.1 and the shared id lists; recorded), tests `test/…/perfection/{PerfectionCalculatorTest,NextBestStepTest,PerfectionSourceTest}.kt`, `test/…/ui/perfection/PerfectionScreenTest.kt`, `docs/sprints/BACKLOG.md` (11.0.1 resolved).

Each new or changed case was run against a broken build (sources restored after each run):
- `aLoadThatThrows_showsTheFailureNotABlankGroup`: holder without `.catch` → `ComposeTimeoutException` (no failure row ever drawn).
- `readsItsDomainsInOneQuery`: `master`'s seven-flow `NextBestStepFeed` → fails, the callback saw several `domain = ?` single-domain reads and no `domain IN (…)`.
- `completedItemsAreCountedPerCategory`: `dishesCooked` over a wrong domain → fails at the cooking 1 / 81 assertion.
- `aDayChange_doesNotRebuildTheSummary`: `summaryKey = farm` (no id key) → fails, the summary emitted again after Next day.
- `aFarmSwitch_pairsEachSuggestionWithItsOwnFarm`: the next step combining `keyedSummary.filterNotNull()` (no own-farm filter) → fails, B's summary paired with A's fish ("Catch a <A's fish>") was emitted.
- `aDayChange_rePicksTheSuggestion`: the farm flow deduplicated by id inside the next-step combine → times out waiting for the summer fish.
- `theGainLabel_usesLocaleRoot_underACommaDecimalLocale`: `String.format("%.2f", …)` without `Locale.ROOT` → "+0,32%".
- `aRemixedFarmCountsTheStandardBundleSet`: `communityCenter.rooms(farm)` (the farm's own set) → fails (remixed set's count).
All restored: the perfection tests (118) pass.

