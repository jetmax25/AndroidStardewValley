# ASV-466: Port the My animals, animal editor and animal page models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-465, S6a-ASV-417 (best use), S6a-ASV-422 (Artisan and Tiller as single writes, `setToggle`; merged, #226), ASV-496 (viewed-player helper), ASV-497 (`SkillsProgress.flipToggle`) |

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

- [x] `AnimalRosterModelTest`: `theListIdAndPlaceholderAreTheFrozenOnes`, `rowsGroupByBuildingWithPetsLastAndSortInGameOrAZ`.
- [x] `AnimalEditorModelTest`: `theFormAddsAGroupOrANamedAnimalAndEditsInPlace`; a blank name with count 3 stores count 3; editing keeps the type.
- [x] `AnimalDetailModelTest` ports by name: `productRowsMatchFarmCalcForEveryProductAndQuality`, `theEggShowsItsRawPricesAndMayonnaiseWithAndWithoutArtisan`, `aQualityWithNoRawPriceSaysSoWithoutAGain`, `theBuildingOpensThroughShowBuildingWhenGivenAndIsPlainTextOtherwise`, `aProductOpensItsItemAndTheFactsAreTheTables`, `anEntrysDetailIsTitledByItsNameAndRemovingItIsAnEdit`, `aPetHasNoProductsOrBuilding`, `everyFarmAnimalIsAnAnimalResultWithItsBuildingAndNoItem`.
- [x] Same test: `artisanIsOneRawWriteAndNotACompletion` (only `professionToggles/artisan` changes; no completion flag; ports the Artisan half of `testAChoreIsACheckOffAndTheRosterKeptInsideAndArtisanAreNot`).
- [x] Same test: `artisanFlipsForThePlayerViewedAtTheTap` (copied from ASV-497): with Sam viewed after the page model was built for the host, a flip lands on Sam's row; fails when the `SkillsProgress` is built once with the build-time player (recorded).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `AnimalsText`'s number, gold, days, duration and quality rules call `machines/ArtisanText` instead of copying it; the new words (roster, editor, page) are constants and functions in `AnimalsText`; "N animals" reuses `AnimalChoresText.animalCount` (ASV-465). | The ticket allows it; iOS copies only because a Swift feature cannot import another. One rounding rule (half away from zero) in one place. |
| The page's building link carries `UpgradeRef(UpgradeKind.BUILDING, AnimalRow.buildingId)` (`buildingRef`, row id `building:bigCoop`); `showBuilding: ((UpgradeRef) -> Unit)?` replaces iOS's `(String) -> Void`. `testTheBuildingOpens…` asserts the ref where iOS asserts `["bigCoop"]`. | `UpgradeRef` is on master (ASV-469's `BuildingsProgress.kt`); the ticket names the row id the page opens. Null still means plain text, as iOS. |
| Artisan is `suspend fun flipArtisan(): Boolean?` (no Boolean argument; iOS `setArtisan(_ on:)`): the farm current at the tap, the player `ChecklistPlayer.forWrite(farmId)` at the tap, a new `SkillsProgress(store, farmId, emptyList(), playerId)` per tap, `.flipToggle(ARTISAN)`. The read side keys on `ChecklistPlayer.keys(store)`; it never writes. | Sprint-6a README decision 9 as superseded by ASV-497; DECISIONS A20; the dispatch's binding rules. |
| The models are built as Android's other feature models: `AnimalRosterModel(store, book, displayOptions, scope)` and `AnimalDetailModel.of(...)` expose a `StateFlow` keyed per farm id (`distinctUntilChanged`); `AnimalEditorModel.load(store, book, entryId)` reads the edited entry once, as iOS's `init`. `AnimalDetailModel.ofEntry(entryId, …)` builds the page from an entry id alone (its kind and type read on the current farm) for ASV-467/468's routes. | iOS's `ObservableObject`s reload on a notification; Android reads Room flows (A14, LANES rule 3). |
| Every write (`add`, `update`, `remove`, `save`, `flipArtisan`, the page's `remove`) runs on the farm current **when it runs**, through ASV-465's `AnimalRosterStore` (its per-farm lock and fresh read) or ASV-497's `flipToggle` (its farm-and-player lock and fresh read). No new lock. | LANES rule 2 is already met by the two stores; `animalRoster` is shared (`ProgressScope`), so the roster takes no player. |
| The editor's save keeps iOS's fallback: editing an entry the current farm no longer holds adds a new entry of the selection (iOS `save`'s `else` branch); `AnimalRosterStore.update` returning false (removed between the read and the lock) falls back the same way. | Parity (D1). |
| The editor's stepper range 1…99 is in the model (`setCount`, `COUNT_RANGE`); iOS's range lives on the view's `Stepper`. The form opens with the stored count as it is (a stored 150 opens as 150; iOS `init`, `AnimalDetailViewModels.swift:56`, does not clamp); only `setCount` clamps. "How many: N" is `AnimalsText.howMany` for ASV-468. | The model is where Android screens read ranges; same numbers and the same opening value as iOS (review of #268, round 2: the first fix clamped at construction). |
| The page keeps its last resolved title when its entry is gone (removed here or elsewhere, or another farm current); only `isRemoved` changes. Fixed in review of #268 (the first push blanked it). | iOS `reload()` sets only `isRemoved` and leaves `title` (`AnimalDetailViewModels.swift:187-199`). |
| `isRemoved` is not sticky: it is derived from the current farm's roster (plus the page's own `remove`), so it reads false again if the entry comes back (a switch back to its farm). iOS's flag is sticky, but nothing in iOS reads it at `034ccf35` (it is only set, `AnimalDetailViewModels.swift:139, 193, 248`). | The Android state is one derived snapshot; the host leaves on the first `isRemoved`, so the difference cannot show. |
| The editor's `count` is a read-only `StateFlow`; only `setCount` (clamped to 1…99) writes it. `save()` claims the form before it reads or writes: a later or concurrent save writes nothing and does not call `onDone`. The claim is released only when the save writes nothing (no farm current) or its write throws or is cancelled (then rethrown), so a retry saves; never after a save that finished. | Review of #268: a double tap stored two entries. iOS's form pops on the first save. |
| Rancher, Coopmaster and Shepherd are never applied; Tiller is always `false` for animal products (raw and best use), as iOS. | 6b README decision 8; `AnimalDetailViewModels.swift:97-104`. |
| `everyFarmAnimalIsAnAnimalResultWithItsBuildingAndNoItem` runs against the existing `search/providers/AnimalSearchProvider` (S5) and adds a check that the result's id opens a page titled by its type. | 6b README decision 10: search rows stay where they are. |
| Beyond the ticket's named cases, the roster test also ports `testAddEditRemovePersistAndSurviveANewViewModel` and `testTheRosterIsPerFarm` at model level (subtitles, the stored format, farm switches), and adds `aRowOpensItsEntryAndAddOpensTheForm` (callbacks; the sheet has the sort alone). | ASV-465 ported them at store level; the model adds the subtitles and the per-farm source. |

## Close-out

**What changed.** New `animals/AnimalsText.kt` (iOS words; number rules through `ArtisanText`), `AnimalRosterModel.kt` (list `animals.roster`, search, sorts, sections, subtitles; `add` / `update` / `remove` through `AnimalRosterStore`), `AnimalEditorModel.kt` (`load`, choices animals-then-pets, fixed type on edit, `save`), `AnimalDetailModel.kt` (`of` / `ofEntry`; `AnimalProductValue`, `AnimalProductRow`; "Lives in" with `buildingRef` = `UpgradeRef(BUILDING, buildingId)`; facts; `flipArtisan` per tap through `ChecklistPlayer.forWrite` and a fresh `SkillsProgress(...).flipToggle(ARTISAN)`; `remove`). No existing file edited.

**Tests added.** `AnimalRosterModelTest` (6: `theListIdAndPlaceholderAreTheFrozenOnes`, `addEditRemovePersistAndSurviveANewViewModel`, `theRosterIsPerFarm`, `rowsGroupByBuildingWithPetsLastAndSortInGameOrAZ`, `aRowOpensItsEntryAndAddOpensTheForm`, `aTypeNameSearchFindsANamedEntry`); `AnimalEditorModelTest` (9: `theFormAddsAGroupOrANamedAnimalAndEditsInPlace`, `aBlankNameWithCountThreeStoresCountThree`, `editingKeepsTheType`, `theCountStaysInOneToNinetyNineAndTheWordsAreIos`, `editingAnEntryTheCurrentFarmNoLongerHoldsAddsANewEntry`, `twoConcurrentSavesOfAnAddFormStoreOneEntry` (two real threads released by one latch), `aSecondSaveAfterAFinishedSaveStoresNothing`, `aSaveCancelledWhileWaitingThenRetriedStoresOneEntry` (the test holds the farm's roster lock, the save is cancelled while waiting on it, then retried), `aStoredCountPastTheRangeOpensAsStoredAndTheStepperClamps`); `AnimalDetailModelTest` (11: iOS's 8 by name, `anEntryRemovedElsewhereMarksThePageRemovedAndKeepsItsTitle`, `artisanIsOneRawWriteAndNotACompletion`, `artisanFlipsForThePlayerViewedAtTheTap`). Collectors run in `RoomTestDb` scopes (A15); every `runBlocking` under `withTimeout`; `@After` waits on the roster lock and the host's and Sam's `SkillsProgress` locks. No store race test (no new lock); the one concurrency test is the editor's save guard.

**Mutations** (each applied, run with `./gradlew testDebugUnitTest --tests '*animals.<Test>'`, failing, reverted; files compared byte-identical to the saved copies after):
- M1, `SkillsProgress` built once at construction with the build-time player (`flipArtisan` uses a field built in the constructor) → `AnimalDetailModelTest` 10 tests, 1 failed: `artisanFlipsForThePlayerViewedAtTheTap` (`expected:<on> but was:<null>` on Sam's row).
- M2, Artisan not passed to `BestUse.rank` (`false`) → 10 tests, 1 failed: `theEggShowsItsRawPricesAndMayonnaiseWithAndWithoutArtisan`.
- M3, roster subtitle always the place (type dropped) → `AnimalRosterModelTest` 5 tests, 1 failed: `addEditRemovePersistAndSurviveANewViewModel`.
- M4, editor `save` never updates (always adds) → `AnimalEditorModelTest` 4 tests, 2 failed: `theFormAddsAGroupOrANamedAnimalAndEditsInPlace`, `editingKeepsTheType`.

Review of #268 (same procedure):
- M5, the page's title blanked once its entry is gone (`(name ?: "")` instead of the last resolved title) → `AnimalDetailModelTest` 11 tests, 2 failed: `anEntrysDetailIsTitledByItsNameAndRemovingItIsAnEdit`, `anEntryRemovedElsewhereMarksThePageRemovedAndKeepsItsTitle`.
- M6, the editor saves on its load-time farm (a field read when the model is built) → `AnimalEditorModelTest` 6 tests, 1 failed: `editingAnEntryTheCurrentFarmNoLongerHoldsAddsANewEntry`.
- M7, editing a missing entry adds nothing (`if (!updated && entryId == null)`) → 6 tests, 1 failed: `editingAnEntryTheCurrentFarmNoLongerHoldsAddsANewEntry`.
- M8, no in-flight guard (`saving.set(true)` instead of `compareAndSet`) → 6 tests, 1 failed: `twoConcurrentSavesOfAnAddFormStoreOneEntry` ("two saves stored two entries expected:<1> but was:<2>").

Review of #268, round 2 (same procedure; `AnimalEditorModelTest`, 9 tests):
- M9, the claim released when the save completes (`finally { saving.set(false) }`) → 1 failed: `aSecondSaveAfterAFinishedSaveStoresNothing`.
- M10, no release on failure (the `catch` rethrows without `saving.set(false)`) → 1 failed: `aSaveCancelledWhileWaitingThenRetriedStoresOneEntry` ("the retry did not save expected:<1> but was:<0>").

**Validate** (the CI workflow's steps, after merging `origin/master` at `1bf77958`; Gradle with `--no-daemon -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g`):
- `./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug --stacktrace` → BUILD SUCCESSFUL
- `./gradlew performanceTest --stacktrace` → BUILD SUCCESSFUL
- `python3 tools/check_reference_data.py`, `python3 scripts/check_item_images.py`, `python3 tools/sync_ios_content.py --check`, `python3 tools/build_v4_id_map.py --check` → all pass

No golden changed.

**Notes for ASV-468 (review of #268).** The editor's Save runs through `launchEdit` / `rememberToggleThenGoBack` with one leave path (`onDone` is the only way back after a save); one `AnimalEditorModel` per visit (its save claim is the form's; a new visit loads a new model); the page's Remove leaves once (`onRemoved`, and the `isRemoved` watch must not pop a second time).

**Notes for ASV-467/468.** Screens read `state`; the Artisan switch calls `flipArtisan()` and ignores the drawn value; the building row calls `openBuilding()` only when `buildingIsLink`; the editor stepper uses `setCount` and `AnimalsText.howMany`; a route holding only an entry id builds the page with `AnimalDetailModel.ofEntry`; the page leaves on `onRemoved` or when `state.isRemoved`.
