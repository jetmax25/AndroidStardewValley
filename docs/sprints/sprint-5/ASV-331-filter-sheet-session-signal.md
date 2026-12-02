# ASV-331: Redraw the filter sheet when a session filter changes, and drop Crafting's pill-key workaround

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — |

**Backlog:** `docs/sprints/BACKLOG.md` 9.1.2 (deleted from the backlog by the sprint-5 plan). Same fix the sprint-3 close-out (#153, row 10.2.4) asks for Schedule's `scheduleFilters` mirror; Schedule itself is not edited here.
**Parity row:** — (shared list component; serves Crafting and ASV-316's Compare weapons)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/` `ListDisplayOptionsMenu` / filter sheet (grep `ListDisplayOptionsMenu`): the sheet observes the feature's state, so a session filter redraws it.

## Scope

- `ui/design/ListDisplayOptionsMenu.kt`: a "changed" signal for session filters (a version `StateFlow`, or `refresh()`), which a feature bumps when a session filter changes.
- `ui/design/StardewFilterSheet.kt` and `ui/design/StardewTrackerList.kt`: redraw on that signal as well as on the saved options; `StardewTrackerList` stops reading a `StateFlow.value` in layout (#133, #125).
- `ui/crafting/CraftingListScreen.kt` / `crafting/CraftingListModel.kt`: drop the pill-key list standing for session filters (`CraftingListScreen.kt:132`, `CraftingListMetric.filtersKey`, `:205`) and bump the signal instead.

## Out of scope

- Schedule (`ui/villagers`, #153 row 10.2.4: a follow-up once #153 merges). New lists (ASV-316 uses the signal).

## Acceptance criteria

- [ ] `StardewFilterSheetTest` (new case): with the sheet open, changing a session-only filter in the model redraws the sheet's section at once; it fails on the old code (record how).
- [ ] `CraftingListScreenTest` cases for Learned only / category / unlock kind still pass with the workaround removed; `grep -n filtersKey app/src/main` finds nothing.
- [ ] Every existing `tracker_list_*`, `crafting_*` golden unchanged.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/design/{ListDisplayOptionsMenu,StardewFilterSheet,StardewTrackerList}.kt`, `…/ui/crafting/CraftingListScreen.kt`, `…/crafting/CraftingListModel.kt`; tests. About 250 lines.
