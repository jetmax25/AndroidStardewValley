# ASV-416: Type the machine recipes and port the profit calculator

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-415 |

**Parity row:** `docs/parity/MATRIX.md` → Crops (profit); also the base of Machines / artisan and Animals (sprint 6b)
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDMachines.swift:47-140` (`GDMachineRecipe`: input `itemID` or `category`, `quantity`, `excludeItemIDs`, `flavorItemID`; `fuel`; output with `isFlavoredByInput`; `ProcessingTime` `.minutes` / `.days`, `minutesPerDay = 1600`; `Value` `.fixed` / `.formula(multiplier, addend)`; `QualityRule` none / keepsInput / aged), `PipelineRows.swift:280-372` (a row is dropped unless it has exactly one of input item / category, one of minutes / days, one of fixed / multiplier), `PipelineGuideDataLoader.swift:665-670` (**recipes sorted by `id`**); `Packages/FarmCalc/Sources/FarmCalc/ProfitCalculator.swift:5-250` (`Processing` :5 raw / keg `(BC)12` / jar `(BC)15`; `CropQuality` :24 multipliers 1, 1.25, 1.5, 2, `price(in:)` :51; `ProfitEstimate` :62; `tillerCategories` :80; `expectedItemsPerHarvest` :89 `(min+max)/2 + p/(1−p)` with p clamped 0…0.99 and NaN as 0; `seedCost` :100 the cheapest `seedPrices`; `recipe(for:processing:catalog:)` :105 and `recipe(forItemID:category:machine:)` :112, an id recipe beats a category one; `accepts` :122, a flavour-bound input never matches; `unitValue` :137; `rawValue` :157; `outputPrice` :167-188, floored; `professionValue` :192, Artisan unless excluded; `perDay` :204-220; `rawPrice` :222; `withTiller` :232; `raised` :239 `price*(100+pct)/100` in integers; `multiplier` :243); tests `ProfitCalculatorTests.swift` (with `ProfitCalculatorBranchTests`), `BundledCatalogTests.swift`, `MachineFixture.swift`.

## Scope

- `…/farmcalc/MachineRecipeRows.kt`: `MachineRecipeRow` and its parts typed from `MachineRecipes.json` with `GuideData.typedTable`, the iOS drop rules, sorted by `id` (not file order: the order every calculator iterates). `FarmCalcCatalog` (ASV-415) gains `machineRecipes`.
- `…/farmcalc/ProfitCalculator.kt`: every function above in one file, shared by Crops (this sprint) and Machines / Animals (sprint 6b, read only). Integer and floor rounding exactly as iOS: `raised` in `Int`, `outputPrice` floored, `perDay` a `Double` that is null with no harvest, no value or 0 days.

## Out of scope

- Chains and best use (ASV-417). The typed `Machines.json` rows (sprint 6b ASV-460). Screens.

**Files:** new `…/farmcalc/{MachineRecipeRows,ProfitCalculator}.kt`, `…/farmcalc/FarmCalcCatalog.kt` (recipes); tests `test/…/farmcalc/{ProfitCalculatorTest,ProfitCalculatorBranchTest,BundledCatalogTest,MachineFixture}.kt`. About 550 lines.

## Acceptance criteria

- [ ] `ProfitCalculatorTest` ports every `ProfitCalculatorTests` case by name (12, `testProfitPerDayIsRevenueLessTheCheapestSeedOverTheWindow` … `testTheYieldFormulaMatchesTheWikiSentences`); `ProfitCalculatorBranchTest` ports its 5 (`testAKeepsInputOutputTakesTheInputsQualityMultiplier`, `testAFixedOutputQualityIgnoresTheInputsQuality`, `testTillerLeavesItemsOutsideVegetablesFruitAndFlowersAlone`, `testAHarvestOnThePlantingDayHasNoPerDayFigure`, `testAnExtraChanceOfOneOrMoreOrNaNStaysFinite`).
- [ ] `BundledCatalogTest` ports `testTheCatalogCarriesTheBundledTables`, `testTheSeedCostIsTheCheapestShopPrice`, `testEachCropFindsItsKegAndJarRecipe`, `testBundledValues`, `testBlueberryProfitPerDay`, plus `recipesAreInIdOrderWithTheMalformedRowsDropped`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| One `ProfitCalculator.kt`, owned here; ASV-417 and sprint 6b only call it. | README decision 5: one copy of the price rules. |

## Close-out

(Implementer fills.)
