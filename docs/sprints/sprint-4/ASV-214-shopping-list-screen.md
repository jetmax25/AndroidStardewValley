# ASV-214: Build "What can I fill this season"

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-204, ASV-213 (file order: shared `CommunityCenterRoutes.kt`, `CommunityCenterStrings.kt`; needs ASV-211) |

**Parity row:** `docs/parity/MATRIX.md` → Community Center (remixed, Joja, shopping list, slots)
**iOS reference (at `034ccf35`):** `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterShoppingListViewController.swift:1-163` (header "Search items" with Sort-only Sort & filter; a plank per in-season group; "Out of season" whose first row shows or hides its lines; line = sprite, "Name ×N", details lines; tap opens the item, money opens nothing; re-reads on return); `CommunityCenterListViewController.swift:152-159` (pushed with the list's farm line).

## Scope

- `…/ui/checklists/communitycenter/ShoppingListScreen.kt` (new): bar "What can I fill this season" with the farm line; `StardewListScreen` with ASV-204's menu and sections; `Plain` planks for Forage/Crops/Fish/Other and "Out of season"; the out-of-season toggle row ("Show N out-of-season items" / "Hide N out-of-season items", iOS `CommunityCenterShoppingViewModel.swift:92-99`) collapsed by default; lines as `StardewRow` with subtitle = `details`; tap opens the item on this tab (`openItem`), none for money; the note header when nothing is left.
- `CommunityCenterRoutes.kt`: `tab/Checklists/communityCenter/shopping` renders it.

Files: `…/ui/checklists/communitycenter/ShoppingListScreen.kt`, `…/ui/checklists/communitycenter/CommunityCenterRoutes.kt`, `…/ui/checklists/communitycenter/CommunityCenterStrings.kt`, `test/…/ui/checklists/communitycenter/ShoppingListScreenTest.kt`, `test/…/ui/checklists/communitycenter/ShoppingListScreenshotTest.kt`, goldens `cc_shopping_*`.

## Out of scope

- A season control (iOS IA rule 4: the season is the farm's).

## Acceptance criteria

- [x] `ShoppingListScreenTest`: from the Community Center screen the opens row pushes this screen; a new Spring farm shows Parsnip under Crops; "Out of season" starts collapsed and its row expands it; tapping Parsnip opens `item/(O)24`; ticking Parsnip on the bundle screen and coming back drops it.
- [x] Goldens `cc_shopping_{light,dark}`, `cc_shopping_out_of_season_open_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| A search that matches nothing shows the "No matches" empty-state row, and tapping it clears the search. | iOS `CommunityCenterShoppingListViewController` at `034ccf35` (`showsNoResults`, `didSelectRowAt` → `clearListSearch()`); the ticket names no other behaviour. |
| The out-of-season toggle is a `StardewCenteredRow` with a button tap (no mark). | iOS draws it as `.centered` with the in-place accessory (no mark, still a button). |
| A line with an item draws the arrow and opens it; a line with none (money) draws no mark and has no tap. | iOS `accessory: opens ? .opens : .none`. |
| A line's sprite: money → the gold coin; an item → its `spriteKey` (blank frame when it has none); no item → the line's name. | Same rule as the Community Center rows (`CommunityCenterListMetric.sprite`, iOS `ShoppingLine.sprite`). |
| The rooms load keys on the farm's id and Remixed setting; the season is read from each farm emission and applied on top. | Keeps the "key loads on farm id" rule while a season changed in Farm Settings still shows on return (iOS re-reads in `viewWillAppear`). |
| The out-of-season golden is taken under the search "summer". | With no search the toggle row sits below 1000 dp of in-season lines, so the opened lines would be off the shot. The search leaves only out-of-season lines, so the toggle and its lines are in view. |
| Files outside Scope: `CommunityCenterScreen.kt` and `JojaChecklistTest.kt` (ASV-213 review follow-ups the orchestrator assigned to this PR). | (1) Before the farm store's first emission the screen draws only the bar, so neither header flashes before the Joja state is known. (2) The rooms-load comment names the route as a key. (3) The Joja toggle drops a needless safe call (`current` is smart-cast). (4) The box-tap test asserts the row's "Mark done" / "Mark not done" TalkBack action, so it fails if the box is not wired. |

## Close-out

- `ShoppingListScreen.kt` (new): the screen and its `ShoppingListContent` drawing over ASV-204's `BundleShoppingList`; `CommunityCenterRoutes.kt` renders it on `tab/Checklists/communityCenter/shopping` (the Coming soon placeholder is gone; registered once, on the Checklists graph). `CommunityCenterStrings.kt` gains `SHOPPING_TITLE` and `SHOPPING_SEARCH_PLACEHOLDER`.
- `ShoppingListScreenTest` (9 tests): the five criteria, plus a quality line opening its base item, a money line with no tap, a search by bundle name and the "No matches" tap clearing it, and a Winter farm moving Parsnip out of season with "Next in Spring" and the Traveling Cart line.
- `ShoppingListScreenshotTest`: `cc_shopping_light`, `cc_shopping_dark`, `cc_shopping_out_of_season_open_light`.
