# ASV-208: Add custom sorts and the High / Low order section to the Sort & filter menu

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — (S3 ASV-165, ASV-177 merged) |

**Parity row:** `docs/parity/MATRIX.md` → Cooking (and Crops in S6, which uses the same two pieces)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/ListDisplayOptions.swift:25-31` (`customSort`, stored in `extras["listDisplayOptions.customSort"]`); `ListDisplayOptionsMenu.swift:60-112` (`Section.toggleTitle`, `Section.highLow(isHighFirst:select:)`: "Low to high" (default) then "High to low", section key and title "Order", pill word "High / Low"), `:139-176, 203-213, 325-350` (`CustomSort`: extra entries in the sort section after the standard ones; picking one sets `customSort`, picking a standard sort clears it; a saved key the list no longer offers falls back); tests `Packages/CoreUI/Tests/CoreUITests/ListDisplayOptionsTests.swift:141` (`testACustomSortOutranksAndIsClearedByTheStandardOnes`), `:156` (`testAnUnknownStoredCustomSortMarksTheSortTheListFallsBackTo`), `:338` (`testTheOrderSectionDefaultsToLowToHighSoHighToLowCounts`).

## Scope

- `…/ui/design/ListDisplayOptions.kt`: `ListDisplayOptions.customSort` (get/with) over extra `listDisplayOptions.customSort`; the JSON stays iOS's (no new top-level field).
- `…/ui/design/ListDisplayOptionsMenu.kt`: `CustomSort(key, title)` list on `saved(...)` / `sessionOnly(...)` as a new parameter `customSorts: List<CustomSort> = emptyList()` (defaulted, so the parallel callers in ASV-202…206, 241 and 244 compile whichever merges first); the sort section lists in-game, A–Z, then each custom sort; `isOn` and `isOffDefault` honour `customSort`; `Section.toggleTitle` and `Section.highLow(isHighFirst, select)`. Remove the "Not ported: CustomSort" note.
- `docs/design-system/ANDROID.md`: one line on custom sorts and High / Low.

Files: `…/ui/design/ListDisplayOptions.kt`, `…/ui/design/ListDisplayOptionsMenu.kt`, `test/…/ui/design/ListDisplayOptionsMenuTest.kt` (extended; the cases above ported), `docs/design-system/ANDROID.md`.

## Out of scope

- Drawing a toggle pill in the list header (Cooking keeps High / Low in the sheet, iOS `CookingListViewController.swift:30-31`). Crops (S6).

## Acceptance criteria

- [ ] `ListDisplayOptionsMenuTest`: a custom sort saves `{"sort":"inGame","showCompleted":true,"extras":{"listDisplayOptions.customSort":"price"}}` (iOS JSON, asserted as a string); choosing A–Z clears it; an unknown saved custom key reads as the fallback sort; `highLow` defaults to "Low to high" and "High to low" counts as one change in `Layout.changedCount`; existing tests unchanged.
- [ ] The filter sheet golden `filter_sheet_light` is unchanged (no list uses a custom sort yet).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
