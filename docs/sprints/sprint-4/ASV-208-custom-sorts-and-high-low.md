# ASV-208: Add custom sorts and the High / Low order section to the Sort & filter menu

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — (S3 ASV-165, ASV-177 merged) |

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

- [x] `ListDisplayOptionsMenuTest`: a custom sort saves `{"sort":"inGame","showCompleted":true,"extras":{"listDisplayOptions.customSort":"price"}}` (iOS JSON, asserted as a string); choosing A–Z clears it; an unknown saved custom key reads as the fallback sort; `highLow` defaults to "Low to high" and "High to low" counts as one change in `Layout.changedCount`; existing tests unchanged.
- [x] The filter sheet golden `filter_sheet_light` is unchanged (no list uses a custom sort yet).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `customSorts` sits just before `onChange` in `saved(...)` / `sessionOnly(...)`, not right after `store` as in iOS. | Positional callers (`saved("events", store, …)`) and trailing-lambda `onChange` callers both keep compiling; only a caller passing `onChange` as the ninth positional argument would not, and none does. |
| `ListDisplayOptions.customSort` is a read-only property plus `withCustomSort(key)` (and the persisted key `CUSTOM_SORT_EXTRA`), not a `var`. | `ListDisplayOptions` is an immutable data class; `withCustomSort` mirrors the existing `withExtra`. The JSON stays iOS's three fields. |
| `Section` gains `toggleTitle: String? = null` as a trailing defaulted field (both constructors). | iOS `Section.toggleTitle`; every existing `Section(...)` call compiles unchanged. Nothing draws it yet (toggle pill out of scope). |
| The custom-sort test also asserts the saved JSON after choosing A–Z (`{"sort":"alphabetical","showCompleted":true,"extras":{}}`) and that "Price" counts as one change. | Shows the clear writes the extra away rather than leaving a stale key. |

## Close-out

- `ListDisplayOptions.customSort` / `withCustomSort` over extra `listDisplayOptions.customSort`; `ListDisplayOptionsMenu.CustomSort(key, title)`; `customSorts` on `saved` / `sessionOnly` (default empty); sort section lists in-game, A–Z, then custom sorts; standard picks clear `customSort`; an unknown saved key marks the fallback sort; `isDefault` reads `fallback.customSort` by the same rule. `Section.toggleTitle`, `Section.highLow(isHighFirst, select)` ("Order"; "Low to high" default, "High to low"; "High / Low"). "Not ported: CustomSort" note removed; ANDROID.md row updated.
- Tests (`ListDisplayOptionsMenuTest`, 17/17): `customSort_outranksAndIsClearedByTheStandardOnes` (iOS :141, plus the iOS JSON string), `unknownStoredCustomSort_marksTheSortTheListFallsBackTo` (:156), `orderSection_defaultsToLowToHigh_soHighToLowCounts` (:338). Existing tests unchanged.
- No screenshot changed; `verifyRoborazziDebug` passes against the committed `filter_sheet_light.png`.
- Validate command: `BUILD SUCCESSFUL`, then the four checkers ok (`guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`).
