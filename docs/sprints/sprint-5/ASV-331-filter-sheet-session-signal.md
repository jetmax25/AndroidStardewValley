# ASV-331: Redraw the filter sheet when a session filter changes, and drop Crafting's pill-key workaround

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — |

**Backlog:** `docs/sprints/BACKLOG.md` 9.1.2 (deleted from the backlog by the sprint-5 plan). Its signal is what Schedule needs to drop its `scheduleFilters` mirror (BACKLOG 10.2.4, ASV-344); Schedule itself is not edited here.
**Parity row:** — (shared list component; serves Crafting and ASV-316's Compare weapons)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/` `ListDisplayOptionsMenu` / filter sheet (grep `ListDisplayOptionsMenu`): the sheet observes the feature's state, so a session filter redraws it.

## Scope

- `ui/design/ListDisplayOptionsMenu.kt`: a "changed" signal for session filters (a version `StateFlow`, or `refresh()`), which a feature bumps when a session filter changes.
- `ui/design/StardewFilterSheet.kt` and `ui/design/StardewTrackerList.kt`: redraw on that signal as well as on the saved options; `StardewTrackerList` stops reading a `StateFlow.value` in layout (#133, #125).
- `ui/crafting/CraftingListScreen.kt` / `crafting/CraftingListModel.kt`: drop the pill-key list standing for session filters (`CraftingListScreen.kt:132`, `CraftingListMetric.filtersKey`, `:205`) and bump the signal instead.

## Out of scope

- Schedule (ASV-344 uses the signal). New lists (ASV-316 uses the signal).

## Acceptance criteria

- [x] `StardewFilterSheetTest` (new case): with the sheet open, changing a session-only filter in the model redraws the sheet's section at once; it fails on the old code (record how).
- [x] `CraftingListScreenTest` cases for Learned only / category / unlock kind still pass with the workaround removed; `grep -n filtersKey app/src/main` finds nothing.
- [x] Every existing `tracker_list_*`, `crafting_*` golden unchanged.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The signal is `ListDisplayOptionsMenu.revision: StateFlow<Int>` bumped by `refresh()`, separate from `options`; `refresh()` writes nothing and calls no `onChange`. | A session filter must never reach the store or a feature's `onChange` (which redraws from saved options); a counter is the smallest observable "changed" signal and needs no equality on feature state. |
| `StardewFilterSheetContent` and the `StardewSortAndFilterButton(menu)` overload collect `revision` next to `options` and still work the layout out on each draw (no `remember`). | Other lists' sheets (Fishing, Museum, Cooking …) keep exactly today's redraw behaviour; only a `refresh()` adds a redraw. |
| `StardewTrackerList` now remembers the layout on `(menu, options, revision, rows, pills)` instead of re-reading it on every draw. | Every input the sections read is observed: saved options, session filters (`refresh()`), and rows ("Relevant now"). Books' Kind pill keeps redrawing through its `rows` (kind rows). The existing #125 case (`sortAndFilterCount_followsTheRows_notOnlyTheOptions`) still passes. |
| Crafting's `resolve(NoMatches)` clears the filters through the same `filtered {}` path, so it also signals. | One write path for session filters; the open sheet cannot go stale after "No matches". |
| Added two `CraftingListScreenTest` cases (category, unlock kind in the sheet) next to the existing Learned only case. | The criterion names all three; only Learned only had a case. |
| Kept `filters` in Crafting's header `layout` remember keys (`:131`). | Outside the two lines the lane assigns this ticket (`:132`, `:205`); it already redraws the header correctly. |

## Close-out

- Files: `ui/design/ListDisplayOptionsMenu.kt` (`revision`, `refresh()`), `ui/design/StardewFilterSheet.kt` (sheet and button collect `revision`), `ui/design/StardewTrackerList.kt` (layout remembered on options, revision, rows, pills), `ui/crafting/CraftingListScreen.kt` (pill-key workaround and `filtersKey` removed), `crafting/CraftingListModel.kt` (`filtered` calls `menu.refresh()`); tests in `StardewFilterSheetTest`, `StardewTrackerListTest`, `CraftingListScreenTest`. About 160 lines.
- Tests: `StardewFilterSheetTest.openSheet_redrawsAtOnce_whenTheModelChangesASessionFilter`, `StardewTrackerListTest.sortAndFilterCount_followsASessionFilter_onTheMenusRefresh`, `CraftingListScreenTest.aCategory_inTheSheet_isShownChosen_andLeavesItsRecipes`, `…anUnlockKind_inTheSheet_isShownChosen_andLeavesItsRecipes`; `learnedOnly_inTheSheet_isShownChosen_andEmptiesTheList` still passes.
- Lock proof (how the new cases fail without the change): (1) deleting the two `menu.revision.collectAsState()` reads in `StardewFilterSheet.kt` and dropping `revision` from the tracker list's `remember` keys fails `openSheet_redrawsAtOnce_…` (the "Learned only" pill stays unselected) and `sortAndFilterCount_followsASessionFilter_…` (count stays null): 17 run, 2 failed. (2) Deleting `menu.refresh()` from `CraftingListModel.filtered` fails all three Crafting sheet cases (Learned only, category, unlock kind): 11 run, 3 failed. On the pre-ticket code the new design cases do not compile (`refresh()` does not exist).
- `grep -n filtersKey app/src/main`: no output.
- Goldens: `verifyRoborazziDebug` in the validate run passes with no golden re-recorded.
- Other session filters checked: Fishing's Season, Museum's Kind and Books' Kind are pill rows (their `PILL_SECTIONS` / `PILL_KEYS`), never sheet sections, and their screens redraw the pills already, so none needs the signal today. Schedule (ASV-344) and Compare weapons (ASV-316) adopt it.

Original estimate: Files: `…/ui/design/{ListDisplayOptionsMenu,StardewFilterSheet,StardewTrackerList}.kt`, `…/ui/crafting/CraftingListScreen.kt`, `…/crafting/CraftingListModel.kt`; tests. About 250 lines.
