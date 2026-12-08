# ASV-422: Port the harvest calculator model, and write Artisan and Tiller as iOS does

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-416, ASV-417, ASV-418, ASV-419 (`CropsText.kt`), ASV-446 (`SkillsProgress.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Crops (profit, best use)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/HarvestCalculatorModel.swift:18-316` (inputs: day, season, year defaulting to the farm's today, fertilizer row id, Agriculturist, paddy near water offered only for a paddy crop, location, quantity; `bestUseQuality` :68; `harvestTexts` :115 "Summer 3, year 1"; `lastSafeText` :122 "Last safe planting day: Spring 15" / "…: none in Spring"; `harvestSummary` :128 "N days to grow · N harvests" / "No harvest before the crop dies"; `profitRows` :141, 4 qualities × Raw / Keg / Jar, `%.1f` with a trailing ".0" trimmed, "—" where there is no figure; `setArtisan` :171 and `setTiller` :176, one raw toggle write each; `addPlanting` :209 and its confirmation "Added N Crop, planted …"; `bestUse` :265, the top 3 of `BestUse.rank` at `bestUseQuality`, rows "Sell raw" "550g each" or the machine with "Wine 1650g each · 6.3 days" and "→ Cask: …"; `duration` :302, hours and minutes under a day, else "N days" / "1 day"; "Outdoors", "Greenhouse", "Ginger Island"), `:41-48` ("Add planting", "My plantings", "See all" only when the host gives a chain-calculator opener); `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:64-86` (`ProfessionToggle.set` :82, a single text write with no branch rules); tests `CropsPlanningTests.swift`, `CropsBestUseTests.swift`, `AppShellTests/CropsWiringTests.swift`.

## Scope

- `…/crops/HarvestCalculatorModel.kt`: every input and output above over FarmCalc (ASV-415…417) and `PlantingsStore.add` (ASV-418); texts in `CropsText` (ASV-419's). Rounding follows iOS exactly (review of #204, finding 5): the profit-per-day, gold and best-use value figures are `text(of:)` (`HarvestCalculatorModel.swift:147-153`: `String(format: "%.1f", locale: en_US_POSIX)`, a trailing ".0" dropped, "—" for none; `gold` at `:296` adds "g"), which is C printf on the exact binary value, so a tie goes to even: `BigDecimal(x).setScale(1, RoundingMode.HALF_EVEN)` (2.25 → "2.2", -2.25 → "-2.2", 2.35 → "2.4" because 2.35 is stored above the tie). printf keeps the sign of a negative value that rounds to zero (`-0.03` → "-0.0", and `-0.0` itself), so iOS shows "-0" after dropping ".0"; `BigDecimal` has no negative zero, so the Kotlin `text(of:)` prefixes "-" when `x < 0 || (x == 0.0 && 1.0 / x < 0)` and the rounded magnitude is zero (a loss of under 0.05g a day reads "-0", as on iOS). Never `String.format("%.1f")` (Java rounds HALF_UP) and never `kotlin.math.round`. Only `duration(days:)` (`:299-310`) pre-rounds **half away from zero** (Swift `.rounded()`): days ≥ 1 as `(days * 10).rounded() / 10`, under a day the minutes as `(days * 1600).rounded()` — `sign(x) * floor(abs(x) + 0.5)`. Inputs are model state the screen keeps saveable (DECISIONS A13); loads keyed on the farm id.
- `skills/SkillsProgress.kt`: `suspend fun setToggle(toggle: ProfessionToggle, on: Boolean)`: one text write (`on` / absent) under the existing process-wide `lockFor(farmId, playerId)` (`SkillsProgress.kt:149`), with **no** parent or branch rule (README decision 6). The Skills page's `toggle` (`:101`) is unchanged. Artisan and Tiller are read from `professionToggles` for a `playerId` the model takes (default `ProgressScope.HOST`; per-player domain); sprint 6b ASV-481 passes the viewed player when it mounts the switcher on Crops.
- "See all" calls a `showMachineChains(itemId)` opener the screen wires to `machines/calculator?input={id}` (ASV-400's placeholder, sprint 6b ASV-464's screen).

## Out of scope

- The screen (ASV-423). The chain calculator itself (sprint 6b). Editing plantings (iOS has none).

**Files:** new `…/crops/HarvestCalculatorModel.kt`, `…/crops/CropsText.kt` (calculator texts), `skills/SkillsProgress.kt` (`setToggle`, after ASV-446); tests `test/…/crops/{HarvestCalculatorModelTest,CropsBestUseTest}.kt`, `test/…/skills/SkillsProgressTest.kt` (added cases). About 600 lines.

## Acceptance criteria

- [x] `HarvestCalculatorModelTest` ports from `CropsPlanningTests` by name: `testTheCalculatorStartsOnTheFarmsTodayAndMatchesFarmCalc`, `testSpeedGroChangesTheDatesAndTheLastSafeDay`, `testTheProfitTableIsFarmCalcsAndTheProfessionTogglesAreTheFarmsSetting`; `addPlantingStoresTheInputsAndConfirms`; `paddyNearWaterIsOfferedOnlyForAPaddyCrop`.
- [x] `CropsBestUseTest` ports `testBestUseIsTheTopThreeOfTheRankingAndSeeAllOpensTheCropsItem`, `testBestUseFollowsTheQualityAndTheFarmsArtisanAndTiller`, `testRawShowsWhenItRanksAndNothingShowsWithoutAPrice`, `testBestUseTimesReadInMinutesUnderADay`, `testAncientFruitPutsKegFirstOnTheBundledTables`.
- [x] `HarvestCalculatorModelTest.profitFiguresRoundLikePrintf_daysRoundHalfAwayFromZero`: `text(of: 2.25)` = "2.2", `text(of: -2.25)` = "-2.2" (as printf), `text(of: 12.0)` = "12", `text(of: -0.03)` = "-0" and `text(of: -0.0)` = "-0" (printf's negative zero), `text(of: 0.03)` = "0", `text(of: null)` = "—"; `duration(days: 6.25)` = "6.3 days" (half away), and a sub-day run's minutes round half away. Fails with `String.format("%.1f")`, a half-away figure rounding, or a plain `BigDecimal` that drops the sign of a negative zero (record which).
- [x] `SkillsProgressTest.setToggleWritesOneToggleWithNoBranchRule` (Artisan on with no Tiller stays alone), and ports `CropsWiringTests.testHarvestedIsACheckOffAndAddingAndProfessionsAreNot` (no completion slot is written by adding or by the toggles).
- [x] Validate command green. **Close-out:** CI `build` green on PR #226's head `4c993241` (the full validate command on Linux).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Artisan / Tiller here are a raw single write, not the Skills page's `choose`. | README decision 6 (D1). |
| **Orchestrator's decision:** `FarmCalcCatalog.load(guideData, items)` defaults to `items ?: guideData.itemGraph().allItems` (the pack-merged list, ASV-408), not the plain Items table; `HarvestCalculatorModelTest.aPackItemGetsAPriceInTheCatalog` shows a pack item gets a price. `today/FarmTodayDataSource.kt` (`load(guideData)`) picks up the default unedited. | iOS builds the FarmCalc catalog from `loader.allItems`. **Edit outside the ticket:** `farmcalc/FarmCalcCatalog.kt` (ASV-416's file; this ticket is the next farmcalc owner). |
| `setToggle` reads the stored text fresh under `lockFor(farmId, playerId)` and writes only when it differs. Its lock test (`aToggleWaitsForAChoiceUnderwayOnAnotherPage`) holds a Skills-page choice's read with a query-callback gate on its own database (store writes on `Dispatchers.IO`) and asserts the toggle writes nothing until the choice ends. | LANES rule 2. A single write cannot lose an update by itself, so the test pins the ordering the lock gives: a toggle never lands in the middle of a choice. |
| The model is a plain class: inputs in a `StateFlow<HarvestCalculatorInputs>` (`update { }`), `saved()` / `restore()` as plain values for a `rememberSaveable` list saver; `state()` combines the inputs with the stored Artisan / Tiller (`SkillsProgress.chosenIds` for `playerId`) and the confirmation. iOS's `reload()` is not needed: the toggles are a Room flow. | DECISIONS A13; LANES rule 12 (`playerId`, default host). |
| iOS's `text(of:)` / `gold` / `duration(days:)` are `CropsText.figure` / `gold` / `duration`; every calculator word is in `CropsText`. | Ticket: "texts in `CropsText`". |
| `plantedOn` keeps the day in 1…28 as well as the year ≥ 1. | Kotlin's `FarmDate` throws outside 1…28; iOS's stepper bounds the day. |
| The chips (item, seed, fertilizer, "Open X") are ported with the model. | iOS's model has them; ASV-423 draws them. |
| `HarvestCalculatorModelTest` also has `theProfessionTogglesAreThePlayersOwn`, `theInputsRoundTripThroughTheirSavedValues` and `aPackItemGetsAPriceInTheCatalog`; `SkillsProgressTest` also has `setToggleIsThePlayersOwn` and the lock test. | Rule 12, A13, the orchestrator's decision, rule 2. |

## Close-out

- `crops/HarvestCalculatorModel.kt` (new): inputs, answers (harvests, last safe day, summary, profit table, Best use top 3, chips), `setArtisan` / `setTiller`, `addPlanting` with its confirmation, `seeAllMachineChains` / `offersSeeAll`, `forCurrentFarm` / `load`.
- `crops/CropsText.kt`: the calculator texts, `figure` (printf `%.1f`: `BigDecimal` exact, `HALF_EVEN`, negative zero kept), `duration` (half away from zero).
- `skills/SkillsProgress.kt`: `setToggle(toggle, on)` under `lockFor`.
- `farmcalc/FarmCalcCatalog.kt`: pack-merged default (edit outside the ticket, above).
- Rounding test, how each wrong figure rounding fails (checked in `jshell`, JDK 21): `String.format("%.1f")` gives "2.3" / "-2.3" for ±2.25 (HALF_UP); a half-away figure rounding gives the same two; a plain `BigDecimal(-0.03).setScale(1, HALF_EVEN)` gives "0.0" → "0", not "-0"; half-even day rounding gives 62 for 62.5 → "6.2 days", and 50.5 minutes → "50 minutes".
- Lock test with the lock removed from `setToggle`: `aToggleWaitsForAChoiceUnderwayOnAnotherPage` failed with "the toggle wrote during the choice expected:<[]> but was:<[artisan]>".
- Ran: `HarvestCalculatorModelTest`, `CropsBestUseTest`, `SkillsProgressTest`, `farmcalc.*`, `skills.*`, `crops.*`, `today.*`, `lintDebug` (4 GB heap). The full validate command runs on CI.
