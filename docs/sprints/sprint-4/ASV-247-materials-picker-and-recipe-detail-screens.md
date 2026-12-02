# ASV-247: Build the "Ingredients I have" picker and the recipe page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-243, ASV-245, ASV-246 (`CraftingRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Crafting (+ craft-from-materials)
**iOS reference (at `034ccf35`):** `Packages/CraftingFeature/Sources/CraftingFeature/CraftingViews.swift:85-126` (picker), 129-165 (its own search field), 169-223 (detail); `CraftingFeature.swift:163-208` (bar titles, re-read on appear); `AppShellCoordinator.swift:1075-1078` (friendship unlock → villager on the same stack), 2180-2185 (search: unknown id falls back to the list).

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/crafting/MaterialsPickerScreen.kt`: bar "Ingredients I have" + farm; `StardewSearchField` ("Search ingredients"); the no-results centred row; one check-off `StardewRow` per chip (sprite for an item chip, subtitle "In season now"), the row and the box both toggle.
- `ui/crafting/CraftingDetailScreen.kt`: name (`screenTitle`, heading); rows Crafted (box), Learned (box), "Makes …" (sprite, opens the item); plank "How to learn it", fact card, "Show <villager>" row (pushes `ShellRoutes.villager(tab, name)` through `ChecklistsDependencies.push`, same tab); plank "Ingredients", item rows (open the item), category fact card.
- `ui/crafting/CraftingRoutes.kt`: `crafting/materials` and `crafting/{id}` render these; an id the table does not hold shows the recipe list (iOS 2185). A test pins that `tab/Checklists/crafting/materials` opens the picker, not a recipe with id `materials` (the literal overlaps the pattern).

## Out of scope

- Enforcing quantities.

## Acceptance criteria

- [x] `MaterialsPickerScreenTest`: choosing Wood marks it, the list's "Ingredients I have" row then reads "1 chosen" after back.
- [x] `MaterialsPickerScreenTest`: `tab/Checklists/crafting/materials` opens the picker, not a recipe with id `materials`.
- [x] `CraftingDetailScreenTest`: `(BC)10` shows "Makes Bee House" and "Wood × 40"; Crafted toggles the same row as the list's box; Mini-Jukebox's "Show Gus" pushes `tab/Checklists/villager/Gus`; `crafting/(ZZ)none` shows the list.
- [x] Goldens `crafting_materials_{light,dark}`, `crafting_detail_{light,dark}` (Bee House), `crafting_detail_friendship_light` (Mini-Jukebox).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Detail's Crafted / Learned write in place (`launchEdit`), no go-back. | iOS `toggleCrafted` / `toggleLearned` (`CraftingViewModels.swift:384-394`) set and `reload()`; `CraftingDetailHostingController` never pops. |
| File outside Scope: `ui/crafting/CraftingListScreen.kt` gains a `tab` parameter (default Checklists); a recipe opens on it. | An unknown id shows the list on any tab (iOS 2185); the list hard-coded Checklists (ASV-246). |
| The picker's `onChange` is not wired. | The list re-reads the store on its own (model KDoc); the chip tap runs from the UI scope via `launchEdit`. |
| Picker and detail show only the bar with no farm. | Same as the list and Cooking: nowhere to store a chip or a check-off. |
| Detail shows the bar title (name alone) and the name as `screenTitle` heading. | iOS sets `title = recipe.name` and draws the name heading in the content. |
| Picker golden chooses Aquamarine and "Any Fish". | Both land in the first screenful, so the golden shows a ticked item chip and a ticked category chip. |
| No new shared test helper; each test builds its own shell host. | Keeps the diff inside the ticket's Files line. |

## Close-out

- `MaterialsPickerScreen.kt` (new): bar + farm, "Search ingredients" field, no-results centred row, one check-off row per chip (row and box both toggle), item sprite or blank frame.
- `CraftingDetailScreen.kt` (new): bar + `screenTitle` heading, Crafted / Learned / "Makes …", "How to learn it" card + "Show <villager>", "Ingredients" rows + category card; unknown id → `CraftingListScreen(deps, tab)`.
- `CraftingRoutes.kt`: both routes render the screens; stale materials comment fixed; `crafting/materials` pinned by test against `crafting/{id}`.
- `CraftingListScreen.kt`: `tab` parameter (recorded above).
- Tests: `MaterialsPickerScreenTest` (4), `CraftingDetailScreenTest` (6), `CraftingDetailScreenshotTest` (5 goldens).

Files: `…/ui/crafting/{MaterialsPickerScreen,CraftingDetailScreen}.kt` (new), `…/ui/crafting/CraftingRoutes.kt`; tests `app/src/test/…/ui/crafting/{MaterialsPickerScreenTest,CraftingDetailScreenTest,CraftingDetailScreenshotTest}.kt`, goldens. About 450 lines.
