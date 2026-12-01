# ASV-246: Build the Crafting recipe list

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-240, ASV-243, ASV-244 |

**Parity row:** `docs/parity/MATRIX.md` → Crafting (+ craft-from-materials)
**iOS reference (at `034ccf35`):** `Packages/CraftingFeature/Sources/CraftingFeature/CraftingViews.swift:33-81` (`CraftingListView`, `CraftingListRows`: crafted card, "Ingredients I have" row, recipe rows); `CraftingFeature.swift:131-161` (bar title with farm, re-read on appear); tests `CraftingScreenTests.swift`.

## Scope

- New `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/crafting/CraftingListScreen.kt`: bar title "Crafting" with the farm under it; `StardewListScreen` (placeholder "Search recipes", pill row = the `Materials` section, the rest in `StardewFilterSheet`); then a `StardewFactCard` "Crafted X / Y", the `Ingredients I have` row (subtitle "None chosen"/"N chosen", opens `crafting/materials`), then one `StardewRow` per recipe (output sprite, subtitle, box = Crafted, opens `crafting/{id}`); empty state resolves through the model.
- `ui/crafting/CraftingRoutes.kt`: the `crafting` route renders this screen.

## Out of scope

- The picker and the detail (ASV-247). Two-column layout (S9).

## Acceptance criteria

- [x] `CraftingListScreenTest`: first rows read "Crafted 0 / 149", "Ingredients I have · None chosen"; tapping Bee House's box ticks it and hides it (hide-completed default); the row opens `tab/Checklists/crafting/(BC)10`; the "I have the materials" pill hides recipes whose chips are not chosen; search "chest" leaves exactly Chest, Stone Chest, Big Chest, Big Stone Chest (checked against `CraftingRecipes.json`).
- [x] Goldens `crafting_list_{light,dark}`, `crafting_list_materials_filter_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| With no farm the screen shows its bar and no list (no count card, no materials row, no recipes). | The Crafted box and the chosen materials have nowhere to be stored with no farm (the ASV-244 model's box is a no-op then); iOS always has a farm, so it never shows this state. Same as Cooking (ASV-219) and Fishing (ASV-217). |
| Folded the ASV-240 placeholder `ui.crafting.CraftingStrings` into `crafting.CraftingStrings` (deleted the placeholder object; `CraftingRoutes.kt` imports the model's). | Review note: two same-named objects. The model's object already has `TITLE = "Crafting"`. |
| The search and the session filters (materials, learned, category, unlock) are held in `rememberSaveable` and put back on the model when the screen is recreated. | Screen rules: screen-held state survives Back from a recipe. Sort and show-completed are already saved under `crafting`. |
| The open filter sheet is handed a pill-key list that carries a key naming the session filters (never a section key, so the layout ignores it). | `StardewFilterSheetContent` redraws only when the menu's saved options change; the model's session filters (Learned only, Category, Unlock) would otherwise leave the sheet showing the old choice. Kept inside this screen; a design-system fix is a follow-up. |
| The row's sprite is the output item's `spriteKey` (item graph); none draws the blank frame. | Screen rule: a no-`spriteKey` item draws nothing (Chest, Big Chest have none). |
| Goldens: farm "Test", Chest crafted with "Show completed" saved (so a ticked box shows), Wood and Stone chosen. | A checked box and "2 chosen" in the shot; the materials-filter shot then has a non-trivial list. |
| Built on the ASV-243 branch (PR #130, not yet merged) for `StardewFactCard`. | ASV-243 is a dependency; this PR's diff shows its files until #130 merges, then a merge of master drops them. |

## Close-out

- `ui/crafting/CraftingListScreen.kt` (new): bar "Crafting" + farm line; `StardewListScreen` ("Search recipes", pill row Materials, the rest in the sheet); fact card "Crafted X / Y"; "Ingredients I have" row (opens `crafting/materials`); one row per recipe (box = Crafted via `launchEdit`, output sprite, category · unlock subtitle, opens `crafting/{id}` on Checklists); empty state through `CraftingListModel.resolve`.
- `ui/crafting/CraftingRoutes.kt`: the hub route renders the list; the placeholder `CraftingStrings` removed.
- Tests: `CraftingListScreenTest` (9 tests: the five criteria plus materials-row route, sheet redraw for Learned only, search surviving Back, no farm); `CraftingScreenshotTest` (3 goldens).

Files: `…/ui/crafting/CraftingListScreen.kt` (new), `…/ui/crafting/CraftingRoutes.kt`; tests `app/src/test/…/ui/crafting/{CraftingListScreenTest,CraftingScreenshotTest}.kt`, goldens. About 350 lines.
