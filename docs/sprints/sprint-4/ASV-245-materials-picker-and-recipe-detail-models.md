# ASV-245: Port the "Ingredients I have" picker and recipe detail models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-244 |

**Parity row:** `docs/parity/MATRIX.md` → Crafting (+ craft-from-materials)
**iOS reference (at `034ccf35`):** `Packages/CraftingFeature/Sources/CraftingFeature/CraftingViewModels.swift:219-307` (`ChipRow`, `MaterialsPickerViewModel`: chips 261-272, reload 280-290, `isInSeason` 293-297, toggle 300-306), 316-409 (`CraftingDetailViewModel`); tests `CraftingDetailAndSearchTests.swift`, `MaterialsFilterTests.swift`.

## Scope

Under `app/src/main/java/com/pickledgames/stardewvalleyguide/crafting/`:

- `MaterialsPickerModel.kt`: every distinct ingredient chip across all recipes (first seen wins), title = item graph name (else raw id) or "Any <Category>", sorted by `(title, id)`; search on title with `StardewListSearch` and its `noResultsMessage`; "In season now" when the item has sources, none season-less, the farm's season among them and fewer than four seasons (a category never); `toggle(chipId)` writes the sorted JSON text (ASV-244) and notifies the list.
- `CraftingDetailModel.kt`: null for an unknown recipe id; `isCrafted`/`isLearned` and their toggles; "Makes <name>" / "Makes Torch × 5"; item ingredient rows "Wood × 50" in recipe order (each opens the item); category lines "Any Fish"; unlock text "<category> · <unlock.text>"; `villagerTitle` "Show <villagerId>" only for a friendship unlock with a villager.

## Out of scope

- Screens (ASV-247). Quantities are shown, never enforced (iOS Scope 3).

## Acceptance criteria

- [ ] `MaterialsPickerModelTest` (against `CraftingRecipes.json`/`Items.json`): 89 chips, two of them categories (`category:Fish` "Any Fish", `category:Wild Seeds` "Any Wild Seeds"); toggling a chip twice leaves no `materials` text; a farm in Spring marks Wild Horseradish "In season now", in Summer it does not, and Wood never (checked against `Items.json` sources); search "zzz" gives `No results for “zzz”`.
- [ ] `CraftingDetailModelTest`: `(BC)10` reads "Makes Bee House" and four ingredient rows starting "Wood × 40"; Mini-Jukebox's `villagerTitle` is "Show Gus"; a skill-level recipe has none; unknown id → null; iOS `CraftingDetailAndSearchTests` cases ported (cite names).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)

Files: `…/crafting/{MaterialsPickerModel,CraftingDetailModel}.kt` (new); tests `app/src/test/…/crafting/{MaterialsPickerModelTest,CraftingDetailModelTest}.kt`. About 450 lines.
