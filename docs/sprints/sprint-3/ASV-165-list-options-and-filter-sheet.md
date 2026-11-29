# ASV-165: Add saved list choices, filter pills and the Sort & filter sheet

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — |

**Parity row:** component gap for every Sprint 3 list (BACKLOG 2.10 "filter sheet, list display persistence")
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/ListDisplayOptions.swift`, `ListDisplayOptionsMenu.swift`, `Patterns/List/Tracker/TrackerListState.swift` (`relevantNowExtra`, `relevantNowOff`, section title); `docs/design-system/GUIDELINES.md` (List pattern)

**Before dispatch (orchestrator):** check `master` and open Sprint 2 PRs for an equivalent (`ListDisplayOptions`, a filter sheet). If one exists, this ticket shrinks to the missing parts and reuses it.

## Scope

- `…/ui/design/ListDisplayOptions.kt`: `ListDisplayOptions` (sort `inGame` / `alphabetical`, `showCompleted`, `extras: Map<String,String>`) and `ListDisplayOptionsStore` persisting per list id in `SharedPreferences` (one JSON value per list id; unknown keys kept). A `Flow` per list id.
- A menu model (port of `ListDisplayOptionsMenu`): sections (key, title, choices), optional Sort and Completed sections, `maximumPillRows` inline and the rest in the sheet, `changedCount` for the Sort & filter button, and a session-only mode (no list id, writes nothing; the Schedule screen uses it).
- `…/ui/design/StardewFilterSheet.kt`: the Sort & filter sheet in the iOS look (D3), every section as a pill row or toggle; and the inline pill bar under `StardewListHeader` using the existing `StardewPill`.
- `TrackerListState` constants: extra `relevantNow`, value `off` (absent = on).
- Tests: store round-trip and per-list isolation (JVM); menu model; Roborazzi goldens of the sheet and a header with two pill rows, light and dark. Catalog entry and a section in `docs/design-system/ANDROID.md`.

## Out of scope

- Any feature screen. Migrating old-app sort settings (the old app has none for these lists).

## Acceptance criteria

- [ ] `ListDisplayOptionsStoreTest`: write `villagers` extra `romance=romanceable`, a new store instance reads it back; `friendship` is untouched.
- [ ] `ListDisplayOptionsMenuTest`: pill rows beyond the maximum go to the sheet; `changedCount` counts choices that differ from defaults; session mode writes nothing to `SharedPreferences`.
- [ ] Goldens committed: `filter_sheet_{light,dark}`, `list_header_pills_{light,dark}`.
- [ ] `ANDROID.md` lists the new components with their iOS names.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

