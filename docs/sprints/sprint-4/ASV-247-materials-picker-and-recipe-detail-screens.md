# ASV-247: Build the "Ingredients I have" picker and the recipe page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-243, ASV-245, ASV-246 (`CraftingRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Crafting (+ craft-from-materials)
**iOS reference (at `034ccf35`):** `Packages/CraftingFeature/Sources/CraftingFeature/CraftingViews.swift:85-126` (picker), 129-165 (its own search field), 169-223 (detail); `CraftingFeature.swift:163-208` (bar titles, re-read on appear); `AppShellCoordinator.swift:1075-1078` (friendship unlock → villager on the same stack), 2180-2185 (search: unknown id falls back to the list).

## Scope

- `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/crafting/MaterialsPickerScreen.kt`: bar "Ingredients I have" + farm; `StardewSearchField` ("Search ingredients"); the no-results centred row; one check-off `StardewRow` per chip (sprite for an item chip, subtitle "In season now"), the row and the box both toggle.
- `ui/crafting/CraftingDetailScreen.kt`: name (`screenTitle`, heading); rows Crafted (box), Learned (box), "Makes …" (sprite, opens the item); plank "How to learn it", fact card, "Show <villager>" row (pushes `ShellRoutes.villager(tab, name)` through `ChecklistsDependencies.push`, same tab); plank "Ingredients", item rows (open the item), category fact card.
- `ui/crafting/CraftingRoutes.kt`: `crafting/materials` and `crafting/{id}` render these; an id the table does not hold shows the recipe list (iOS 2185). A test pins that `tab/Checklists/crafting/materials` opens the picker, not a recipe with id `materials` (the literal overlaps the pattern).

## Out of scope

- Enforcing quantities.

## Acceptance criteria

- [ ] `MaterialsPickerScreenTest`: choosing Wood marks it, the list's "Ingredients I have" row then reads "1 chosen" after back.
- [ ] `MaterialsPickerScreenTest`: `tab/Checklists/crafting/materials` opens the picker, not a recipe with id `materials`.
- [ ] `CraftingDetailScreenTest`: `(BC)10` shows "Makes Bee House" and "Wood × 40"; Crafted toggles the same row as the list's box; Mini-Jukebox's "Show Gus" pushes `tab/Checklists/villager/Gus`; `crafting/(ZZ)none` shows the list.
- [ ] Goldens `crafting_materials_{light,dark}`, `crafting_detail_{light,dark}` (Bee House), `crafting_detail_friendship_light` (Mini-Jukebox).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/ui/crafting/{MaterialsPickerScreen,CraftingDetailScreen}.kt` (new), `…/ui/crafting/CraftingRoutes.kt`; tests `app/src/test/…/ui/crafting/{MaterialsPickerScreenTest,CraftingDetailScreenTest,CraftingDetailScreenshotTest}.kt`, goldens. About 450 lines.
