# ASV-461: Store owned machines, and port the Machine list and machine page models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-460, S6a-ASV-416 (`farmcalc/MachineRecipeRows.kt`: the Recipes plank and the recipe-output search) |

**Parity row:** `docs/parity/MATRIX.md` → Machines / artisan
**iOS reference (at `034ccf35`):** `Packages/ArtisanFeature/Sources/ArtisanFeature/MachinesProgress.swift:10` (domain `machines`), `:23-36` (`isPersistable`: an id holding `UNSOURCED` is never stored; `isOwned`, `setOwned`); `MachineViewModels.swift:23-104` (`MachineListViewModel`: `listID = "artisan.machines"` `:28`, placeholder "Search machines" `:29`, screen "Machine list"; sort A–Z by (name, inGameOrder) or in-game by (inGameOrder, name); search matches the machine's name or any recipe output's name; subtitle `source.text` + " · N recipes", omitted at 0; hide-completed hides owned; `toggleOwned` is a check-off), `:111-182` (`MachineDetailViewModel`: "Owned", "Recipes", "Open <name>"; recipe title "N × Input → Output" or "Any <category>"; detail "time · <p>g each" or "<m> × the input's price[ + <a>g]" · "uses N <fuel>"; a recipe row opens its output item); `ArtisanText.swift:7-61` (`number` rounds half away from zero to one decimal, `multiplier` keeps its digits, durations "H hours M minutes" under a day, "1 day", "N days"); `ArtisanFeature.swift:51-61` (`name(of:)`, `recipes(of:)`: the machine's recipes in recipe-id order); tests `MachineListViewModelTests.swift`, `MachineDetailAndSearchTests.swift`, `ArtisanTextTests.swift`, `MachinesWiringTests.swift` `testOwnedIsACheckOffAndTheCalculatorsControlsAreNot` (the Owned half).

## Scope

- `…/machines/MachinesProgress.kt` (new): domain constant `MACHINES = "machines"` (a test asserts the string and `ProgressScope.of(...) == SHARED`); `isOwned(farmId, id)`, `toggleOwned` through `FarmStore.toggleCompleted` (one Room transaction: no lock needed, LANES rule 2 applies only to multi-row writes); an id containing `UNSOURCED` is never written.
- `…/machines/ArtisanText.kt` (new): the iOS words and rounding; Kotlin rounds half away from zero explicitly (`sign(x) * floor(abs(x) * 10 + 0.5) / 10`), never `roundToInt`'s half-even.
- `…/machines/MachineListModel.kt` (new): list id `artisan.machines` (already in `ListDisplayOptions.kt`, S6a-ASV-400), placeholder, the two sorts, search over names and outputs, subtitles, hide-completed, `ListEmptyState`-style empty states, rows open `machine/{id}`; one source per farm id (LANES rule 3).
- `…/machines/MachineDetailModel.kt` (new): Owned, the "Open <machine>" row (the machine's item page), the Recipes plank rows from S6a's `MachineRecipeRows` in recipe-id order (`PipelineGuideDataLoader.swift:667-668`), each opening its output item.

## Out of scope

- Screens (ASV-463). The chain calculator (ASV-462). Co-op switcher (ASV-481): `machines` is shared, so no viewed player is read here (a per-player read would go through ASV-496's helper, never `ShellEnvironment.viewedPlayer`; corrected at the sprint-6a close).

**Files:** new `…/machines/{MachinesProgress,ArtisanText,MachineListModel,MachineDetailModel}.kt`; tests `test/…/machines/{MachinesProgressTest,ArtisanTextTest,MachineListModelTest,MachineDetailModelTest}.kt`. About 500 lines.

## Acceptance criteria

- [ ] `MachineListModelTest` ports by name: `theListIdAndPlaceholderAreFixed`, `ownedPersistsPerFarmUnderTheMachinesItemId`, `hideCompletedHidesOwnedMachines`, `anUnsourcedIdIsNeverStored`, `inGameOrAlphabeticalAndTheRowsWords`, `searchMatchesANameOrWhatTheMachineMakes`, `aRowOpensItsMachine` (`MachineListViewModelTests.swift:18-94`).
- [ ] `MachineDetailModelTest` ports `theDetailShowsTheMachinesRecipesAndOpensTheirOutputs`, `ownedOnTheDetailIsTheListsFlagPerFarm` (`MachineDetailAndSearchTests.swift:17-32`); an unknown machine id yields no model (the page shows its empty state).
- [ ] `ArtisanTextTest` ports `aRunUnderADayReadsInHoursAndMinutes`, `wholeAndLongRunsReadInDays`, `aMultiplierKeepsItsDigits`; plus `aHalfRoundsAwayFromZero` (`2.25` → "2.3", `-2.25` → "-2.3").
- [ ] `MachinesProgressTest`: the domain string and scope; Owned is the completion slot (a check-off) under `(BC)12`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| "Check-off" on Android = the completion slot, as ASV-305 recorded (no ad hook until S8). | iOS counts toggles through a wrapper store. |

## Close-out

(Implementer fills.)
