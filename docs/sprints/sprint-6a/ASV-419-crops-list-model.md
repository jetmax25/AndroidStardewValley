# ASV-419: Port the Crops list model

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-415, ASV-418 |

**Parity row:** `docs/parity/MATRIX.md` → Crops (fruit trees, list)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/CropsViewModel.swift:6-133` (`CropSort` in-game / alphabetical / price / growth / goldPerDay over the table's base price, summed growth days and **table** `goldPerDay`, a missing value counting as 0; ties A–Z in both directions, `highFirst` flips; `followFarmSeason` :69-74; the "plantable now" cut :76-96 while the season filter is the farm's season, a crop whose `lastSafePlantingDay` with no modifiers is before the farm's day is hidden unless `showsTooLate`; `giantOnly`; `regrowingOnly` :45, :82; `fruitTreeRows` :109-115 by season, none while a crop-only filter is on), `CropsListViewController.swift:46-62` (list id `crops` :46, extras `order` = `high`, `tooLate`, `giant`, `regrowing` = `on`), `:75-79` (custom sorts "Price", "Time", "Gold/Day"), `:168-221` (the sheet's sections: Season "All seasons" / four seasons; "Too late to plant" Hide / Show only while the cut applies; "Giant crops" All crops / Giant only; "Regrowing" All crops / Regrowing only), `:225-256` ("My plantings" row, subtitle "N growing" counting every planting not marked Harvested; hidden while a search is on), `:288-337` (row figures: seed price, sell price, days "10 (3)" for a regrowing crop, "X/day" only under Gold/Day, "Last safe day: N" on the farm's season; a missing figure is left out, never 0; fruit-tree figures: seasons, days to mature, sapling price); tests `CropSortOrderTests.swift`, `CropsDisplayOptionsTests.swift`, `CropsPlanningTests.swift`, `CropsFeatureTests.swift`.

## Scope

- `…/crops/CropsRows.kt`: `FruitTreeRow` typed from `FruitTrees.json` with `GuideData.typedTable` (crops are `GuideData.crops()`, `guidedata/GuideData.kt:56`).
- `…/crops/CropsListModel.kt`: the sort, direction, extras and season rules above over `ListDisplayOptionsStore` under list id `crops` (written into the id record by ASV-400); the season is session state, never stored, following the farm's season until changed (`testTheSeasonIsNotStored`, `testTheSeasonDefaultFollowsAFarmSeasonChange`); crop rows with their figures, fruit-tree rows, the "N growing" count from `PlantingsStore` (ASV-418). Loads keyed on the farm id and its season (DECISIONS A13; LANES rule 3). Regrowing = `regrowthDays > 0`.
- Text through a `CropsText` object (figures, "Last safe day: N", "N growing").

## Out of scope

- The screen and its sheet drawing (ASV-420). The crop page (ASV-421).

**Files:** new `…/crops/{CropsRows,CropsListModel,CropsText}.kt`; tests `test/…/crops/{CropSortOrderTest,CropsListModelTest}.kt`. About 550 lines.

## Acceptance criteria

- [x] `CropSortOrderTest` ports every `CropSortOrderTests` case by name (`testSameSortGivesSameOrderWhateverWasChosenBefore`, `testTiesAreAlphabeticalInBothDirections`, `testHighFirstFlipsTheKeyOrder`, `testAToZIgnoresTheDirection`, `testTheRealListsEndsAreTheDatas`).
- [x] `CropsListModelTest` ports the model cases of `CropsDisplayOptionsTests` by name (`testEachRowShowsSeedSellAndDaysAndUnderGoldPerDayTheGoldPerDayForTheSeed`, `testAMissingValueIsLeftOutNeverShownAsZero`, `testADefaultListIsInGameOrderUnderTheFarmsSeason`, `testAToZDiffersFromInGameOrderAndPersists`, `testAnUnnumberedCropFollowsTheNumberedOnes`, `testTheOrderOnlyShowsForASortItMeansSomethingTo`, `testEachMetricSortsBothWaysWithTiesAToZ`, `testAMetricSortAndItsDirectionSurviveANewScreen`, `testAnUnknownStoredSortFallsBackToTheChosenStandardOne`, `testTheSeasonIsNotStored`, `testTheSeasonDefaultFollowsAFarmSeasonChange`, `testNoMatchesClearsTheQueryThenTheSeason`), and of `CropsPlanningTests` (`testOnSpring20TheThirteenDayCropIsCutAndTheFourDayCropStays`, `testOnSpring10BothAreIncluded`, `testTheListCutsOnlyOnTheFarmsSeasonAndItsTogglesAreStored`, `testARowSaysItsLastSafeDayOnTheFarmsSeason`, `testFruitTreesFollowTheSeasonAndNeverTheCut`) and `CropsFeatureTests.testViewModelFiltersBySeason`.
- [x] `CropsListModelTest.growingCountsEveryPlantingNotMarkedHarvested` (iOS counts season-over ones too).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The list's Gold/Day reads the table's `goldPerDay`, the calculator's reads FarmCalc; they may differ, as on iOS. | D1 (`CropsViewModel.swift` metric vs `ProfitCalculator.perDay`). |
| iOS's "farm services" (`CropsFeatureDependencies.planning`) is "a current farm exists": with no farm there is no cut, no "Last safe day", no "Too late to plant" section and no "My plantings" row; with one, all four apply. The iOS display-option cases (run without planning) run here with no farm. | Android always has `FarmStore`; the only state matching iOS's `planning == nil` is no farm. |
| The model reads the farm's season and day itself in `state()` (`followFarmSeason` on each new farm season, the day kept for the cut and the menu) instead of waiting for the screen's `viewWillAppear`. `followFarmSeason(season)` stays public, as `FishingModel`'s. | Self-contained model; same rule (the filter moves only when the farm's season changed, SVG-131). |
| "N growing" is one read of the shared `plantings` domain (`FarmStore.progress` + `PlantingsStore.plantings(rows)`, the Harvested flag being the row's completed slot), keyed on `currentFarm().map { it?.id }.distinctUntilChanged()`. | A14 / LANES rule 3: one source per farm id; one Room observer instead of two. |
| The model takes `playerId` (default host) and passes it to the read; `plantings` is shared, so every player sees the host's rows. | LANES rule 12. |
| Season words come from `CropsText.seasonTitle`, not `villagers.displayName`. | ASV-441/442 move and delete that extension; importing it would put this file in their way. |
| Figures carry a `CropFigure.Kind` (seed, sell, days, gold per day, last safe day, seasons, days to mature, sapling) instead of an image; the screen (ASV-420) maps the kind to iOS's icon. | No art in the logic layer. |

## Close-out

Done. New `…/crops/{CropsRows,CropsListModel,CropsText}.kt`; tests new `test/…/crops/{CropSortOrderTest,CropsListModelTest}.kt`. No other file touched (`ListDisplayOptions.kt`, `Rows.kt`, `GuideData.kt` unchanged; `FruitTrees.json` typed in `CropsRows.kt` with `typedTable`).

- `CropSortOrderTest` 5/5: every iOS `CropSortOrderTests` case by name, on the committed `Crops.json`.
- `CropsListModelTest` 22/22: the 12 `CropsDisplayOptionsTests` model cases, the 5 `CropsPlanningTests` cases and `testViewModelFiltersBySeason`, each by name; plus `growingCountsEveryPlantingNotMarkedHarvested` (three plantings, one season-over, one Harvested: "2 growing"; hidden while a search is on), `withNoFarmThereIsNoPlantingsRowCutOrTooLateSection`, `anUnknownSeasonNameIsNoSeason` (a `monsoon` crop is in no season, only under All seasons) and `theBundledFruitTreesLoadAndFollowTheSeason`.
- Validate command: `BUILD SUCCESSFUL in 16m 55s` (assembleDebug, testDebugUnitTest, verifyRoborazziDebug, lintDebug, performanceTest); `missing 0`; `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`; exit 0.
- Left: nothing. ASV-420 draws the list from `CropsListModel.state()`, `menu` (`PILL_SECTIONS`) and `resolveNoMatches()`.
