# ASV-220: Build the dish detail with its ingredient tiles and open it from item detail

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-207, ASV-210, ASV-219 (shared `CookingRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cooking
**iOS reference (at `034ccf35`):** `Packages/CookingFeature/Sources/CookingFeature/CookingDetailViewController.swift:1-200` (header with sprite and name; the stats block with one row, no star; a "Recipe" plank over the ingredients as framed tiles, an ingredient with an item opens it, the generic "Fish" is an inert tile; a "How To Get" plank over a row per source, "—" with none; "Mark Complete" / "Mark Incomplete" at the foot); `CookingFeature.swift:49-61`; `AppShellCoordinator.swift:2392-2394` (item detail "Cooking details").

## Scope

- `…/ui/checklists/cooking/CookingDetailScreen.kt` (new): `StardewDetailHeader`; ASV-210's `StardewStatsBlock` with one normal-quality row; "Recipe" plank over S3 ASV-166's tile grid (`StardewTileSection` / `stardewTileItems`, item form, label "Egg ×2"; `onClick` only when the ingredient has an item id → `openItem`); "How To Get" plank over `StardewCenteredRow`s; `StardewButton` toggle on `eventIds` / `legacyKey`.
- `CookingRoutes.kt`: `tab/<key>/dish/{id}` renders it on every tab (unknown id → the Cooking list).

Files: `…/ui/checklists/cooking/CookingDetailScreen.kt`, `…/ui/checklists/cooking/CookingRoutes.kt`, `…/ui/checklists/cooking/CookingStrings.kt`, `test/…/ui/checklists/cooking/CookingDetailScreenTest.kt`, `test/…/ui/checklists/cooking/CookingScreenshotTest.kt`, goldens `cooking_detail_*`.

## Out of scope

- The item screen's own button and route (ASV-200).

## Acceptance criteria

- [ ] `CookingDetailScreenTest`: Fried Egg shows its ingredients and sources from `Recipes.json`; "Mark Complete" stores `eventIds` / `28` and reads "Mark Incomplete"; tapping the Egg tile opens `item/<Egg id>`; Sashimi's "Fish" tile has no click action; from item detail of Fried Egg "Cooking details" opens this screen on the same tab.
- [ ] Goldens `cooking_detail_{light,dark}`, `cooking_detail_sashimi_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
