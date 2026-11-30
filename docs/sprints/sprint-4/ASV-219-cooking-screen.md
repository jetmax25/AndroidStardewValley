# ASV-219: Build the Cooking list

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-200, ASV-207 |

**Parity row:** `docs/parity/MATRIX.md` → Cooking
**iOS reference (at `034ccf35`):** `Packages/CookingFeature/Sources/CookingFeature/CookingListViewController.swift:1-208` (`Patterns/List` with "Search dishes"; pill row Missing | All; Sort (In-game, A–Z, Price, Energy, Health) and Order (High / Low) in the sheet; rows = box, sprite, name and a tags line gold / health / energy with icons, spoken "35 gold, 22 health, 50 energy"; box toggles; row opens the item with "Cooking details", or the dish detail with no item).

## Scope

- `…/ui/checklists/cooking/CookingScreen.kt` (new): bar "Cooking" with the farm line; `StardewListScreen` with ASV-207's menu and the sheet; rows `StardewRow` with checkbox, sprite, name and `tags` (`StardewRowStat` gold, health, energy); box toggles `eventIds`; row opens `openItem(dish.id)`.
- `…/ui/checklists/cooking/CookingRoutes.kt`: `tab/Checklists/cooking` renders it.

Files: `…/ui/checklists/cooking/CookingScreen.kt`, `…/ui/checklists/cooking/CookingStrings.kt`, `…/ui/checklists/cooking/CookingRoutes.kt`, `test/…/ui/checklists/cooking/CookingScreenTest.kt`, `test/…/ui/checklists/cooking/CookingScreenshotTest.kt`, goldens `cooking_list_*`.

## Out of scope

- The dish detail (ASV-220).

## Acceptance criteria

- [x] `CookingScreenTest`: the hub's "Cooking" row opens 81 rows; Fried Egg's row reads 35 gold, 22 health, 50 energy (from `Recipes.json`); Sort Price + High / Low puts the highest `stats.price` first; ticking Fried Egg stores `eventIds` / `28`; Missing hides it.
- [x] Goldens `cooking_list_{light,dark}`, `cooking_list_price_high_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The row opens `openItem(dish.itemId)`, not `openItem(dish.id)` as Scope says. | ASV-207 made `Dish.id` the `legacyKey` (Int, the cooked key); the item id is `Dish.itemId`. Every `Recipes.json` dish has an item, so iOS's no-item branch (push the dish detail) never runs. |
| `CookingStrings` moves out of `CookingRoutes.kt` into `CookingStrings.kt` (Files line), adding the search placeholder and the spoken tag labels ("35 gold"). | One home for the screen's words, as Museum (ASV-215) does. |
| The search text is held in the screen (`rememberSaveable`) and applied with `CookingState.recipes(search)` / `emptyState(search)`; `CookingModel.search` is left unused. | Typing never waits on the store's flow, and the text survives a configuration change. Same rule as iOS `applySearch`. |
| The empty state's tap is handled in the screen (All done → show completed; No matches → clear the screen's search), not `CookingModel.resolve`. | `resolve` clears `CookingModel.search`, which the screen does not use (row above). |
| A saved custom sort the list no longer offers falls back to the saved standard sort. | Already in `CookingSort.of` (ASV-207); covered by `aSavedCustomSortTheListNoLongerOffers_fallsBackToTheSavedStandardSort`. |
| Tag art: iOS asset names `Gold`, `Health`, `Energy` (`CookingListMetric`). | iOS host's `StardewArt` (`AppLaunchCoordinator.swift:376-378`); all three are in `SPRITES.json`. |
| Row sprite: the item's `Items.json` `spriteKey`, else the dish name. | iOS host's `deps.sprite(itemID, name)`, as Museum's rows. |

## Close-out

- `CookingScreen.kt` (new): bar "Cooking" + farm line; `StardewListScreen` ("Search dishes", Sort & filter, Missing | All pill row; Sort and Order in the sheet via `CookingModel.menu`); rows `StardewRow` with box, sprite, name and `tags` gold / health / energy (TalkBack "Fried Egg, 35 gold, 22 health, 50 energy"); the box toggles `eventIds` / `legacyKey`; the row opens the item screen with `dish.itemId`.
- `CookingRoutes.kt`: `tab/Checklists/cooking` renders `CookingScreen`; `dish/{id}` stays Coming soon until ASV-220.
- `CookingScreenTest` (9 tests) and `CookingScreenshotTest` (3 goldens: `cooking_list_light`, `cooking_list_dark`, `cooking_list_price_high_light`).
- Validate command green (see PR).
