# ASV-462: Port the chain calculator model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-460, S6a-ASV-417, S6a-ASV-422 (Artisan and Tiller as single writes, `setToggle`; merged, #226), ASV-496 (viewed-player helper), ASV-497 (`SkillsProgress.flipToggle`) |

**Parity row:** `docs/parity/MATRIX.md` → Machines / artisan
**iOS reference (at `034ccf35`):** `Packages/ArtisanFeature/Sources/ArtisanFeature/MachineViewModels.swift:206-306` (`ChainCalculatorViewModel`: screen "Chain calculator", placeholder "Item to process…" `:211`, empty-results text "No machine makes anything from this item"; candidates = items with a non-empty `outputs` at normal quality without Artisan, sorted by (name, id); quality is session state, not stored; optional preset `inputItemID`; rows = `MachineChainCalculator.outputs` + `chains`; title = machine names joined " → "; detail = output name · "<g> each" · days · "+<gain> a run" when days < 1, else "<perDay> a day"; raw line "Sell raw: <g> each"; the Artisan toggle reads and writes `professionToggles`/`artisan`); `ArtisanFeature.swift:86-89` (`makeCalculator(inputItemID:)`); `Packages/FarmCalc/Sources/FarmCalc/MachineChainCalculator.swift` (ported by S6a-ASV-417); `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:64-86` (`ProfessionToggle.set`: one raw text write); tests `ChainCalculatorViewModelTests.swift:25-110`, `MachinesWiringTests.swift:60` `testOwnedIsACheckOffAndTheCalculatorsControlsAreNot`, `:80` `testSeeAllPushesTheCalculatorPresetToTheCropsItem`.

## Scope

- `…/machines/ChainCalculatorModel.kt` (new): the input search (its own field, not a tracker list), candidates, the preset input from the route's `input` argument, the quality choice (normal / silver / gold / iridium, session state, `rememberSaveable` at the screen), the rows and raw line through S6a's `MachineChainCalculator` and `ProfitCalculator` with the farm's Artisan and Tiller, the words above through `ArtisanText` (ASV-461).
- Artisan: reads `professionToggles` for the viewed player per decision 9 of the sprint-6a README, through ASV-496's helper: the model reads the per-farm flow `coop.viewedPlayer(farmId)` (`distinctUntilChanged`), and each write looks up `CoopPlayers.viewedPlayerId(farmId)` at write time; never `ShellEnvironment.viewedPlayer.value`, never a player captured when the source was built. The switch flips through ASV-497's `SkillsProgress.flipToggle(ProfessionToggle.ARTISAN)` for the write player: one raw write under `SkillsProgress.lockFor(farmId, playerId)` that reads the stored value inside the lock (never `setToggle(!drawn)`), never the Skills page's branch rules (S6a README decision 6). The model never writes a completion flag. (Rewritten at the sprint-6a close, review of #256.)
- One source per farm id and viewed player (LANES rule 3); a farm switch re-reads Artisan.

## Out of scope

- The screen and the route's `input` argument parsing (ASV-464). Any change to `farmcalc/**` (S6a owns it; a gap found there is recorded and fixed in a follow-up, not here).

**Files:** new `…/machines/ChainCalculatorModel.kt`; test `test/…/machines/ChainCalculatorModelTest.kt`. About 400 lines.

## Acceptance criteria

- [ ] `ChainCalculatorModelTest` ports by name: `theRowsAreTheCalculatorsOutputForTheFixtureItem`, `theArtisanToggleChangesTheRowsAndPersistsPerFarm`, `theQualityChangesTheRows`, `theSearchOffersOnlyItemsAMachineTakes`, `anUnpricedInputShowsNoRowsAndNoRawPrice`, `aSubDayRunReadsInMinutesWithItsGainPerRun`, `aRowOpensItsOutputAndArtisanIsNotACompletion`.
- [ ] Same test: `artisanIsOneRawWrite`: with Tiller and Agriculturist unchosen, turning Artisan on stores exactly `professionToggles/artisan = "on"` and nothing else (Tiller stays absent, Agriculturist untouched), unlike `SkillsProgress.toggle`.
- [ ] Same test: `aPresetInputOpensOnItsRows` (iOS `testSeeAllPushesTheCalculatorPresetToTheCropsItem`'s model half: preset `(O)454` Ancient Fruit shows Keg first, then the Keg → Cask chain).
- [ ] Same test: `artisanFlipsForThePlayerViewedAtTheTap` (copied from ASV-497): with Sam viewed after the model was built for the host, a flip lands on Sam's `professionToggles/artisan`; fails when the `SkillsProgress` is built once with the build-time player (recorded).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Artisan is one raw write through ASV-497's `SkillsProgress.flipToggle`, which reads the stored value under `lockFor`, on a `SkillsProgress` built for the player looked up at the tap (`ChecklistPlayer.forWrite`); rewritten at the sprint-6a close, was `setToggle`. | S6a README decision 6 (D1), as superseded by ASV-497; LANES rule 2. |

## Close-out

(Implementer fills.)
