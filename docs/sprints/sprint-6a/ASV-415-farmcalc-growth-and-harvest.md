# ASV-415: Port FarmCalc's catalog, growth calculator and harvest planner

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Crops (profit, my plantings, fruit trees, best use)
**iOS reference (at `034ccf35`):** `Packages/FarmCalc/Sources/FarmCalc/FarmCalcCatalog.swift:6-45` (items by id, first wins; `fertilizers` = the `kind == fertilizer` rows in table order; `growthModifiers(fertilizer:agriculturist:paddyNearWater:)` :33, the first `profession` and first `paddy` row; `profession(_:)` :42), `GrowthCalculator.swift:7-85` (`GrowthModifiers` :7; `growthDays` :43; `speed` :49-61 summed in **Float**: fertilizer, then Agriculturist, then paddy only for a paddy crop; `reducedPhases` :64-80: drop phases ≤ 0, `daysToRemove = ceil(Double(total) * Double(speed))`, at most 3 passes taking a day off every phase with `index > 0 || phase > 1`, no zero floor; `fraction` :82), `HarvestPlanner.swift:6-100` (`FarmLocation` :6; `harvests` :20; `replantedHarvests` :45; `lastGrowingDay` :65, greenhouse and island capped at one year; `lastSafePlantingDay` :81, `seasons*28 − growthDays` clamped to 28, nil below 1; `consecutiveSeasons` :91); tests `Packages/FarmCalc/Tests/FarmCalcTests/{GrowthCalculatorGoldenTests,HarvestPlannerTests,ReplantedHarvestsTests,Bundled}.swift`.

## Scope

New package `…/farmcalc/`:

- `FarmCalcCatalog.kt`: built from `GuideData.items()` (`guidedata/GuideData.kt:50`) and the modifier rows ASV-305 already types (`skills/SkillsRows.kt` `data class ProfessionModifierRow` :99 and `data class GrowthModifierRow` :123, read through `professionModifiers()` :160 / `growthModifiers()` :170). ASV-416 adds the machine recipes to it. `fertilizers`, `growthModifiers(fertilizer, agriculturist, paddyNearWater)`, `profession(kind)` as iOS.
- `GrowthCalculator.kt`: `GrowthModifiers`, `speed`, `reducedPhases`, `growthDays`, reading `CropRow.stages` (`guidedata/Rows.kt:135`). **Keep the speed a `Float`** and widen to `Double` only for the multiply, as iOS: that is what takes two days off a ten-day crop with Speed-Gro (`testGreenBeanTakesTheSinglePrecisionSpeed`, `testThePlainPercentageRoundingDiffersFromTheTables`). Regrowth is never shortened.
- `HarvestPlanner.kt`: `FarmLocation` (`outdoor`, `greenhouse`, `island`; raw values persisted by ASV-418), `harvests`, `replantedHarvests` (ported and tested; its only caller will be the S8 Crop Planner), `lastGrowingDay`, `lastSafePlantingDay`, `consecutiveSeasons`, over `farm/FarmDate.kt` (`adding` :40, `daysUntil` :43, `absoluteDay`). A crop **regrows only when `regrowthDays > 0`**: `CropRow.regrowthDays` (`Rows.kt:137`) may be 0 or null, and iOS maps 0 to nil (`GuideData/PipelineRows.swift:209`).
- Test helper `test/…/farmcalc/FarmCalcBundled.kt`: the bundled tables through `GuideData` on Robolectric assets (byte-identical to iOS's), and iOS's presets (`speedGro`, `agriculturistOnly`, `speedGroAgriculturist`, `deluxeAgriculturist`, `hyperAgriculturist`, `withPaddy`; `Bundled.swift`).

## Out of scope

- Machine recipes and profit (ASV-416); chains and best use (ASV-417). The Crop Planner's use of `replantedHarvests` (S8). `FarmDate` itself (exists).

**Files:** new `…/farmcalc/{FarmCalcCatalog,GrowthCalculator,HarvestPlanner}.kt`; tests `test/…/farmcalc/{GrowthCalculatorGoldenTest,HarvestPlannerTest,ReplantedHarvestsTest,FarmCalcBundled}.kt`. No edit to `guidedata/Rows.kt` or `skills/SkillsRows.kt` (LANES hotspots). About 550 lines.

## Acceptance criteria

- [ ] `GrowthCalculatorGoldenTest` ports every `GrowthCalculatorGoldenTests` case by name: `testParsnip`, `testCauliflower`, `testBlueberry`, `testMelon`, `testGreenBeanTakesTheSinglePrecisionSpeed`, `testHops`, `testYamWithSpeedGroAndAgriculturist`, `testUnmilledRiceNearWater`, `testPaddyBonusIsIgnoredForACropThatIsNotAPaddyCrop`, `testThePlainPercentageRoundingDiffersFromTheTables`, `testTheGrowthModifierRowsCarryTheWikiPercents`, `testZeroPhasesAreDroppedBeforeTheLoop`, on the bundled tables.
- [ ] `HarvestPlannerTest` ports every `HarvestPlannerTests` case by name (14, `testARegrowingSingleSeasonCropStopsAtTheEndOfItsSeason` … `testMultiSeasonCropsCountTheFollowingSeasons`); `ReplantedHarvestsTest` ports its 4 (`testFiberReplantingStopsAtTheEndOfItsOneYearWindow`, `testWheatReplantedFromSummerRunsThroughFall`, `testARegrowingCropIsPlantedOnce`, `testEveryCropEveryLocationEnds`).
- [ ] `HarvestPlannerTest.aZeroRegrowthIsOneShot`: a crop row with `regrowthDays = 0` has one harvest.
- [ ] The Float rule can fail: the close-out records that `testGreenBeanTakesTheSinglePrecisionSpeed` fails when the speed is summed in `Double`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| FarmCalc reuses ASV-305's `ProfessionModifierRow` / `GrowthModifierRow` where they live; it does not move them. | Moving a shared type while other PRs use it is the sprint-5 lesson (LANES rule 1). |

## Close-out

(Implementer fills: commands run with their result lines, tests added, anything left.)
