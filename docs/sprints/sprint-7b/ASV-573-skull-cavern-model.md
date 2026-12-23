# ASV-573: Build the Skull Cavern planner model: counts, luck, the estimate card and Qi's targets

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-572 (`caveguide/SkullCavernRunPlanner.kt`, `SkullCavernProgress.kt`), ASV-562 (`caveguide/MinesProgress.kt`: the deepest floor for the locked banner) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/SkullCavernViewModel.swift:1-326` (`listID` `caveGuide.qiTargets` :42, placeholder "Search targets", screen name "Skull Cavern", `lockedBannerText` "Reach the bottom of the Mines for the Skull Key" :45 (shown while the deepest Mines floor is under 120, with the Skull Key's "Open Skull Key"), `countRange` 0…999 :47 (the screen clamps; the stored kit is clamped on read), section titles "Luck today", "Qi targets", "Facts"; `itemIDs` :53 staircase `(BC)71`, cherry bomb `(O)286`, bomb `(O)287`, mega bomb `(O)288`, food none; count rows with "Open <name>"; the estimate card :84-88 ("Estimate", "An app heuristic, not game data", "How this is estimated", the disclosure text, label "Estimate: Floor 14"); `reload` :183; `resolve` :206; `setCount` :213 / `increment` / `decrement` :227-228; `setLuck` :231; `badge` "On track", "Stretch", "Short" :249-253; `luckLabel` from the rules' tier labels :257-263 ("Very lucky day" … "Very unlucky day"); `breakdown` :283-296 (the engine's lines rewritten with the luck's label and without a "÷ 0" line); `card` :298-312 ("Floor N"; "Pack at least N servings of food for this depth"); `qiRow` :314-325 ("Floor 25 · Quest · <reward>", "Special order", "Dangerous", "N days"); the Qi list menu has the Sort section only). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/SkullCavernScreenTests.swift:82` `testTheDemoKitShowsFloor14WithItsBreakdownAndShortBadges`, `:100` `testEachStepperUpdatesTheEstimateAndBreakdownText`, `:136` `testTheQiBadgesFollowTheSteppers`, `:159` `testCountsClampAtTheScreenSoNoSaturatedFigureIsShown`, `:180` `testTheLockedBannerShowsAtDeepest119AndHidesAt120`, `:203` `testTheEstimateTitleAndTheHeuristicDisclosureAreInTheOutputModel`, `:238` `testTheKitPersistsPerFarmAndLuckResetsOnTheDayAdvance`, `:271` `testTheLuckPickerOffersTheFiveTiersInTheTablesWords`, `:284` `testTheBreakdownNamesEachLuckTierByItsLabel`, `:305` `testAMissingPlannerTablePlansWithNoWeightsAndShowsNoZeroDivisor`, `:336` `testASearchWithNoTargetShowsTheSharedNoMatchesStateAndItsTapClearsTheSearch`, `:353` `testEachExplosiveAndStaircaseLabelOpensItsItem`, `:364` `testTheQiListSortsAndSearchesUnderItsListID`, `:389` `testAToZOrdersByName`, `:406` `testFactsAreTheRulesTables`; setup `:1-57` (the demo kit).

## Scope

- `…/caveguide/SkullCavernModel.kt` (new): one `StateFlow` of the screen state (count rows, luck choices and text, the estimate card with its breakdown and food warning, Qi rows with badges, facts, the locked banner, the Qi empty state) from `SkullCavernProgress.observe()`, `MinesProgress.observe()` and the display options under `caveGuide.qiTargets` (`ListDisplayOptionsMenu` with the Sort section only); writes `setCount` / `increment` / `decrement` through `SkullCavernProgress.update` (a fresh read under its lock, clamped to 0…999), `setLuck`; `open(row)` and `openItem` through the screen's `openItem`. The Qi search matches title and subtitle (`StardewListSearch`); a blank search filters nothing. Strings are iOS's English.

## Out of scope

- The screen (ASV-574).

**Files:** new `…/caveguide/SkullCavernModel.kt`; test `test/…/caveguide/SkullCavernModelTest.kt` (new). About 560 lines.

## Acceptance criteria

- [x] `SkullCavernModelTest` ports by name, with iOS's figures and strings: `theDemoKitShowsFloor14WithItsBreakdownAndShortBadges` (the five breakdown lines exactly, "Pack at least 2 servings of food for this depth", the three Skull Cavern targets with "Short", "Floor 25 · Quest · 10,000g, sent by mail the next day"), `eachStepperUpdatesTheEstimateAndBreakdownText`, `theQiBadgesFollowTheSteppers`, `countsClampAtTheScreenSoNoSaturatedFigureIsShown` (5000 bombs store 999; a stored kit of `Long.MAX_VALUE` reads 999 in every row and "Floor 3330", no huge figure shown), `theLockedBannerShowsAtDeepest119AndHidesAt120` (the Skull Key opens `(UNSOURCED)SkullKey`), `theEstimateTitleAndTheHeuristicDisclosureAreInTheOutputModel`, `theKitPersistsPerFarmAndLuckResetsOnTheDayAdvance` (the kit text and luck flags land in `skullCavern` / `skullLuck` of the farm's row; iOS's "not through the check-off store" assertions are not ported, see Decisions), `theLuckPickerOffersTheFiveTiersInTheTablesWords`, `theBreakdownNamesEachLuckTierByItsLabel`, `aMissingPlannerTablePlansWithNoWeightsAndShowsNoZeroDivisor`, `aSearchWithNoTargetShowsTheSharedNoMatchesStateAndItsTapClearsTheSearch`, `eachExplosiveAndStaircaseLabelOpensItsItem`, `theQiListSortsAndSearchesUnderItsListId`, `aToZOrdersByName`, `factsAreTheRulesTables`. Evidence: `testDebugUnitTest --tests '*SkullCavernModelTest*'` → 17 tests (these 15 and two of Android's), 0 failures; 15 of 15 mutants killed (Close-out).
- [x] Every test here that advances the day calls `DailyDomainRegistrations.registerAll()` first (`farm/DailyDomainRegistrations.kt:16`; as `DailyDomainRegistrationsTest` does), so `FarmStore.advanceDay` knows `minesPrep` and `skullLuck` as daily domains. Evidence: the one test that advances the day, `theKitPersistsPerFarmAndLuckResetsOnTheDayAdvance`, calls it on its first line.
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: Close-out table.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Re-budgeted: about 630 iOS lines (`SkullCavernViewModel.swift` 326, fifteen cases about 290, the demo-kit setup about 15), because the cases are the model's output strings and moving some to the screen ticket would put a model behaviour in a `ui` ticket already at its budget. | Budget rule. |
| The edit-store assertions of `testTheKitPersistsPerFarmAndLuckResetsOnTheDayAdvance` (the kit and luck skip the check-off store) are not ported. | No check-off hook until S8 (BACKLOG 8.3.6, 10.5.1). |
| "Pack at least N servings" prints N with no grouping: N is at most 450 at the 0…999 clamp. | iOS interpolates an `Int` in a localized string; under 1,000 there is no separator to match. |
| A stepper (`setCount`, `increment`, `decrement`) writes through `SkullCavernProgress.update`, changing only its count in the kit read under the per-farm lock; iOS builds the next kit from the drawn `kit` and writes it whole (luck included). | iOS reloads synchronously, so its drawn kit is the stored one; here the state lands through a flow, so a kit built from the drawn state could write a stale luck over today's (or over "Next day"'s reset) and two quick taps would step once (sprint's fresh-read rule; MinesHomeModel's `stepUp`). Tested by `aStepperTapNeverResetsTodaysLuck`. |
| A missing `SkullCavernPlannerConstants` plans with an empty table (no weights, no divisors), not `!!` as ASV-572's note put it. | iOS `init` falls back to empty constants, and `aMissingPlannerTablePlansWithNoWeightsAndShowsNoZeroDivisor` needs it. |
| The constructor is `SkullCavernModel(tables, store, farmId, player, displayOptions, scope, openItem)`; the model is keyed on its farm id (A13), so iOS's farm switch is a model per farm in the tests. | The ASV-564 `MinesHomeModel` pattern, `player` after `farmId` as dispatched. |
| Counts are `Long` (`setCount(count, value: Long)`, `CountRow.value`, `EstimateCard.estimatedFloor`); `COUNT_RANGE` is `0L..999L`. | ASV-572's `RunKit` and `RunEstimate` are `Long` (Swift's 64-bit `Int`). |
| `luckChoices`, `skullKey` and `facts` are values on the model, not in the state; `luckText` is in the state. | They come from the tables alone (iOS computes them from `dependencies`); luck text follows the stored kit. |
| A–Z is a stable sort on the title by UTF-16 code units (Kotlin `String` order; the same order as iOS's for the table's titles), ties in the table's order. | iOS sorts by `(title, offset)` with Swift's `String <`, not a localized compare (unlike the prep list's `localizedCaseInsensitiveCompare`). |
| The Qi search uses `StardewListSearch` on the title or the subtitle (case and diacritics folded); iOS uses `localizedCaseInsensitiveContains`, which keeps diacritics. | The ticket's Scope names `StardewListSearch` (the one search of every Android list); no shipped target has a diacritic. |
| iOS's rendered cases (`testActivatingEachRootRowPushesItsOwnScreen`, `testTheRenderedCardLabelsTheFigure`, `testACountRowIsOneAdjustableElementWithItsOpenAction`, `testTheBannerIsOneElementWithOpenSkullKey`) are not ported here. | They host SwiftUI views: the screen's (ASV-574). |

## Close-out

Commands (Mac, JDK 21, `--no-daemon -Xmx4g`, base `origin/master` `aff4b364`):

| Command | Result |
|---|---|
| `./gradlew assembleDebug lintDebug performanceTest` | `BUILD SUCCESSFUL in 2m 16s` (lint: nothing new beyond the baseline) |
| `./gradlew testDebugUnitTest verifyRoborazziDebug` | `BUILD SUCCESSFUL in 9m 23s`; 429 classes, 4231 tests, 0 failures, 0 errors |
| `python3 tools/check_reference_data.py` | `Reference data ok.` |
| `python3 scripts/check_item_images.py` | `missing 0` |
| `python3 tools/sync_ios_content.py --check` | `guidedata check ok: 79 files match MANIFEST.json` |
| `python3 tools/build_v4_id_map.py --check` | `v4 id map and seed databases up to date` |

- **Done.** `caveguide/SkullCavernModel.kt`: `SkullCavernState` (`isLoaded`, clamped `kit`, `lockedBanner`, `countRows`, `luckText`, `estimate`, `qiRows`, `qiEmptyState`, `search`, `options`) and `SkullCavernModel` (`state: StateFlow` from one `combine` of `SkullCavernProgress.observe()`, `MinesProgress.observe()`, the menu's options and `search`; `menu` with the Sort section only under `caveGuide.qiTargets`; `luckChoices`, `skullKey`, `facts`; `setCount` / `increment` / `decrement` through `SkullCavernProgress.update`, `setLuck`; `resolve`, `open`, `openItem`; `CountRow`, `LuckChoice`, `SkullKey`, `EstimateCard`, `QiRow`; the iOS strings as constants and `breakdown`, `qiRow`, `badge`, `luckLabel`, `clamped` in the companion).
- **Tests added.** `SkullCavernModelTest` (17): the fifteen iOS names in the first acceptance box, and Android's `theStateIsNotLoadedUntilTheFarmsRowsAreRead` (the loading state: a scope whose dispatcher has not run holds `isLoaded = false` and no rows) and `aStepperTapNeverResetsTodaysLuck` (steppers on a model whose state never loaded keep today's luck and step from the stored count; on a live model every stepper keeps "Unlucky day"). No screenshots (logic layer).
- **Mutations** (each applied alone by a scratch script outside the repo, `SkullCavernModelTest` run, the file restored and compared byte for byte; 15 of 15 killed):

  | # | Mutation | Killed by |
  |---|---|---|
  | M1 | `setCount` writes the drawn kit whole (`setLastKit(state.value.kit …)`) | `aStepperTapNeverResetsTodaysLuck` (luck and counts lost) |
  | M2 | `increment` steps from the drawn count | `aStepperTapNeverResetsTodaysLuck` (two taps stepped once) |
  | M3 | a stored kit is not clamped on read | `countsClampAtTheScreenSoNoSaturatedFigureIsShown` |
  | M4 | `setCount` does not clamp | `countsClampAtTheScreenSoNoSaturatedFigureIsShown` ("the stored kit is not clamped", 5000) |
  | M5 | the divisor line keeps the raw tier name | `theDemoKitShowsFloor14…`, `theBreakdownNamesEachLuckTierByItsLabel`, `eachStepperUpdates…` |
  | M6 | the Explosives line kept without weights | `aMissingPlannerTablePlansWithNoWeightsAndShowsNoZeroDivisor` |
  | M7 | the banner hides from 119 | `theLockedBannerShowsAtDeepest119AndHidesAt120` |
  | M8 | the search matches the title only | `theQiListSortsAndSearchesUnderItsListId` ("the subtitle is searched") |
  | M9 | A–Z ignored | `aToZOrdersByName` |
  | M10 | the first state claims loaded | `theStateIsNotLoadedUntilTheFarmsRowsAreRead`, `aStepperTapNeverResetsTodaysLuck` |
  | M11 | the menu shows the Completed section | `theQiListSortsAndSearchesUnderItsListId` |
  | M12 | No matches does not clear the search | `aSearchWithNoTargetShowsTheSharedNoMatchesStateAndItsTapClearsTheSearch` |
  | M13 | the luck label is the raw tier | `theDemoKitShowsFloor14…` and the luck cases |
  | M14 | food opens its title | `eachExplosiveAndStaircaseLabelOpensItsItem` ("food opens nothing") |
  | M15 | "On track" reads "Stretch" | `theQiBadgesFollowTheSteppers` |

  M3 and M7 fail through the test's `settled()` wait (the state never matches the store: an unclamped kit, a banner at 120) rather than at a later assertion line.
- **A19.** The merge-base diff lists the ticket's two Files and this ticket file only.

### Notes for dependent tickets

- **ASV-574 (screen):** build `SkullCavernModel(tables, store, farmId, player = ChecklistPlayer(coop), displayOptions, scope, openItem)` on `rememberKeyedScope(farmId, …)` (A14; `state` uses `SharingStarted.Eagerly`); draw the header alone while `!state.isLoaded`; run `setCount` / `increment` / `decrement` / `setLuck` through `launchEdit`; the stepper's bounds are `SkullCavernModel.COUNT_RANGE`; the search field writes `model.search`, the empty state's tap calls `resolve`; the menu is `model.menu` (Sort only); the banner's chip is `model.skullKey` ("Open Skull Key" is `"Open ${key.name}"`); a count row's one-stop semantics use `title`, `value` and `actionNames`, its tap `open(row)`; the card's figure reads `estimate.accessibilityLabel` with `caption` as its value. iOS's four rendered cases (listed in Decisions) are the screen's to port.
- **ASV-590:** this ticket adds no lock: writes go through `SkullCavernProgress.lockFor` and `MinesProgress` only.
- Nothing left.
