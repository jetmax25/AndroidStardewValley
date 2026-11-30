# ASV-246: Build the Crafting recipe list

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-240, ASV-243, ASV-244 |

**Parity row:** `docs/parity/MATRIX.md` → Crafting (+ craft-from-materials)
**iOS reference (at `034ccf35`):** `Packages/CraftingFeature/Sources/CraftingFeature/CraftingViews.swift:33-81` (`CraftingListView`, `CraftingListRows`: crafted card, "Ingredients I have" row, recipe rows); `CraftingFeature.swift:131-161` (bar title with farm, re-read on appear); tests `CraftingScreenTests.swift`.

## Scope

- New `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/crafting/CraftingListScreen.kt`: bar title "Crafting" with the farm under it; `StardewListScreen` (placeholder "Search recipes", pill row = the `Materials` section, the rest in `StardewFilterSheet`); then a `StardewFactCard` "Crafted X / Y", the `Ingredients I have` row (subtitle "None chosen"/"N chosen", opens `crafting/materials`), then one `StardewRow` per recipe (output sprite, subtitle, box = Crafted, opens `crafting/{id}`); empty state resolves through the model.
- `ui/crafting/CraftingRoutes.kt`: the `crafting` route renders this screen.

## Out of scope

- The picker and the detail (ASV-247). Two-column layout (S9).

## Acceptance criteria

- [ ] `CraftingListScreenTest`: first rows read "Crafted 0 / 149", "Ingredients I have · None chosen"; tapping Bee House's box ticks it and hides it (hide-completed default); the row opens `tab/Checklists/crafting/(BC)10`; the "I have the materials" pill hides recipes whose chips are not chosen; search "chest" leaves exactly Chest, Stone Chest, Big Chest, Big Stone Chest (checked against `CraftingRecipes.json`).
- [ ] Goldens `crafting_list_{light,dark}`, `crafting_list_materials_filter_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/ui/crafting/CraftingListScreen.kt` (new), `…/ui/crafting/CraftingRoutes.kt`; tests `app/src/test/…/ui/crafting/{CraftingListScreenTest,CraftingScreenshotTest}.kt`, goldens. About 350 lines.
