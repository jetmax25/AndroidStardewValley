# ASV-245: Port the "Ingredients I have" picker and recipe detail models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-244 |

**Parity row:** `docs/parity/MATRIX.md` → Crafting (+ craft-from-materials)
**iOS reference (at `034ccf35`):** `Packages/CraftingFeature/Sources/CraftingFeature/CraftingViewModels.swift:219-307` (`ChipRow`, `MaterialsPickerViewModel`: chips 261-272, reload 280-290, `isInSeason` 293-297, toggle 300-306), 316-409 (`CraftingDetailViewModel`); tests `CraftingDetailAndSearchTests.swift`, `MaterialsFilterTests.swift`.

## Scope

Under `app/src/main/java/com/pickledgames/stardewvalleyguide/crafting/`:

- `MaterialsPickerModel.kt`: every distinct ingredient chip across all recipes (first seen wins), title = item graph name (else raw id) or "Any <Category>", sorted by `(title, id)`; search on title with `StardewListSearch` and its `noResultsMessage`; "In season now" when the item has sources, none season-less, the farm's season among them and fewer than four seasons (a category never); `toggle(chipId)` writes the sorted JSON text (ASV-244) and notifies the list.
- `CraftingDetailModel.kt`: null for an unknown recipe id; `isCrafted`/`isLearned` and their toggles; "Makes <name>" / "Makes Torch × 5"; item ingredient rows "Wood × 50" in recipe order (each opens the item); category lines "Any Fish"; unlock text "<category> · <unlock.text>"; `villagerTitle` "Show <villagerId>" only for a friendship unlock with a villager.

## Out of scope

- Screens (ASV-247). Quantities are shown, never enforced (iOS Scope 3).

## Acceptance criteria

- [x] `MaterialsPickerModelTest` (against `CraftingRecipes.json`/`Items.json`): 89 chips, two of them categories (`category:Fish` "Any Fish", `category:Wild Seeds` "Any Wild Seeds"); toggling a chip twice leaves no `materials` text; a farm in Spring marks Wild Horseradish "In season now", in Summer it does not, and Wood never (checked against `Items.json` sources); search "zzz" gives `No results for “zzz”`.
- [x] `CraftingDetailModelTest`: `(BC)10` reads "Makes Bee House" and four ingredient rows starting "Wood × 40"; Mini-Jukebox's `villagerTitle` is "Show Gus"; a skill-level recipe has none; unknown id → null; iOS `CraftingDetailAndSearchTests` cases ported (cite names).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Out-of-ticket edit: `crafting/CraftingProgress.kt` gains `toggleMaterial(chipId)`, a read-then-write under the same `Mutex` as the flag toggles; the picker's `toggle` uses it. | Orchestrator's ASV-244 review note: two quick taps on two chips must never lose one. Domains `crafting`/`craftingLearned`/`materials` and the stored JSON (sorted array, no text when empty) are unchanged. |
| Both models follow `CraftingListModel`: a `CoroutineScope`, a `StateFlow` state (`stateIn(Eagerly)`), `forCurrentFarm` mapping `FarmStore.currentFarm()` to a `CraftingProgress` per farm id; the picker also maps the farm's season (spring with no farm, iOS `newFarmDefault`). | One shape for the crafting models; a farm switch or a season edit re-reads (iOS `CraftingFarmObserver`). |
| The picker takes the recipes and the `ItemGraph` as flows; `CraftingDetailModel.of`/`forCurrentFarm` take them as values and return null for an unknown id (a `suspend` overload reads them from `GuideData`). | "Null for an unknown recipe id" needs the recipes before the model exists; the picker can show its loading state. |
| "Notifies the list": the picker's `onChange` callback (iOS `onChange`) plus the list's own store observation (`CraftingProgress.snapshot()` re-emits on the write). | The list already follows the store; `onChange` keeps the iOS hook for the screen. |
| New words live in the models' companions (`MaterialsPickerModel.PLACEHOLDER`, `IN_SEASON_TEXT`, `anyCategory`; `CraftingDetailModel.*_TITLE`), not in `CraftingStrings.kt`. | `CraftingStrings.kt` is outside the Files line; S9 localizes all of them together. |
| iOS check-off counting is asserted as persisted rows: a chip writes one non-completed text row; Crafted/Learned write one completed row each. | Android has no check-off hook (same as ASV-244). |
| Tests use the fixture alias `Fx`/`Dx`, not `F`. | `CraftingListModelTest.kt` already declares `private typealias F`; Kotlin forbids two same-named typealiases in one package even when private. |

## Close-out

- `crafting/MaterialsPickerModel.kt`: `ChipRow`, `MaterialsPickerState`, `MaterialsPickerModel` (`chips`, `isInSeason`, `state`, `toggle`, `onChange`, `forCurrentFarm` ×2).
- `crafting/CraftingDetailModel.kt`: `CraftingDetailState`, `CraftingDetailModel` (`IngredientRow`, `outputTitle`, `ingredientRows`, `categoryLines`, `unlockText`, `villagerTitle`, toggles, `openOutput`/`open`/`openUnlock`, `of`, `forCurrentFarm` ×2).
- `crafting/CraftingProgress.kt` (out of ticket, recorded above): `toggleMaterial`.
- `MaterialsPickerModelTest` (15): 6 against the bundled tables (89 chips / 2 categories, toggle twice → no text, Wild Horseradish spring/summer + Wood never, "zzz", fixed words, picker half of `testTheBundledRecipesFeedTheList`); iOS `MaterialsFilterTests`: `testThePickerOffersEveryDistinctIngredientOnce`, `testInSeasonNowFollowsTheFarmsSeason`, `testAnAllYearItemHasNoBadge`, chip-title half of `testACategoryIngredientIsItsOwnChip`, picker side of `testChipSelectionPersistsPerFarm`, `testAnUnsourcedChipIsSaved`, `testChoosingAChipIsAnEditNotACheckOff`; plus quick taps on all chips concurrently lose none, `onChange` and no-farm.
- `CraftingDetailModelTest` (11): 4 against the bundled tables (Bee House, Mini-Jukebox "Show Gus" / skill level none, unknown id null, fixed titles); iOS `CraftingDetailAndSearchTests`: `testIngredientsAndTheOutputOpenTheirItems`, `testACategoryIngredientIsALineNotARow`, `testAFriendshipUnlockShowsTheVillager`, `testCraftedAndLearnedOnTheDetailAreTheFarmsFlags`, `testTheFactoryMakesADetailOnlyForAKnownRecipe`; plus no-farm and unnamed-item raw id. Not ported here: `testEveryRecipeIsASearchEntityThatNamesItsRecipe` (search provider, ASV-140) and the list half of `testTheBundledRecipesFeedTheList` (ASV-244).

Files: `…/crafting/{MaterialsPickerModel,CraftingDetailModel}.kt` (new); tests `app/src/test/…/crafting/{MaterialsPickerModelTest,CraftingDetailModelTest}.kt`. About 450 lines.
