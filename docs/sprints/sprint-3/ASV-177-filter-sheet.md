# ASV-177: Add the Sort & filter sheet

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-165, ASV-166 |

**Parity row:** component gap for every Sprint 3 list (BACKLOG 2.10 "filter sheet")
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/ListDisplayOptionsMenu.swift` (`presentSheet`), `Packages/CoreUI/Sources/CoreUI/Components/StardewFilterSheet.swift`, `StardewFilterBar.swift`, `docs/design-system/GUIDELINES.md` (List pattern)

## Scope

- `…/ui/design/StardewFilterSheet.kt`: the Sort & filter sheet in the iOS look (D3), drawn from ASV-165's menu model: every section (Sort with its in-game title such as "Hearts", Completed, every extra section) as a row of pills, as iOS `StardewFilterSheet.swift:5-8,21-24,64-81`; no switch and no Done or close button (the sheet is dismissed by the system gesture / back). Opened by the existing `StardewSortAndFilterButton`, whose badge is the model's `changedCount` (sheet sections off their default).
- Catalog entry (`app/src/debug/…/ui/design/catalog/ComponentCatalog.kt`) and `docs/design-system/ANDROID.md`.

## Out of scope

- Any feature screen.

## Acceptance criteria

- [x] `StardewFilterSheetTest` (Robolectric): choosing a pill in the sheet updates the store for a saved list and writes nothing in session mode; the button's badge counts sheet sections off their default; the sheet has no Done button and no switch.
- [x] Goldens committed: `filter_sheet_{light,dark}`, `filter_sheet_session_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The sheet is a Material `ModalBottomSheet` (`dragHandle = null`, `skipPartiallyExpanded`) whose content is exactly half the window's height, sections scrolling inside. | iOS `chrome.sheet` opens at the `.medium` detent only and cannot grow; back, swipe down and a scrim tap dismiss it as the system sheet does. |
| Sheet colour: `surfaceCard` composited over white (light) / `#1C1C1E` (dark), in `StardewFilterSheetMetric.containerColor()`. | iOS draws `surfaceCard` (55% black) over the system sheet's own opaque background; Android has no system sheet material, and a translucent sheet would show the list through it. |
| Top corners `radius.plate` (10 dp), not Material's 28. | The iOS 18–25 system sheet's corner; D3 (not Material-default). |
| Wiring: `StardewSortAndFilterButton(menu, pills)` overload (button + sheet) in `StardewFilterSheet.kt`; header screens open `StardewFilterSheet(menu, onDismiss, pills)` from `onOpenSheet`. `StardewList.kt` is unchanged. | `StardewList.kt` is not claimed by this ticket; the header already exposes `changedCount` and `onOpenSheet`. |
| Goldens show the button over `StardewFilterSheetContent` drawn on the sheet's colour and shape, not the open window. | A modal window is not a stable node capture; iOS tests the content view the same way (`StardewFilterSheetContent`). The behaviour test opens the real sheet. |
| The catalog's saved sample uses its own preferences file (`catalog_list_display_options`, id `catalog.filterSheet`). | A catalog tap must never write a real list's entry. |
| Golden samples: saved Villagers-like menu (Sort, Completed, Romance, Relevant now; "Hide completed" and "Show all" chosen → "· 2"); session-only Heart Events menu ("A–Z \| Hearts", Completed). | Covers extras, a changed badge, and the `HEARTS` in-game title; no sprite, so no tie risk on Linux CI. |

## Close-out

- `ui/design/StardewFilterSheet.kt`: `StardewFilterSheet`, `StardewFilterSheetContent`, `StardewSortAndFilterButton(menu, pills)`, `StardewFilterSheetMetric`.
- Catalog sections "Filter sheet" and "Filter sheet, session only"; goldens `app/src/test/screenshots/filter_sheet_{light,dark}.png`, `filter_sheet_session_light.png` (exact).
- `StardewFilterSheetTest`: 5 tests, all pass (saved save, session writes nothing, badge counts sheet sections, badge ignores pill rows, headings + pills only with no switch / Done / Close and the menu's words).
- `docs/design-system/ANDROID.md`: new "Filter sheet (ASV-177)" section, inventory rows updated (28 later), screenshot-test bullet.
- Validate command: `BUILD SUCCESSFUL`, every Python check ok, `EXIT=0`.

