# ASV-244: Store crafted, learned and materials, and port the recipe list model

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Crafting (+ craft-from-materials)
**iOS reference (at `034ccf35`):** `Packages/CraftingFeature/Sources/CraftingFeature/CraftingProgress.swift:5-83`; `CraftingFeature.swift:66-84` (`IngredientChip`); `CraftingText.swift:5-29`; `CraftingViewModels.swift:10-214` (`CraftingRow` 10-17, list id/placeholder/section keys 36-48, `reload` 101-134, `hasMaterials` 137-139, `toggleCrafted` 142-145, filter sections 167-198, `resolve` 201-213); tests `CraftingListViewModelTests.swift`, `MaterialsFilterTests.swift`.

## Scope

Paths under `app/src/main/java/com/pickledgames/stardewvalleyguide/crafting/`.

- `CraftingProgress.kt`: domains `CRAFTING = "crafting"` (completion per recipe id, e.g. `(BC)10`) and `CRAFTING_LEARNED = "craftingLearned"`; text id `MATERIALS_ID = "materials"` under `crafting`, a JSON array of chip ids **sorted**, no text when empty, unreadable text = none (iOS 67-82). Through `FarmStore` (`setCompleted`, `setText`, `progress`); per-player by `ProgressScope` (already classified). `craftedCount` = crafted recipes with `countsForPerfection` / recipes with `countsForPerfection`.
- `IngredientChip`: id = the ingredient's `itemId`, else `category:<Name>`.
- `CraftingStrings.kt`: unlock-kind titles, `quantity` ("Wood × 50"), "Crafted X / Y", "Learned", "None chosen", "N chosen", list words.
- `CraftingListModel.kt`: rows over `craftingRecipeRows()` (reused from `search/providers/WorldSearchRows.kt`, iOS loader order), subtitle `"<category> · <unlock.text>"` then " · Learned"; sort in-game `(inGameOrder, name)` or A–Z `(name, inGameOrder)`; search on name; session filters (not saved) Materials / Learned / Category (A–Z of categories) / Unlock (iOS `Kind.allCases` order); `ListDisplayOptionsMenu.saved(listId = "crafting", fallback = showCompleted false)`, section keys `Materials`, `Learned`, `Category`, `Unlock`; empty state and `resolve`; `toggleCrafted` re-reads. Exposed as a `StateFlow` over `FarmStore.currentFarm()`.

## Out of scope

- The materials picker and recipe detail models (ASV-245); screens (ASV-246, 247).
- Save import writes (S6); co-op player choice (S6: host player id).

## Acceptance criteria

- [x] `CraftingProgressTest`: ticking `(BC)10` writes `tracker_progress(domain="crafting", entityId="(BC)10", completed=1)`; learned writes `craftingLearned`; materials `{"(O)388","category:Fish"}` stored as text `["(O)388","category:Fish"]` under `crafting`/`materials`, empty set clears the text; text `"oops"` reads as none.
- [x] `CraftingListModelTest` (checked against `CraftingRecipes.json`): 150 rows; header "Crafted 0 / 149" (149 rows count for Perfection); Bee House subtitle "Artisan Equipment · Reach Farming level 3"; with materials `(O)388, (O)382, (O)335, (O)724` chosen and "I have the materials" on, Bee House is shown; hide-completed default hides a crafted recipe; Category filter offers 17 categories A–Z; every iOS `CraftingListViewModelTests` / `MaterialsFilterTests` case ported (cite names).
- [x] Saved options JSON for list `crafting` holds only sort and showCompleted (filters never saved).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Domain constants live in `crafting/CraftingProgress.kt`, not `farm/ProgressScope.kt`. | `ProgressScope` already classifies `crafting`/`craftingLearned` by literal; no edit to a shared farm file. The test asserts the constant equals the classified name. |
| Reuse `craftingRecipeRows()` and `CraftingRecipeRow`. | Already typed with every field iOS reads (search ASV-140); no second table type. |
| `CraftingListModel` takes a `CoroutineScope` and exposes `state` via `stateIn(scope, Eagerly)`; `forCurrentFarm` maps `FarmStore.currentFarm()` to a `CraftingProgress` per farm id and `flatMapLatest`s its snapshot. | Ticket asks for a `StateFlow` over `currentFarm()`; a farm switch re-reads progress (iOS `CraftingFarmObserver`). |
| `CraftingProgress` is a per-farm class (like `HeartEventProgress`) with `snapshot()` reading both domains in one `combine`, plus suspend toggles under a `Mutex`. | Two store observers for the whole list, never one per recipe; toggle reads the store then writes (iOS `toggleCrafted` re-read). |
| Materials decode is strict: text must be a JSON array whose every element is a string, else none. | iOS `JSONDecoder().decode([String].self)` fails on any non-string element; org.json alone is lenient. |
| Sorting compares names with plain `String.compareTo` (case-sensitive), not case-insensitive. | iOS compares `(name, inGameOrder)` tuples with Swift `<`. |
| iOS "check-off" counting (`CheckOffCountingStore`) is ported as "chips write only the text slot, filters write no row". | Android has no check-off hook yet; the persisted effect is what can be asserted. |
| iOS picker-only cases (`testThePickerOffersEveryDistinctIngredientOnce`, `testInSeasonNowFollowsTheFarmsSeason`, `testAnAllYearItemHasNoBadge`, the chip-title half of `testACategoryIngredientIsItsOwnChip`, the picker placeholder) are left to ASV-245. | They test `MaterialsPickerViewModel`, which ASV-245 ports (its ticket cites `MaterialsFilterTests` too). |

## Close-out

- `crafting/CraftingProgress.kt`: domains, `MATERIALS_ID`, `CraftingSnapshot`, `CraftingProgress` (crafted/learned/materials over `FarmStore`), `craftedCount`, `IngredientChip`.
- `crafting/CraftingStrings.kt`: titles, unlock-kind titles, `quantity`, `crafted`, `chosen`.
- `crafting/CraftingListModel.kt`: `CraftingUnlockKind`, `CraftingRow`, `CraftingFilters`, `CraftingListState`, `CraftingListModel` (+ `forCurrentFarm`).
- Tests: `CraftingProgressTest` (9), `CraftingListModelTest` (24: 6 against `CraftingRecipes.json`, 12 iOS `CraftingListViewModelTests` cases + all-done, 5 iOS `MaterialsFilterTests` list-side cases); `testAnUnsourcedChipIsSaved` is in `CraftingProgressTest`.

Files: `…/crafting/{CraftingProgress,CraftingStrings,CraftingListModel}.kt` (new); tests `app/src/test/…/crafting/{CraftingProgressTest,CraftingListModelTest}.kt`. About 550 lines.
