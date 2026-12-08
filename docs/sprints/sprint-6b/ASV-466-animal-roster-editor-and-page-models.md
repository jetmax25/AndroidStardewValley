# ASV-466: Port the My animals, animal editor and animal page models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-465, S6a-ASV-417 (best use), S6a-ASV-422 (Artisan and Tiller as single writes, `setToggle`; merged, #226), ASV-496 (viewed-player helper), ASV-497 (`SkillsProgress.flipToggle`) |

**Parity row:** `docs/parity/MATRIX.md` → Animals + chores
**iOS reference (at `034ccf35`):** `Packages/AnimalsFeature/Sources/AnimalsFeature/AnimalRosterViewModel.swift:14-132` (list id `animals.roster` `:32`, placeholder "Search animals", screen "My animals", "Add animal" row, empty "No animals yet. Add your animals and pets with Add animal.", no Show-completed in the sheet `:46`, subtitle "<Type> · <Building>" / "<Building>" / "Pet", remove action "Remove animal" `:14`, `add` / `update` / `remove` `:94-118`); `AnimalDetailViewModels.swift:16-78` (`AnimalEditorModel`: "Add animal" / "Edit animal", "Add" / "Save", "Type", "Name (optional)"; choices = animals in game order then pets; the type is fixed when editing; count 1…99 only while the name is blank; `save` `:69`), `:83-104` (`AnimalProductValue`: four quality lines, raw without Tiller, plus `BestUse.rank`'s best non-raw entry), `:125-251` (`AnimalDetailViewModel`: the type alone, or an entry with "Edit" / "Remove animal"; "Lives in: <building>", a link when `showBuilding` is given, else plain text; facts "Born grown" / "Grown in N days" · "Marnie sells it for Ng"; "Products" plank; "Artisan" toggle `:235`; note "Raw prices are before the Rancher profession." `:130`; `openBuilding` `:225`, `remove` `:245`); `AnimalsText.swift:7-66` (number and days rules, "Every N days" / "Every day", tool names "Milk Pail", "Shears", "N animals"); tests `AnimalRosterTests.swift:20` `testTheListIDAndPlaceholderAreTheFrozenOnes`, `:91` `testRowsGroupByBuildingWithPetsLastAndSortInGameOrAZ`, `:115` `testTheFormAddsAGroupOrANamedAnimalAndEditsInPlace`; `AnimalDetailTests.swift:25-128` (8 cases); `AnimalsWiringTests.swift:73` (Artisan half).

## Scope

- `…/animals/AnimalsText.kt` (new): the words above; the one-decimal rounding is half away from zero (as ASV-461's `ArtisanText`; the iOS file copies the rule, so Android may call `ArtisanText` and record it).
- `…/animals/AnimalRosterModel.kt` (new): list id `animals.roster`, search, sorts, sections, subtitles, remove through ASV-465's store (under its lock).
- `…/animals/AnimalEditorModel.kt` (new): add / edit as iOS; save writes through `AnimalRosterStore`; a blank name keeps the count, a name forces count 1 (`RosterEntry` rule).
- `…/animals/AnimalDetailModel.kt` (new): built from a type id (search) or an entry id; product rows with `AnimalProductValue` through S6a's `ProfitCalculator` and `BestUse` (normal to iridium; Tiller never raises an animal product); "Lives in" names the building and carries the building row id (`building:<AnimalRow.buildingId>`) the page opens; Artisan reads the viewed player's `professionToggles/artisan` and flips it with one raw text write through ASV-497's `SkillsProgress.flipToggle` for the player looked up at the tap (`ChecklistPlayer.forWrite`; never `environment.viewedPlayer`, never the model's `playerId`; S6a README decision 6 as superseded by ASV-497, rewritten at the sprint-6a close); Rancher, Coopmaster and Shepherd are never applied (6b README decision 8).
- The animal page model reads the Artisan toggle (`professionToggles` is per-player) for the viewed player per decision 9 of the sprint-6a README, through ASV-496's helper: the model reads the per-farm flow `coop.viewedPlayer(farmId)` (`distinctUntilChanged`), and each write looks up `CoopPlayers.viewedPlayerId(farmId)` at write time; never `ShellEnvironment.viewedPlayer.value`, never a player captured when the source was built; the toggle flips through ASV-497's `SkillsProgress.flipToggle` for the write player. ASV-481 then only mounts the switcher, with no edit here. (Rewritten at the sprint-6a close, review of #256.)

## Out of scope

- Screens (ASV-467, 468). The Buildings page itself (ASV-471).

**Files:** new `…/animals/{AnimalsText,AnimalRosterModel,AnimalEditorModel,AnimalDetailModel}.kt`; tests `test/…/animals/{AnimalRosterModelTest,AnimalEditorModelTest,AnimalDetailModelTest}.kt`. About 550 lines.

## Acceptance criteria

- [ ] `AnimalRosterModelTest`: `theListIdAndPlaceholderAreTheFrozenOnes`, `rowsGroupByBuildingWithPetsLastAndSortInGameOrAZ`.
- [ ] `AnimalEditorModelTest`: `theFormAddsAGroupOrANamedAnimalAndEditsInPlace`; a blank name with count 3 stores count 3; editing keeps the type.
- [ ] `AnimalDetailModelTest` ports by name: `productRowsMatchFarmCalcForEveryProductAndQuality`, `theEggShowsItsRawPricesAndMayonnaiseWithAndWithoutArtisan`, `aQualityWithNoRawPriceSaysSoWithoutAGain`, `theBuildingOpensThroughShowBuildingWhenGivenAndIsPlainTextOtherwise`, `aProductOpensItsItemAndTheFactsAreTheTables`, `anEntrysDetailIsTitledByItsNameAndRemovingItIsAnEdit`, `aPetHasNoProductsOrBuilding`, `everyFarmAnimalIsAnAnimalResultWithItsBuildingAndNoItem`.
- [ ] Same test: `artisanIsOneRawWriteAndNotACompletion` (only `professionToggles/artisan` changes; no completion flag; ports the Artisan half of `testAChoreIsACheckOffAndTheRosterKeptInsideAndArtisanAreNot`).
- [ ] Same test: `artisanFlipsForThePlayerViewedAtTheTap` (copied from ASV-497): with Sam viewed after the page model was built for the host, a flip lands on Sam's row; fails when the `SkillsProgress` is built once with the build-time player (recorded).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
