# ASV-417: Port the machine chain calculator and best use

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-416 |

**Parity row:** `docs/parity/MATRIX.md` → Crops (best use); read by Machines / artisan and Animals (sprint 6b)
**iOS reference (at `034ccf35`):** `Packages/FarmCalc/Sources/FarmCalc/MachineChainCalculator.swift:5-137` (`MachineStep` :5; `MachineOption` :22, value per input unit, days = minutes / 1600; `maxDepth = 2` :46; `outputs` :52; `chains` :64, a step never repeats the previous recipe; `firstSteps` :79; `extend` :87, the next step takes the last output's base price and quality; `step` :105, cask days from the input's quality; `option` :118, × out / in quantity per step; `machines(in:)` :133, machines in the order of their first recipe), `BestUse.swift:6-93` (`Option` :8, `Entry` :32, `allOptions` :50 raw + outputs + chains, `rank` :67 grouped by first machine, `sorted` :86 value desc, days asc, id asc); tests `MachineChainCalculatorTests.swift`, `BestUseTests.swift`.

## Scope

- `…/farmcalc/MachineChainCalculator.kt` and `…/farmcalc/BestUse.kt`: the iOS types and rules above, over ASV-416's `ProfitCalculator` and the recipes in `id` order. Pure functions over a `FarmCalcCatalog`; no store, no Android framework type.

## Out of scope

- Any screen or model: the harvest calculator's best use is ASV-422; the chain calculator model and the animal page are sprint 6b (ASV-462, ASV-466).

**Files:** new `…/farmcalc/{MachineChainCalculator,BestUse}.kt`; tests `test/…/farmcalc/{MachineChainCalculatorTest,BestUseTest}.kt`. About 450 lines.

## Acceptance criteria

- [x] `MachineChainCalculatorTest` ports every `MachineChainCalculatorTests` case by name (13, `testAFruitsOutputsIncludeKegWineAndJarJellyWithTheirValuesAndTimes` … `testBundledBrownEggsMakeMayonnaiseLikeWhiteEggs`).
- [x] `BestUseTest` ports every `BestUseTests` case by name: `testAllOptionsSortsEveryOptionByValuePerUnitAndIncludesRaw`, `testATieGoesToTheShorterTime`, `testRankGroupsByFirstMachineWithKegFirstAndTheCaskChainShown`, `testTillerRaisesOnlyTheRawOptionOfAFruit`, `testTillerLeavesAnAnimalProductAlone`, `testAnItemNoMachineTakesGivesOnlyTheRawOption`, `testAncientFruitPutsKegFirstWithTheCaskChain`, `testBundledEggIsUnchangedByTiller`.
- [x] Validate command green (CI runs the full command; locally the `farmcalc.*` tests and `lintDebug` are green). **Close-out:** CI `build` green on PR #220's head `f32bfe07` (the full validate command on Linux).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Chains and best use land in sprint 6a's Crops lane though Machines is sprint 6b. | README decision 5: the harvest calculator's best use reads them; 6b only reads. |
| Edit outside the ticket: two tests added to `test/…/farmcalc/ProfitCalculatorTest.kt` (ASV-416's file, merged): `testAStatPriceCountsOnlyWithEnergyAndHealth` and `testARaiseIsIntegerArithmeticNotAFlooredDouble`. | The ASV-416 review left two rules no ported case pins: the stat-price fallback (a quality's stat price counts only with energy and health; 44 of 46 bundled crops have an iridium price without them) and the integer raise (`45 × 140 / 100 = 63`, where `floor(45 × 1.4)` gives 62). This ticket is the next `farmcalc` owner. Each test fails if its rule is dropped. |
| Swift names map to Kotlin: `maxDepth` → `MAX_DEPTH`, `machineItemID` → `machineItemId`, `outputs(for:)` → `outputs(inputItemId, …)`; the internal step helpers (`firstSteps`, `extend`, `step`, `option`, `machines`) are `internal`, as Swift's default access. | Kotlin conventions; behaviour and numeric types (prices `Int`, values and days `Double`) are iOS's. |
| `BestUse.sorted` compares ids with Kotlin `String.compareTo` (UTF-16 units) where Swift compares Unicode scalars. | Every recipe id is ASCII, so the orders agree; ids never tie (one recipe per machine per step). |

## Close-out

- `farmcalc/MachineChainCalculator.kt` (`MachineStep`, `MachineOption`, `MachineChainCalculator`) and `farmcalc/BestUse.kt` (`BestUse.Option`, `BestUse.Entry`, `allOptions`, `rank`, `sorted`) port iOS at `034ccf35` over ASV-416's `ProfitCalculator` (`recipe`, `outputPrice`, `professionValue`, `rawValue`, `CropQuality.of`).
- `MachineChainCalculatorTest` ports all 13 `MachineChainCalculatorTests` cases and `BestUseTest` all 8 `BestUseTests` cases by name with iOS's values (fixtures: ASV-416's `MachineFixture`; bundled: `FarmCalcBundled`).
- Two ASV-416 review gaps closed in `ProfitCalculatorTest.kt` (see Decisions).
- Verified: `testDebugUnitTest --tests 'com.pickledgames.stardewvalleyguide.farmcalc.*'` and `lintDebug` green locally; full validate command on CI.
