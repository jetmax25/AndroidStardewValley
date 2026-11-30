# ASV-214: Build "What can I fill this season"

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-204, ASV-213 (file order: shared `CommunityCenterRoutes.kt`, `CommunityCenterStrings.kt`; needs ASV-211) |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterShoppingListViewController.swift:1-163` (header "Search items" with Sort-only Sort & filter; a plank per in-season group; "Out of season" whose first row shows or hides its lines; line = sprite, "Name ×N", details lines; tap opens the item, money opens nothing; re-reads on return); `CommunityCenterListViewController.swift:152-159` (pushed with the list's farm line).

## Scope

- `…/ui/checklists/communitycenter/ShoppingListScreen.kt` (new): bar "What can I fill this season" with the farm line; `StardewListScreen` with ASV-204's menu and sections; `Plain` planks for Forage/Crops/Fish/Other and "Out of season"; the out-of-season toggle row ("Show N out-of-season items" / "Hide N out-of-season items", iOS `CommunityCenterShoppingViewModel.swift:92-99`) collapsed by default; lines as `StardewRow` with subtitle = `details`; tap opens the item on this tab (`openItem`), none for money; the note header when nothing is left.
- `CommunityCenterRoutes.kt`: `tab/Checklists/communityCenter/shopping` renders it.

Files: `…/ui/checklists/communitycenter/ShoppingListScreen.kt`, `…/ui/checklists/communitycenter/CommunityCenterRoutes.kt`, `…/ui/checklists/communitycenter/CommunityCenterStrings.kt`, `test/…/ui/checklists/communitycenter/ShoppingListScreenTest.kt`, `test/…/ui/checklists/communitycenter/ShoppingListScreenshotTest.kt`, goldens `cc_shopping_*`.

## Out of scope

- A season control (iOS IA rule 4: the season is the farm's).

## Acceptance criteria

- [ ] `ShoppingListScreenTest`: from the Community Center screen the opens row pushes this screen; a new Spring farm shows Parsnip under Crops; "Out of season" starts collapsed and its row expands it; tapping Parsnip opens `item/(O)24`; ticking Parsnip on the bundle screen and coming back drops it.
- [ ] Goldens `cc_shopping_{light,dark}`, `cc_shopping_out_of_season_open_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
