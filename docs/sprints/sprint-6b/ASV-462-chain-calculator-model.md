# ASV-462: Port the chain calculator model

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-460, S6a-ASV-417, S6a-ASV-422 (Artisan and Tiller as single writes, `setToggle`; merged, #226), ASV-496 (viewed-player helper), ASV-497 (`SkillsProgress.flipToggle`) |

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

- [x] `ChainCalculatorModelTest` ports by name: `theRowsAreTheCalculatorsOutputForTheFixtureItem`, `theArtisanToggleChangesTheRowsAndPersistsPerFarm`, `theQualityChangesTheRows`, `theSearchOffersOnlyItemsAMachineTakes`, `anUnpricedInputShowsNoRowsAndNoRawPrice`, `aSubDayRunReadsInMinutesWithItsGainPerRun`, `aRowOpensItsOutputAndArtisanIsNotACompletion`.
- [x] Same test: `artisanIsOneRawWrite`: with Tiller and Agriculturist unchosen, turning Artisan on stores exactly `professionToggles/artisan = "on"` and nothing else (Tiller stays absent, Agriculturist untouched), unlike `SkillsProgress.toggle`.
- [x] Same test: `aPresetInputOpensOnItsRows` (iOS `testSeeAllPushesTheCalculatorPresetToTheCropsItem`'s model half: preset `(O)454` Ancient Fruit shows Keg first, then the Keg → Cask chain).
- [x] Same test: `artisanFlipsForThePlayerViewedAtTheTap` (copied from ASV-497): with Sam viewed after the model was built for the host, a flip lands on Sam's `professionToggles/artisan`; fails when the `SkillsProgress` is built once with the build-time player (recorded).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Artisan is one raw write through ASV-497's `SkillsProgress.flipToggle`, which reads the stored value under `lockFor`, on a `SkillsProgress` built for the player looked up at the tap (`ChecklistPlayer.forWrite`); rewritten at the sprint-6a close, was `setToggle`. | S6a README decision 6 (D1), as superseded by ASV-497; LANES rule 2. |
| `flipArtisan()` takes no Boolean and has no default player; it writes on the farm current when it runs (`store.currentFarm().first()`), for `ChecklistPlayer.forWrite(farmId)`. The screen's switch calls `{ _ -> flipArtisan() }`. | iOS `setArtisan(isOn)` writes the drawn value; a flip from the stored value under the lock is ASV-497's rule (orchestrator note). The current farm at write time matches `MachineDetailModel.toggleOwned`. |
| Reads key on `ChecklistPlayer.keys(store)` (current farm id, then its viewed player, each `distinctUntilChanged`); the read-side `SkillsProgress` is built per key and never written through. | DECISIONS A20, LANES rule 3. |
| The calculator's own words (`SCREEN_NAME`, `PLACEHOLDER`, `NO_ROWS_TEXT`, `NO_INPUT_TEXT`, `QUALITY_TITLE`, `ARTISAN_TITLE`, "Sell raw: …", "… each", "+… a run", "… a day") live on `ChainCalculatorModel`'s companion, built over `ArtisanText.gold` / `days`; `ArtisanText.kt` (ASV-461's, merged) is not edited. | The ticket owns only `ChainCalculatorModel.kt`; iOS keeps them on `ChainCalculatorViewModel` too. `NO_INPUT_TEXT`, `QUALITY_TITLE` and `ARTISAN_TITLE` are iOS view strings (`ArtisanViews.swift`, `ChainCalculatorContent`), given here so ASV-464 copies no text. |
| The test catalog is `ArtisanFixtures`' items and recipes in iOS's fixture order (keg, jar, cask) plus iOS's Artisan 40% / Tiller 10% rows. | `ArtisanFixtures` (ASV-461) holds the recipes by id (cask, jar, keg) and no profession rows; iOS's row titles (`["Keg", "Preserves Jar", "Keg → Cask"]`) follow its fixture order, and the Artisan test needs the 40% row. |
| `aPresetInputOpensOnItsRows` asserts iOS's "contains a Keg row" plus the Keg → Cask chain after every single step, not "Keg first". | Over the bundled tables Ancient Fruit's rows are `[Dehydrator, Keg, Preserves Jar, Keg → Cask]` (FarmCalc's table `id` order): the ticket's "Keg first" does not hold on Android or iOS; iOS asserts `rows.contains { $0.title == "Keg" }`. |

## Close-out

**What changed.** New `machines/ChainCalculatorModel.kt`: `ChainCalculatorModel(tables, store, player: ChecklistPlayer, scope, inputItemId, quality, openItem)` with `search` / `quality` (`MutableStateFlow`, session state), `input`, `candidates` (items whose `MachineChainCalculator.outputs` at normal quality without Artisan is non-empty, by (name, id)), `state: StateFlow<ChainCalculatorState>` (rows = `outputs` + `chains` with the viewed player's Artisan and Tiller; `rawText`; `results`, `showsResults`, `noResultsMessage`, `noRowsText`; `farmId` / `playerId` it was read for), `select(id)`, `suspend flipArtisan(): Boolean?`, `open(row)`; `ChainRow`, `ChainProfessions`. The row words are iOS `row(for:)`'s. No other file changed.

**Tests added.** `machines/ChainCalculatorModelTest` (Room via `RoomTestDb`, model scope is the rule's, every `runBlocking` in `withTimeout`, an `@After` bounded wait on `SkillsProgress.lockFor` for both farms and both players): the seven iOS `ChainCalculatorViewModelTests` by name with iOS's assertions, `artisanIsOneRawWrite` (from a known off, one tracker write, the farm's only row is `professionToggles/artisan = "on"` for the host, not completed), `artisanFlipsForThePlayerViewedAtTheTap` (model built and drawn for the host, Sam viewed through a real `CoopPlayers`, flip lands on Sam's row, the host's stays absent, the page then reads Sam's Artisan), `aPresetInputOpensOnItsRows` (bundled `(O)454`). No race test: `flipToggle`'s is `SkillsProgressTest.twoFlipsOnTwoThreads_endWhereTheyBegan`.

**Mutations** (each applied to `ChainCalculatorModel.kt`, `./gradlew testDebugUnitTest --tests '*ChainCalculatorModelTest'` run, code restored and `cmp`-checked):

| # | Mutation | Result |
|---|---|---|
| M1 | `SkillsProgress` built once at construction for the build-time player (`player.forWrite` of the current farm in an `init` read); `flipArtisan` writes through it | 1 failed: `artisanFlipsForThePlayerViewedAtTheTap` ("expected:<on> but was:<null>" on Sam's row) |
| M2 | rows = `outputs` only (chains dropped) | 5 failed: `theRowsAreTheCalculatorsOutputForTheFixtureItem`, `theArtisanToggleChangesTheRowsAndPersistsPerFarm`, `theQualityChangesTheRows`, `theSearchOffersOnlyItemsAMachineTakes`, `aPresetInputOpensOnItsRows` |
| M3 | no sub-day branch (always "… a day") | 1 failed: `aSubDayRunReadsInMinutesWithItsGainPerRun` (got "4000g a day") |
| M4 | the flip also writes Tiller to the same value (a branch rule) | 2 failed: `artisanIsOneRawWrite` ("the flip was not one write expected:<1> but was:<2>"), `theArtisanToggleChangesTheRowsAndPersistsPerFarm` |
| M5 | reads keyed on the host, not the viewed player | 1 failed: `artisanFlipsForThePlayerViewedAtTheTap` |

**Validate.** `./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug performanceTest --no-daemon -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g` → locally: run 1, 3036 unit tests, 1 failure in an untouched file (`EquipmentScreenTest.tickingGalaxySword_countsOnTheRoot_andItsItemsEquipmentDetailsShowItOwned`, a `performScrollToNode` miss; passes alone: `--tests '*EquipmentScreenTest'` green); run 2, the test JVM aborted (exit 134, SIGABRT) after 2813 tests with 0 failures, on a machine running other sessions' builds. `ChainCalculatorModelTest`: 10 tests, 0 failures. CI on the PR is the green run of record.

**iOS divergences.** iOS `setArtisan(isOn)` writes the switch's value and calls `reload()`; here the switch flips the stored value under the lock (ASV-497) and the state follows the store. iOS re-reads on `farmContextDidChange`; here the source re-keys on the current farm id and viewed player. iOS `ChainCalculatorViewModel` has no viewed player (iOS's tracker resolves it per write); here reads follow `ChecklistPlayer.keys` (A20).

**For ASV-464.** Build the model in the screen's holder over `ArtisanTables.load`, `ChecklistPlayer(coop)` and the route's `input`; keep `input?.id` and `quality` in `rememberSaveable` and pass them back on rebuild; the switch is `{ _ -> scope.launchEdit { model.flipArtisan() } }` (`ui/design/StardewEdits.kt`), ignoring the drawn value; draw `NO_INPUT_TEXT` with no input and no search, `noRowsText` above the (empty) rows, `rawText` when non-null.
