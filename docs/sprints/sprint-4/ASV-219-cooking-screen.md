# ASV-219: Build the Cooking list

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-200, ASV-207 |

**Parity row:** `docs/parity/MATRIX.md` → Cooking
**iOS reference (at `034ccf35`):** `Packages/CookingFeature/Sources/CookingFeature/CookingListViewController.swift:1-208` (`Patterns/List` with "Search dishes"; pill row Missing | All; Sort (In-game, A–Z, Price, Energy, Health) and Order (High / Low) in the sheet; rows = box, sprite, name and a tags line gold / health / energy with icons, spoken "35 gold, 22 health, 50 energy"; box toggles; row opens the item with "Cooking details", or the dish detail with no item).

## Scope

- `…/ui/checklists/cooking/CookingScreen.kt` (new): bar "Cooking" with the farm line; `StardewListScreen` with ASV-207's menu and the sheet; rows `StardewRow` with checkbox, sprite, name and `tags` (`StardewRowStat` gold, health, energy); box toggles `eventIds`; row opens `openItem(dish.id)`.
- `…/ui/checklists/cooking/CookingRoutes.kt`: `tab/Checklists/cooking` renders it.

Files: `…/ui/checklists/cooking/CookingScreen.kt`, `…/ui/checklists/cooking/CookingStrings.kt`, `…/ui/checklists/cooking/CookingRoutes.kt`, `test/…/ui/checklists/cooking/CookingScreenTest.kt`, `test/…/ui/checklists/cooking/CookingScreenshotTest.kt`, goldens `cooking_list_*`.

## Out of scope

- The dish detail (ASV-220).

## Acceptance criteria

- [ ] `CookingScreenTest`: the hub's "Cooking" row opens 81 rows; Fried Egg's row reads 35 gold, 22 health, 50 energy (from `Recipes.json`); Sort Price + High / Low puts the highest `stats.price` first; ticking Fried Egg stores `eventIds` / `28`; Missing hides it.
- [ ] Goldens `cooking_list_{light,dark}`, `cooking_list_price_high_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
