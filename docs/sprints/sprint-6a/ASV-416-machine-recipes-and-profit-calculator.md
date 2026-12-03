# ASV-416: Type the machine recipes and port the profit calculator

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-415 |

**Parity row:** `docs/parity/MATRIX.md` → Crops (profit); also the base of Machines / artisan and Animals (sprint 6b)
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDMachines.swift:47-140` (`GDMachineRecipe`: input `itemID` or `category`, `quantity`, `excludeItemIDs`, `flavorItemID`; `fuel`; output with `isFlavoredByInput`; `ProcessingTime` `.minutes` / `.days`, `minutesPerDay = 1600`; `Value` `.fixed` / `.formula(multiplier, addend)`; `QualityRule` none / keepsInput / aged), `PipelineRows.swift:280-372` (a row is dropped unless it has exactly one of input item / category, one of minutes / days, one of fixed / multiplier), `PipelineGuideDataLoader.swift:665-670` (**recipes sorted by `id`**); `Packages/FarmCalc/Sources/FarmCalc/ProfitCalculator.swift:5-250` (`Processing` :5 raw / keg `(BC)12` / jar `(BC)15`; `CropQuality` :24 multipliers 1, 1.25, 1.5, 2, `price(in:)` :51; `ProfitEstimate` :62; `tillerCategories` :80; `expectedItemsPerHarvest` :89 `(min+max)/2 + p/(1−p)` with p clamped 0…0.99 and NaN as 0; `seedCost` :100 the cheapest `seedPrices`; `recipe(for:processing:catalog:)` :105 and `recipe(forItemID:category:machine:)` :112, an id recipe beats a category one; `accepts` :122, a flavour-bound input never matches; `unitValue` :137; `rawValue` :157; `outputPrice` :167-188, floored; `professionValue` :192, Artisan unless excluded; `perDay` :204-220; `rawPrice` :222; `withTiller` :232; `raised` :239 `price*(100+pct)/100` in integers; `multiplier` :243); tests `ProfitCalculatorTests.swift` (with `ProfitCalculatorBranchTests`), `BundledCatalogTests.swift`, `MachineFixture.swift`.

## Scope

- `…/farmcalc/MachineRecipeRows.kt`: `MachineRecipeRow` and its parts typed from `MachineRecipes.json` with `GuideData.typedTable`, the iOS drop rules, sorted by `id` (not file order: the order every calculator iterates). `FarmCalcCatalog` (ASV-415) gains `machineRecipes`.
- `…/farmcalc/ProfitCalculator.kt`: every function above in one file, shared by Crops (this sprint) and Machines / Animals (sprint 6b, read only). Integer and floor rounding exactly as iOS: `raised` in `Int`, `outputPrice` floored, `perDay` a `Double` that is null with no harvest, no value or 0 days.

## Out of scope

- Chains and best use (ASV-417). The typed `Machines.json` rows (sprint 6b ASV-460). Screens.

**Files:** new `…/farmcalc/{MachineRecipeRows,ProfitCalculator}.kt`, `…/farmcalc/FarmCalcCatalog.kt` (recipes); tests `test/…/farmcalc/{ProfitCalculatorTest,ProfitCalculatorBranchTest,BundledCatalogTest,MachineFixture}.kt`. About 550 lines.

## Acceptance criteria

- [x] `ProfitCalculatorTest` ports every `ProfitCalculatorTests` case by name (12, `testProfitPerDayIsRevenueLessTheCheapestSeedOverTheWindow` … `testTheYieldFormulaMatchesTheWikiSentences`); `ProfitCalculatorBranchTest` ports its 5 (`testAKeepsInputOutputTakesTheInputsQualityMultiplier`, `testAFixedOutputQualityIgnoresTheInputsQuality`, `testTillerLeavesItemsOutsideVegetablesFruitAndFlowersAlone`, `testAHarvestOnThePlantingDayHasNoPerDayFigure`, `testAnExtraChanceOfOneOrMoreOrNaNStaysFinite`).
- [x] `BundledCatalogTest` ports `testTheCatalogCarriesTheBundledTables`, `testTheSeedCostIsTheCheapestShopPrice`, `testEachCropFindsItsKegAndJarRecipe`, `testBundledValues`, `testBlueberryProfitPerDay`, plus `recipesAreInIdOrderWithTheMalformedRowsDropped`.
- [x] Validate command green (locally: the farmcalc tests and `lintDebug`; the full validate command runs on CI).

## Decisions taken by agents

| Decision | Why |
|---|---|
| One `ProfitCalculator.kt`, owned here; ASV-417 and sprint 6b only call it. | README decision 5: one copy of the price rules. |
| Pack-merge gap left open, with a seam: `FarmCalcCatalog.load(guideData, items = null)`. iOS builds the catalog from `loader.allItems`, the pack-merged item list once a content pack is active (`PipelineGuideDataLoader.swift` `allItems`); Android reads the plain Items table until a caller passes the merged list. | ASV-408 owns `guidedata/GuideData.kt` and runs in parallel; the caller that has the farm's packs (ASV-409 / ASV-422) passes the merged list. Until then a pack-only item has no price in FarmCalc. |
| All value maths in `Double`, as iOS (`Value.formula` multiplier, `QualityStep.priceMultiplier`, `CropQuality.priceMultiplier` and `extraChance` are Swift `Double`); `raised` in `Int`; every `Int(x.rounded(.down))` is `floor(x).toInt()`. | No `Float` appears in iOS's profit path, unlike `GrowthCalculator`'s speed. |
| The crop row's fallback price (`crop.stats[.common]?.price`) is read only when price, energy and health all exist. | iOS `StatRow.dto` keeps a quality's stats only when all three exist; Android's `StatRow` keeps nulls, so `ProfitCalculator.statPrice` applies the same rule. |
| `MachineFixture` also carries the row builders (`item`, `recipe`, `profession`, `crop`) the profit tests share; its catalog is iOS's, row for row, for ASV-417. | iOS builds `GDCrop` inline in each test; Android's `CropRow` has 17 fields, so one builder keeps the ports readable. |
| `BundledCatalogTest` adds `professionIsTheFirstRowOfItsKindAndNullWithoutOne`; `testTheCatalogCarriesTheBundledTables` asserts the fertilizers' table order. | ASV-415's review: `profession(kind)` and the order of `fertilizers` were untested. |

## Close-out

- `farmcalc/MachineRecipeRows.kt`: `MachineRecipeRow` and its parts, `MachineRecipesTable.machineRecipes()` with iOS's drop rules, sorted by `id`. `FarmCalcCatalog` gains `machineRecipes` (and the `items` seam on `load`).
- `farmcalc/ProfitCalculator.kt`: `Processing`, `CropQuality`, `ProfitEstimate`, `OutputPrice` and every `ProfitCalculator` function (`expectedItemsPerHarvest`, `seedCost`, both `recipe`s, `accepts`, `unitValue`, `rawValue`, `outputPrice`, `professionValue`, `perDay`, `rawPrice`, `withTiller`, `raised`, `multiplier`).
- Tests: `ProfitCalculatorTest` 12/12, `ProfitCalculatorBranchTest` 5/5, `BundledCatalogTest` 7/7 (iOS's 5 + the drop/order test + the profession test), with iOS's expected values; the existing farmcalc tests still pass. `recipesAreInIdOrderWithTheMalformedRowsDropped` feeds rows out of id order, so it fails without the sort, and one row per drop rule.
- `lintDebug` green.
