# ASV-419: Port the Crops list model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-415, ASV-418 |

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

- [ ] `CropSortOrderTest` ports every `CropSortOrderTests` case by name (`testSameSortGivesSameOrderWhateverWasChosenBefore`, `testTiesAreAlphabeticalInBothDirections`, `testHighFirstFlipsTheKeyOrder`, `testAToZIgnoresTheDirection`, `testTheRealListsEndsAreTheDatas`).
- [ ] `CropsListModelTest` ports the model cases of `CropsDisplayOptionsTests` by name (`testEachRowShowsSeedSellAndDaysAndUnderGoldPerDayTheGoldPerDayForTheSeed`, `testAMissingValueIsLeftOutNeverShownAsZero`, `testADefaultListIsInGameOrderUnderTheFarmsSeason`, `testAToZDiffersFromInGameOrderAndPersists`, `testAnUnnumberedCropFollowsTheNumberedOnes`, `testTheOrderOnlyShowsForASortItMeansSomethingTo`, `testEachMetricSortsBothWaysWithTiesAToZ`, `testAMetricSortAndItsDirectionSurviveANewScreen`, `testAnUnknownStoredSortFallsBackToTheChosenStandardOne`, `testTheSeasonIsNotStored`, `testTheSeasonDefaultFollowsAFarmSeasonChange`, `testNoMatchesClearsTheQueryThenTheSeason`), and of `CropsPlanningTests` (`testOnSpring20TheThirteenDayCropIsCutAndTheFourDayCropStays`, `testOnSpring10BothAreIncluded`, `testTheListCutsOnlyOnTheFarmsSeasonAndItsTogglesAreStored`, `testARowSaysItsLastSafeDayOnTheFarmsSeason`, `testFruitTreesFollowTheSeasonAndNeverTheCut`) and `CropsFeatureTests.testViewModelFiltersBySeason`.
- [ ] `CropsListModelTest.growingCountsEveryPlantingNotMarkedHarvested` (iOS counts season-over ones too).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The list's Gold/Day reads the table's `goldPerDay`, the calculator's reads FarmCalc; they may differ, as on iOS. | D1 (`CropsViewModel.swift` metric vs `ProfitCalculator.perDay`). |

## Close-out

(Implementer fills.)
