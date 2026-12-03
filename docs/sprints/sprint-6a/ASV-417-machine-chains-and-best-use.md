# ASV-417: Port the machine chain calculator and best use

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-416 |

**Parity row:** `docs/parity/MATRIX.md` → Crops (best use); read by Machines / artisan and Animals (sprint 6b)
**iOS reference (at `034ccf35`):** `Packages/FarmCalc/Sources/FarmCalc/MachineChainCalculator.swift:5-137` (`MachineStep` :5; `MachineOption` :22, value per input unit, days = minutes / 1600; `maxDepth = 2` :46; `outputs` :52; `chains` :64, a step never repeats the previous recipe; `firstSteps` :79; `extend` :87, the next step takes the last output's base price and quality; `step` :105, cask days from the input's quality; `option` :118, × out / in quantity per step; `machines(in:)` :133, machines in the order of their first recipe), `BestUse.swift:6-93` (`Option` :8, `Entry` :32, `allOptions` :50 raw + outputs + chains, `rank` :67 grouped by first machine, `sorted` :86 value desc, days asc, id asc); tests `MachineChainCalculatorTests.swift`, `BestUseTests.swift`.

## Scope

- `…/farmcalc/MachineChainCalculator.kt` and `…/farmcalc/BestUse.kt`: the iOS types and rules above, over ASV-416's `ProfitCalculator` and the recipes in `id` order. Pure functions over a `FarmCalcCatalog`; no store, no Android framework type.

## Out of scope

- Any screen or model: the harvest calculator's best use is ASV-422; the chain calculator model and the animal page are sprint 6b (ASV-462, ASV-466).

**Files:** new `…/farmcalc/{MachineChainCalculator,BestUse}.kt`; tests `test/…/farmcalc/{MachineChainCalculatorTest,BestUseTest}.kt`. About 450 lines.

## Acceptance criteria

- [ ] `MachineChainCalculatorTest` ports every `MachineChainCalculatorTests` case by name (13, `testAFruitsOutputsIncludeKegWineAndJarJellyWithTheirValuesAndTimes` … `testBundledBrownEggsMakeMayonnaiseLikeWhiteEggs`).
- [ ] `BestUseTest` ports every `BestUseTests` case by name: `testAllOptionsSortsEveryOptionByValuePerUnitAndIncludesRaw`, `testATieGoesToTheShorterTime`, `testRankGroupsByFirstMachineWithKegFirstAndTheCaskChainShown`, `testTillerRaisesOnlyTheRawOptionOfAFruit`, `testTillerLeavesAnAnimalProductAlone`, `testAnItemNoMachineTakesGivesOnlyTheRawOption`, `testAncientFruitPutsKegFirstWithTheCaskChain`, `testBundledEggIsUnchangedByTiller`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Chains and best use land in sprint 6a's Crops lane though Machines is sprint 6b. | README decision 5: the harvest calculator's best use reads them; 6b only reads. |

## Close-out

(Implementer fills.)
