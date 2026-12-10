# ASV-573: Build the Skull Cavern planner model: counts, luck, the estimate card and Qi's targets

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-572 (`caveguide/SkullCavernRunPlanner.kt`, `SkullCavernProgress.kt`), ASV-562 (`caveguide/MinesProgress.kt`: the deepest floor for the locked banner) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/SkullCavernViewModel.swift:1-326` (`listID` `caveGuide.qiTargets` :42, placeholder "Search targets", screen name "Skull Cavern", `lockedBannerText` "Reach the bottom of the Mines for the Skull Key" :45 (shown while the deepest Mines floor is under 120, with the Skull Key's "Open Skull Key"), `countRange` 0…999 :47 (the screen clamps; the stored kit is clamped on read), section titles "Luck today", "Qi targets", "Facts"; `itemIDs` :53 staircase `(BC)71`, cherry bomb `(O)286`, bomb `(O)287`, mega bomb `(O)288`, food none; count rows with "Open <name>"; the estimate card :84-88 ("Estimate", "An app heuristic, not game data", "How this is estimated", the disclosure text, label "Estimate: Floor 14"); `reload` :183; `resolve` :206; `setCount` :213 / `increment` / `decrement` :227-228; `setLuck` :231; `badge` "On track", "Stretch", "Short" :249-253; `luckLabel` from the rules' tier labels :257-263 ("Very lucky day" … "Very unlucky day"); `breakdown` :283-296 (the engine's lines rewritten with the luck's label and without a "÷ 0" line); `card` :298-312 ("Floor N"; "Pack at least N servings of food for this depth"); `qiRow` :314-325 ("Floor 25 · Quest · <reward>", "Special order", "Dangerous", "N days"); the Qi list menu has the Sort section only). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/SkullCavernScreenTests.swift:82` `testTheDemoKitShowsFloor14WithItsBreakdownAndShortBadges`, `:100` `testEachStepperUpdatesTheEstimateAndBreakdownText`, `:136` `testTheQiBadgesFollowTheSteppers`, `:159` `testCountsClampAtTheScreenSoNoSaturatedFigureIsShown`, `:180` `testTheLockedBannerShowsAtDeepest119AndHidesAt120`, `:203` `testTheEstimateTitleAndTheHeuristicDisclosureAreInTheOutputModel`, `:238` `testTheKitPersistsPerFarmAndLuckResetsOnTheDayAdvance`, `:271` `testTheLuckPickerOffersTheFiveTiersInTheTablesWords`, `:284` `testTheBreakdownNamesEachLuckTierByItsLabel`, `:305` `testAMissingPlannerTablePlansWithNoWeightsAndShowsNoZeroDivisor`, `:336` `testASearchWithNoTargetShowsTheSharedNoMatchesStateAndItsTapClearsTheSearch`, `:353` `testEachExplosiveAndStaircaseLabelOpensItsItem`, `:364` `testTheQiListSortsAndSearchesUnderItsListID`, `:389` `testAToZOrdersByName`, `:406` `testFactsAreTheRulesTables`; setup `:1-57` (the demo kit).

## Scope

- `…/caveguide/SkullCavernModel.kt` (new): one `StateFlow` of the screen state (count rows, luck choices and text, the estimate card with its breakdown and food warning, Qi rows with badges, facts, the locked banner, the Qi empty state) from `SkullCavernProgress.observe()`, `MinesProgress.observe()` and the display options under `caveGuide.qiTargets` (`ListDisplayOptionsMenu` with the Sort section only); writes `setCount` / `increment` / `decrement` through `SkullCavernProgress.update` (a fresh read under its lock, clamped to 0…999), `setLuck`; `open(row)` and `openItem` through the screen's `openItem`. The Qi search matches title and subtitle (`StardewListSearch`); a blank search filters nothing. Strings are iOS's English.

## Out of scope

- The screen (ASV-574).

**Files:** new `…/caveguide/SkullCavernModel.kt`; test `test/…/caveguide/SkullCavernModelTest.kt` (new). About 560 lines.

## Acceptance criteria

- [ ] `SkullCavernModelTest` ports by name, with iOS's figures and strings: `theDemoKitShowsFloor14WithItsBreakdownAndShortBadges` (the five breakdown lines exactly, "Pack at least 2 servings of food for this depth", the three Skull Cavern targets with "Short", "Floor 25 · Quest · 10,000g, sent by mail the next day"), `eachStepperUpdatesTheEstimateAndBreakdownText`, `theQiBadgesFollowTheSteppers`, `countsClampAtTheScreenSoNoSaturatedFigureIsShown` (5000 bombs store 999; a stored kit of `Long.MAX_VALUE` reads 999 in every row and "Floor 3330", no huge figure shown), `theLockedBannerShowsAtDeepest119AndHidesAt120` (the Skull Key opens `(UNSOURCED)SkullKey`), `theEstimateTitleAndTheHeuristicDisclosureAreInTheOutputModel`, `theKitPersistsPerFarmAndLuckResetsOnTheDayAdvance` (the kit text and luck flags land in `skullCavern` / `skullLuck` of the farm's row; iOS's "not through the check-off store" assertions are not ported, see Decisions), `theLuckPickerOffersTheFiveTiersInTheTablesWords`, `theBreakdownNamesEachLuckTierByItsLabel`, `aMissingPlannerTablePlansWithNoWeightsAndShowsNoZeroDivisor`, `aSearchWithNoTargetShowsTheSharedNoMatchesStateAndItsTapClearsTheSearch`, `eachExplosiveAndStaircaseLabelOpensItsItem`, `theQiListSortsAndSearchesUnderItsListId`, `aToZOrdersByName`, `factsAreTheRulesTables`.
- [ ] Every test here that advances the day calls `DailyDomainRegistrations.registerAll()` first (`farm/DailyDomainRegistrations.kt:16`; as `DailyDomainRegistrationsTest` does), so `FarmStore.advanceDay` knows `minesPrep` and `skullLuck` as daily domains.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Re-budgeted: about 630 iOS lines (`SkullCavernViewModel.swift` 326, fifteen cases about 290, the demo-kit setup about 15), because the cases are the model's output strings and moving some to the screen ticket would put a model behaviour in a `ui` ticket already at its budget. | Budget rule. |
| The edit-store assertions of `testTheKitPersistsPerFarmAndLuckResetsOnTheDayAdvance` (the kit and luck skip the check-off store) are not ported. | No check-off hook until S8 (BACKLOG 8.3.6, 10.5.1). |
| "Pack at least N servings" prints N with no grouping: N is at most 450 at the 0…999 clamp. | iOS interpolates an `Int` in a localized string; under 1,000 there is no separator to match. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
