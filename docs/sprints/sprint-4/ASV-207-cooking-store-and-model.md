# ASV-207: Store dishes cooked as iOS does, port the Cooking list model, and add "Cooked" to item status

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-208 |

**Parity row:** `docs/parity/MATRIX.md` → Cooking
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/ProgressScope.swift:20-24, 101-115` (`FarmProgressColumn.eventIds` = "Dishes cooked", per-player; a farmhand's copy is tracker rows of domain `eventIds`, one flag per dish id); `StardewValleyGuide/StardewValleyGuide/SwiftData/SDModels.swift:119-120` and `SDFarmProgressService.swift:97-111` (`isDishCompleted(id:)` / `toggleDish(id:)`, entry = `String(cookedDishId)`); `Packages/GuideData/Sources/GuideData/PipelineRows.swift:456` (`cookedDishId = legacyKey`); `Packages/CookingFeature/Sources/CookingFeature/Recipe.swift:1-76`; `CookingViewModel.swift:6-85` (`CookingSort` inGame/alphabetical/price/energy/health, `highFirst`, ties by name); `CookingListViewController.swift:24-45, 115-125` (`listID = "cooking"`, extra `order` = `high`, pill rows `[Completed]`, Sort and Order in the sheet); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:2485-2520` (`itemStatus` "Cooked" after "Caught"); tests `CookingFeatureTests.swift`, `CookingDisplayOptionsTests.swift`, `CookingPills.swift`.

## Scope

- `…/farm/ProgressScope.kt`: `TrackerDomains.COOKED_DISHES = "eventIds"` (iOS's column name, kept byte for byte though it names dishes) and `"eventIds" to PER_PLAYER` in the table.
- `…/checklists/cooking/CookingModel.kt` (new):
  - Dishes from `Recipes.json` rows of kind `cooking`; cooked = `eventIds` entity `legacyKey.toString()` (Fried Egg `(O)194` → `"28"`).
  - `CookingSort` (`inGame`, `alphabetical`, and custom `price`, `energy`, `health` stored as ASV-208's custom sort); `highFirst` from extra `order` = `high` (absent = low first); ties by name A–Z in either direction.
  - `recipes(search)`, Hide completed, `emptyState`, `current(id)`, `toggle(farm, dish)` via `FarmStore.toggleCompleted(TrackerDomains.COOKED_DISHES, legacyKey)`.
  - Menu: `ListDisplayOptionsMenu.saved("cooking", …)` with custom sorts Price, Energy, Health and ASV-208's High / Low section (key `Order`), shown **only** while Price, Energy or Health is the sort (iOS `CookingListViewController.swift:119-130`; In-game and A–Z have no order); pill rows `[Completed]`; placeholder "Search dishes".
  - `detail(dishId)`: header, one stats row (gold, health, energy), ingredients (`name`, count label "Egg ×2", item id or null for the generic "Fish" of Sashimi and Maki Roll), sources ("—" when none).
- `…/itemdetail/ItemStatus.kt` + `ItemDetailStrings.kt`: a "Cooked" entry after "Caught" for an item whose `Recipes.json` row id is the item, key `eventIds` / `legacyKey` (iOS `itemStatus`), removing the "no cooking store" note.

Files: `…/farm/ProgressScope.kt`, `…/checklists/cooking/CookingModel.kt`, `…/itemdetail/ItemStatus.kt`, `…/itemdetail/ItemDetailStrings.kt`, `test/…/checklists/cooking/CookingModelTest.kt`, `test/…/itemdetail/ItemStatusTest.kt` (extended), golden `app/src/test/screenshots/item_fried_egg_light.png` (re-recorded: it gains the "Cooked" row, `ItemDetailScreenshotTest.kt:79`).

## Out of scope

- Screens (ASV-219, 220). Migration: the old app never stored cooking (MATRIX "Cooking … —"), so nothing to carry over (D10 unaffected).

## Acceptance criteria

- [x] `CookingModelTest` (Robolectric, in-memory Room, real tables): 81 dishes; cooking Fried Egg writes `eventIds` / `28` under the viewing player's `playerId` (per-player; a second player's row is separate); `ProgressScope.of("eventIds") == PER_PLAYER`; Price low-first then high-first orders by `stats.price` with name ties; the saved entry is `cooking` with the custom sort key and `order` extra (JSON asserted); Sashimi and Maki Roll each have one ingredient with no item id.
- [x] `ItemStatusTest`: Fried Egg's status lists "Cooked" and toggling it flips `eventIds` / `28`. `item_fried_egg_light` re-recorded with that row and no other change.
- [x] `CookingModelTest`: the Order section is in the menu's sections only while the sort is Price, Energy or Health.
- [x] Ports `CookingFeatureTests` / `CookingDisplayOptionsTests` model cases (named in Close-out).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Domain `eventIds`, entity `String(legacyKey)`, per-player. | Byte-for-byte iOS (`FarmProgressColumn.eventIds`, `SDFarm.dishIdArray`); a renamed domain would break the S6 save import and any iOS-shaped data. |
| The model is `CookingModel` (menu, `search`, `state(farm)`, `toggle(farm, dish)`, `detail(farm, dishId)`, `dishId(itemId)`, `resolve`) over a `CookingState` snapshot (`recipes`, `recipes(search)`, `emptyState(search)`, `current(id)`), as `FriendshipListModel` / `HeartEventsModel` do. | Same shape as the other S3/S4 list models, so ASV-219/220 collect one flow. |
| `dishId` / `Dish.id` is the `legacyKey` (iOS `Recipe.id` = `cookedDishId`); `Dish.itemId` is the row id. `dishId(itemId)` maps item detail's id to it. | Mirrors iOS; one key for the store and the detail. |
| A saved custom key the list does not offer sorts by the saved `options.sort` (and the Order section hides). | Orchestrator's reading of ASV-208's rule; matches the menu's mark. |
| Dish rows = kind `cooking` with all three stats (iOS `RecipeRow.dto` skips the rest); all 81 qualify. | iOS parity. |
| Search empty → `ListEmptyState.NoMatches`; `resolve(NoMatches)` clears the search, `resolve(AllDone)` shows completed. | iOS `reloadRows` / SVG-485. |
| Out-of-ticket edit: one KDoc line on `guidedata/GuideTable.kt` `StatRow` (energy can be negative, never clamp). | BACKLOG 5.7, scheduled for S4 Cooking; doc only. |

## Close-out

- Files: `…/farm/ProgressScope.kt` (`TrackerDomains.COOKED_DISHES = "eventIds"`, `PER_PLAYER`); `…/checklists/cooking/CookingModel.kt` (new: `Dish`, `DishIngredient`, `CookingSort`, `DishStats`, `DishDetail`, `CookingState`, `CookingModel`); `…/itemdetail/ItemStatus.kt` ("Cooked" after "Caught", "no cooking store" note removed); `…/itemdetail/ItemDetailStrings.kt` (`COOKED`); `test/…/checklists/cooking/CookingModelTest.kt` (22 tests); `test/…/itemdetail/ItemStatusTest.kt` (+3, 11 total); golden `item_fried_egg_light.png` re-recorded alone (adds the "Cooked" row above "Chef's Bundle"; nothing else moved but the rows under it). Outside Files: `guidedata/GuideTable.kt` KDoc (BACKLOG 5.7).
- Ported iOS cases: `CookingFeatureTests` `testTranslatorProducesRecipe`, `testToggleCompletionFlipsFlag`, `testTheStatsLineAndTheHeader` (model half); `CookingDisplayOptionsTests` `testRealDishesRunInGameOrder`, `testAToZDiffersFromInGameOrder`, `testHideCompletedDropsADishAndShowingBringsItBack`, `testAZSortsByNameEitherWay`, `testPriceSortBreaksTiesByName`, `testEnergySortBreaksTiesByName`, `testHealthSortBreaksTiesByName`, `testTiedDishesSortByNameFromAnyInputOrder`, `testDataHasTiedPrices`, `testCurrentReadsTheFullListWhileHideCompletedHasRemovedTheRow`, `testAListComingBackKeepsWhatItsTwinSaved`, `testTheInlinePillsAreMissingAllAndSortIsInTheSheet`, `testTheOrderOnlyShowsForASortItMeansSomethingTo`, `testThePillsAndTheSheetWriteWhatTheMenuWrote`, `testAChoiceSavedByTheMenuShowsAsSelectedPillsAndSheetChoices`.
- Not ported (screen cases, ASV-219/220): row tap / openItem, tiles, sprites, Pixellari fit, header install, sheet button, repaint, first-row taps, `testInGameOrderRunsByItemIDWithUnnumberedDishesLast` (covered on the real table by Moss Soup last).
- Validate command green: `BUILD SUCCESSFUL in 2m 51s`, `Reference data ok.`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`. (A first run failed only `VillagerDetailScreenTest.gaveAsGiftToday_isDisabledForKent_inYearOne`, a known flake under load; the re-run passed. Not touched by this ticket.)
- Follow-ups: model strings (`Price`, `Energy`, `Health`, `Search dishes`) to resources with S9 languages (D9).
