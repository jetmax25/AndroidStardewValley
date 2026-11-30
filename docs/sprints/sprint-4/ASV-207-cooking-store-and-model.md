# ASV-207: Store dishes cooked as iOS does, port the Cooking list model, and add "Cooked" to item status

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-208 |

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

- [ ] `CookingModelTest` (Robolectric, in-memory Room, real tables): 81 dishes; cooking Fried Egg writes `eventIds` / `28` under the viewing player's `playerId` (per-player; a second player's row is separate); `ProgressScope.of("eventIds") == PER_PLAYER`; Price low-first then high-first orders by `stats.price` with name ties; the saved entry is `cooking` with the custom sort key and `order` extra (JSON asserted); Sashimi and Maki Roll each have one ingredient with no item id.
- [ ] `ItemStatusTest`: Fried Egg's status lists "Cooked" and toggling it flips `eventIds` / `28`. `item_fried_egg_light` re-recorded with that row and no other change.
- [ ] `CookingModelTest`: the Order section is in the menu's sections only while the sort is Price, Energy or Health.
- [ ] Ports `CookingFeatureTests` / `CookingDisplayOptionsTests` model cases (named in Close-out).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Domain `eventIds`, entity `String(legacyKey)`, per-player. | Byte-for-byte iOS (`FarmProgressColumn.eventIds`, `SDFarm.dishIdArray`); a renamed domain would break the S6 save import and any iOS-shaped data. |

## Close-out

(Implementer fills.)
