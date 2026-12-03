# ASV-422: Port the harvest calculator model, and write Artisan and Tiller as iOS does

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-416, ASV-417, ASV-418, ASV-446 (`SkillsProgress.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Crops (profit, best use)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/HarvestCalculatorModel.swift:18-316` (inputs: day, season, year defaulting to the farm's today, fertilizer row id, Agriculturist, paddy near water offered only for a paddy crop, location, quantity; `bestUseQuality` :68; `harvestTexts` :115 "Summer 3, year 1"; `lastSafeText` :122 "Last safe planting day: Spring 15" / "…: none in Spring"; `harvestSummary` :128 "N days to grow · N harvests" / "No harvest before the crop dies"; `profitRows` :141, 4 qualities × Raw / Keg / Jar, `%.1f` with a trailing ".0" trimmed, "—" where there is no figure; `setArtisan` :171 and `setTiller` :176, one raw toggle write each; `addPlanting` :209 and its confirmation "Added N Crop, planted …"; `bestUse` :265, the top 3 of `BestUse.rank` at `bestUseQuality`, rows "Sell raw" "550g each" or the machine with "Wine 1650g each · 6.3 days" and "→ Cask: …"; `duration` :302, hours and minutes under a day, else "N days" / "1 day"; "Outdoors", "Greenhouse", "Ginger Island"), `:41-48` ("Add planting", "My plantings", "See all" only when the host gives a chain-calculator opener); `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:64-86` (`ProfessionToggle.set` :82, a single text write with no branch rules); tests `CropsPlanningTests.swift`, `CropsBestUseTests.swift`, `AppShellTests/CropsWiringTests.swift`.

## Scope

- `…/crops/HarvestCalculatorModel.kt`: every input and output above over FarmCalc (ASV-415…417) and `PlantingsStore.add` (ASV-418); texts in `CropsText` (ASV-419's). Numbers round **half away from zero** (`sign(x) * floor(abs(x) * 10 + 0.5) / 10`), never Kotlin's half-even `round`, for the one-decimal figures and best use's days. Inputs are model state the screen keeps saveable (DECISIONS A13); loads keyed on the farm id.
- `skills/SkillsProgress.kt`: `suspend fun setToggle(toggle: ProfessionToggle, on: Boolean)`: one text write (`on` / absent) under the existing process-wide `lockFor(farmId, playerId)` (`SkillsProgress.kt:149`), with **no** parent or branch rule (README decision 6). The Skills page's `toggle` (`:101`) is unchanged. Artisan and Tiller are read from `professionToggles` for a `playerId` the model takes (default `ProgressScope.HOST`; per-player domain); sprint 6b ASV-481 passes the viewed player when it mounts the switcher on Crops.
- "See all" calls a `showMachineChains(itemId)` opener the screen wires to `machines/calculator?input={id}` (ASV-400's placeholder, sprint 6b ASV-464's screen).

## Out of scope

- The screen (ASV-423). The chain calculator itself (sprint 6b). Editing plantings (iOS has none).

**Files:** new `…/crops/HarvestCalculatorModel.kt`, `…/crops/CropsText.kt` (calculator texts), `skills/SkillsProgress.kt` (`setToggle`, after ASV-446); tests `test/…/crops/{HarvestCalculatorModelTest,CropsBestUseTest}.kt`, `test/…/skills/SkillsProgressTest.kt` (added cases). About 600 lines.

## Acceptance criteria

- [ ] `HarvestCalculatorModelTest` ports from `CropsPlanningTests` by name: `testTheCalculatorStartsOnTheFarmsTodayAndMatchesFarmCalc`, `testSpeedGroChangesTheDatesAndTheLastSafeDay`, `testTheProfitTableIsFarmCalcsAndTheProfessionTogglesAreTheFarmsSetting`; `addPlantingStoresTheInputsAndConfirms`; `paddyNearWaterIsOfferedOnlyForAPaddyCrop`.
- [ ] `CropsBestUseTest` ports `testBestUseIsTheTopThreeOfTheRankingAndSeeAllOpensTheCropsItem`, `testBestUseFollowsTheQualityAndTheFarmsArtisanAndTiller`, `testRawShowsWhenItRanksAndNothingShowsWithoutAPrice`, `testBestUseTimesReadInMinutesUnderADay`, `testAncientFruitPutsKegFirstOnTheBundledTables`.
- [ ] `HarvestCalculatorModelTest.oneDecimalRoundsHalfAwayFromZero` (a figure ending in .x5, positive and negative).
- [ ] `SkillsProgressTest.setToggleWritesOneToggleWithNoBranchRule` (Artisan on with no Tiller stays alone), and ports `CropsWiringTests.testHarvestedIsACheckOffAndAddingAndProfessionsAreNot` (no completion slot is written by adding or by the toggles).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Artisan / Tiller here are a raw single write, not the Skills page's `choose`. | README decision 6 (D1). |

## Close-out

(Implementer fills.)
