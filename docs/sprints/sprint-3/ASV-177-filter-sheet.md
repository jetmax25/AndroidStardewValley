# ASV-177: Add the Sort & filter sheet

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-165, ASV-166 |

**Parity row:** component gap for every Sprint 3 list (BACKLOG 2.10 "filter sheet")
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/ListDisplayOptionsMenu.swift` (`presentSheet`), `Packages/CoreUI/Sources/CoreUI/Components/StardewFilterSheet.swift`, `StardewFilterBar.swift`, `docs/design-system/GUIDELINES.md` (List pattern)

## Scope

- `…/ui/design/StardewFilterSheet.kt`: the Sort & filter sheet in the iOS look (D3), drawn from ASV-165's menu model: every section (Sort with its in-game title such as "Hearts", Completed, every extra section) as a row of pills, as iOS `StardewFilterSheet.swift:5-8,21-24,64-81`; no switch and no Done or close button (the sheet is dismissed by the system gesture / back). Opened by the existing `StardewSortAndFilterButton`, whose badge is the model's `changedCount` (sheet sections off their default).
- Catalog entry (`app/src/debug/…/ui/design/catalog/ComponentCatalog.kt`) and `docs/design-system/ANDROID.md`.

## Out of scope

- Any feature screen.

## Acceptance criteria

- [ ] `StardewFilterSheetTest` (Robolectric): choosing a pill in the sheet updates the store for a saved list and writes nothing in session mode; the button's badge counts sheet sections off their default; the sheet has no Done button and no switch.
- [ ] Goldens committed: `filter_sheet_{light,dark}`, `filter_sheet_session_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

