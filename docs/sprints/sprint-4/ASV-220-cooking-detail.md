# ASV-220: Build the dish detail with its ingredient tiles and open it from item detail

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-207, ASV-210, ASV-219 (shared `CookingRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cooking
**iOS reference (at `034ccf35`):** `Packages/CookingFeature/Sources/CookingFeature/CookingDetailViewController.swift:1-200` (header with sprite and name; the stats block with one row, no star; a "Recipe" plank over the ingredients as framed tiles, an ingredient with an item opens it, the generic "Fish" is an inert tile; a "How To Get" plank over a row per source, "—" with none; "Mark Complete" / "Mark Incomplete" at the foot); `CookingFeature.swift:49-61`; `AppShellCoordinator.swift:2392-2394` (item detail "Cooking details").

## Scope

- `…/ui/checklists/cooking/CookingDetailScreen.kt` (new): `StardewDetailHeader`; ASV-210's `StardewStatsBlock` with one normal-quality row; "Recipe" plank over S3 ASV-166's tile grid (`StardewTileSection` / `stardewTileItems`, item form, label "Egg ×2"; `onClick` only when the ingredient has an item id → `openItem`); "How To Get" plank over `StardewCenteredRow`s; `StardewButton` toggle on `eventIds` / `legacyKey`.
- `CookingRoutes.kt`: `tab/<key>/dish/{id}` renders it on every tab (unknown id → the Cooking list).

Files: `…/ui/checklists/cooking/CookingDetailScreen.kt`, `…/ui/checklists/cooking/CookingRoutes.kt`, `…/ui/checklists/cooking/CookingStrings.kt`, `test/…/ui/checklists/cooking/CookingDetailScreenTest.kt`, `test/…/ui/checklists/cooking/CookingScreenshotTest.kt`, goldens `cooking_detail_*`.

## Out of scope

- The item screen's own button and route (ASV-200).

## Acceptance criteria

- [x] `CookingDetailScreenTest`: Fried Egg shows its ingredients and sources from `Recipes.json`; "Mark Complete" stores `eventIds` / `28` and reads "Mark Incomplete"; tapping the Egg tile opens `item/<Egg id>`; Sashimi's "Fish" tile has no click action; from item detail of Fried Egg "Cooking details" opens this screen on the same tab.
- [x] Goldens `cooking_detail_{light,dark}`, `cooking_detail_sashimi_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The toggle writes through `launchEdit`, then goes back (activity's `OnBackPressedDispatcher`, overridable `onBack`), as iOS calls `onToggle` then `popViewController`. The button reads "Mark Incomplete" (TalkBack state "Cooked, checked", selected) when the page is reopened. | Orchestrator's binding rule from the ASV-216 review (D1 parity); first version stayed on the page. |
| Golden threshold 0.01% on the three `cooking_detail_*` shots only (`STATS_ICONS`). | Linux CI drew the stats block's scaled Health / Energy crosses and one column of the header sprite differently (first CI run: 59 / 58 / 100 px of 1,640,000, i.e. the two crosses, one resampled column of the Sashimi header sprite, and a backdrop pixel), as ASV-210's scaled-sprite case. |
| The bar shows the dish's name alone (no farm line), from the id lookup, so it shows while the page loads. | iOS sets only `title = recipe.name` on the dish detail; `installBarTitle` is for lists (ASV-220 review). |
| The toggle acts once per visit: the shared `rememberToggleThenGoBack` (`ui/design/StardewEdits.kt`, ASV-216: a remembered one-shot flag, and nothing unless `RESUMED`), which replaced the local `dropUnlessResumed` plus flag when ASV-216 merged master. | ASV-220 review: two taps during the 700 ms exit fade toggled twice and went back twice. |
| Ingredient tiles use the `StardewTileForm.Ingredient` form ("x2" over "Egg"; TalkBack: name "Egg", state "2"), not a single "Egg ×2" caption. | iOS `ingredientTiles` uses `.ingredient(name, sprite:, count:)`; the ticket's "item form, label Egg ×2" names no existing form. |
| Sprites follow iOS `ItemSpriteLookup`: an item's `spriteKey`, nothing when it has none, the name only for an ingredient with no item id (`CookingListMetric.itemSprite`, shared with the list). | Orchestrator follow-up from the ASV-219 review (`CookingScreen.kt:183`). |
| With no farm the page shows its bar only. | Same rule as the Cooking list: nowhere to store a dish. |
| An unknown item id on `dish/{id}` shows the Cooking list (resolved in `CookingDetailScreen`). | Ticket Scope. |
| Files outside the Files line: `CookingScreen.kt` (check-off on `launchEdit`; sprite with no `spriteKey` draws nothing; "heart"/"bolt" comments now "red cross"/"green cross") and `CookingScreenTest.kt` (its sprite assertion follows the new rule). | Binding ASV-219 follow-ups from the orchestrator; both files belong to the cooking lane (LANES K). |

## Close-out

- `CookingDetailScreen.kt` (new): header, one-row stats block, "Recipe" plank over ingredient tiles (tap opens the item when it has an id; "Fish" inert), "How To Get" plank over centred rows, "Mark Complete" / "Mark Incomplete" toggle on `eventIds` / `legacyKey` via `launchEdit`; loads keyed on the farm id.
- `CookingRoutes.kt`: `tab/<key>/dish/{id}` renders the detail on every tab (registered once).
- Tests: `CookingDetailScreenTest` (9 tests, incl. the shell toggle → back to item detail → reopen retitled), goldens `cooking_detail_light`, `cooking_detail_dark`, `cooking_detail_sashimi_light` (0.01% threshold for the scaled stat crosses).
- Validate command: `BUILD SUCCESSFUL`, reference data ok, guidedata 79 files match, v4 id map up to date.
