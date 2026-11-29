# ASV-177: Add the Sort & filter sheet

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-165, ASV-166, S2 ASV-127 |

**Parity row:** component gap for every Sprint 3 list (BACKLOG 2.10 "filter sheet")
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/ListDisplayOptionsMenu.swift` (`presentSheet`), `Packages/CoreUI/Sources/CoreUI/Components/StardewFilterSheet.swift`, `StardewFilterBar.swift`, `docs/design-system/GUIDELINES.md` (List pattern)

## Scope

- `…/ui/design/StardewFilterSheet.kt`: the Sort & filter sheet in the iOS look (D3), drawn from ASV-165's menu model: Sort (with the in-game title, e.g. "Hearts"), Completed, and every extra section as a pill row; a section with two choices whose meaning is on/off as a switch (Sprint 2 ASV-127's `StardewSwitch`); Done closes it. Opened by the existing `StardewSortAndFilterButton`, whose badge is the model's `changedCount`.
- Catalog entry (`app/src/debug/…/ui/design/catalog/ComponentCatalog.kt`) and `docs/design-system/ANDROID.md`.

## Out of scope

- Any feature screen.

## Acceptance criteria

- [ ] `StardewFilterSheetTest` (Robolectric): choosing a pill in the sheet updates the store for a saved list and writes nothing in session mode; the button's badge counts changed sections.
- [ ] Goldens committed: `filter_sheet_{light,dark}`, `filter_sheet_session_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

