# ASV-422: Port the harvest calculator model, and write Artisan and Tiller as iOS does

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-416, ASV-417, ASV-418, ASV-419 (`CropsText.kt`), ASV-446 (`SkillsProgress.kt`) |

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

- [ ] `HarvestCalculatorModelTest` ports from `CropsPlanningTests` by name: `testTheCalculatorStartsOnTheFarmsTodayAndMatchesFarmCalc`, `testSpeedGroChangesTheDatesAndTheLastSafeDay`, `testTheProfitTableIsFarmCalcsAndTheProfessionTogglesAreTheFarmsSetting`; `addPlantingStoresTheInputsAndConfirms`; `paddyNearWaterIsOfferedOnlyForAPaddyCrop`.
- [ ] `CropsBestUseTest` ports `testBestUseIsTheTopThreeOfTheRankingAndSeeAllOpensTheCropsItem`, `testBestUseFollowsTheQualityAndTheFarmsArtisanAndTiller`, `testRawShowsWhenItRanksAndNothingShowsWithoutAPrice`, `testBestUseTimesReadInMinutesUnderADay`, `testAncientFruitPutsKegFirstOnTheBundledTables`.
- [ ] `HarvestCalculatorModelTest.profitFiguresRoundLikePrintf_daysRoundHalfAwayFromZero`: `text(of: 2.25)` = "2.2", `text(of: -2.25)` = "-2.2" (as printf), `text(of: 12.0)` = "12", `text(of: -0.03)` = "-0" and `text(of: -0.0)` = "-0" (printf's negative zero), `text(of: 0.03)` = "0", `text(of: null)` = "—"; `duration(days: 6.25)` = "6.3 days" (half away), and a sub-day run's minutes round half away. Fails with `String.format("%.1f")`, a half-away figure rounding, or a plain `BigDecimal` that drops the sign of a negative zero (record which).
- [ ] `SkillsProgressTest.setToggleWritesOneToggleWithNoBranchRule` (Artisan on with no Tiller stays alone), and ports `CropsWiringTests.testHarvestedIsACheckOffAndAddingAndProfessionsAreNot` (no completion slot is written by adding or by the toggles).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Artisan / Tiller here are a raw single write, not the Skills page's `choose`. | README decision 6 (D1). |

## Close-out

(Implementer fills.)
