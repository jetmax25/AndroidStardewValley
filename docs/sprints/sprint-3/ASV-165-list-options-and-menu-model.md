# ASV-165: Save list choices and port the Sort & filter menu model

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | S2 ASV-127, S2 ASV-128 |

**Parity row:** component gap for every Sprint 3 list (BACKLOG 2.10 "filter sheet, list display persistence")
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Components/ListDisplayOptions.swift`, `ListDisplayOptionsMenu.swift`, `Patterns/List/Tracker/TrackerListState.swift` (`relevantNowExtra`, `relevantNowOff`, section title); `docs/design-system/GUIDELINES.md` (List pattern)

**Before dispatch (orchestrator):** check `master` and open Sprint 2 PRs for an equivalent (`ListDisplayOptions`, a filter sheet). If one exists, this ticket shrinks to the missing parts and reuses it.

## Scope

- `…/ui/design/ListDisplayOptions.kt`: `ListDisplayOptions` (sort `inGame` / `alphabetical`, `showCompleted`, `extras: Map<String,String>`) and `ListDisplayOptionsStore` persisting per list id in `SharedPreferences` (one JSON value per list id; unknown keys kept). A `Flow` per list id.
- A menu model (port of `ListDisplayOptionsMenu`): sections (key, title, choices, a `fallback` choice), optional Sort and Completed sections with `InGameSort(title, followsAlphabetical)` (Heart Events' default is A–Z and its in-game choice is titled "Hearts"), `maximumPillRows` inline and the rest in the sheet, `changedCount` for the Sort & filter button, and a session-only mode (no list id, writes nothing; the Schedule screen uses it).
- The inline pill rows already exist (`StardewListHeader`, `ui/design/StardewList.kt:301-339`): the menu model feeds them (a `pillSections()` mapping to `StardewPillSection`); no new drawing. The sheet is ASV-177.
- `TrackerListState` constants: extra `relevantNow`, value `off` (absent = on).
- Tests: store round-trip and per-list isolation (JVM); menu model (JVM); one golden of `StardewListHeader` fed by the model with two pill rows. A section in `docs/design-system/ANDROID.md`.

## Out of scope

- Any feature screen. Migrating the old app's view preferences (`VillagersFragment` `SORT_BY_TAB_INDEX`, `VillagerFragment` `FILTER_BY_TAB_INDEX`, `BirthdaysFragment` `SEASON_INDEX`): view choices, not progress, so outside D10.

## Acceptance criteria

- [ ] `ListDisplayOptionsStoreTest`: write `villagers` extra `romance=romanceable`, a new store instance reads it back; `friendship` is untouched.
- [ ] `ListDisplayOptionsMenuTest`: pill rows beyond the maximum go to the sheet; `changedCount` counts sheet sections off their default (iOS `ListDisplayOptionsMenu.swift:161`), not pill rows; session mode writes nothing to `SharedPreferences`.
- [ ] Golden committed: `list_header_pills_light`.
- [ ] `ANDROID.md` lists the new components with their iOS names.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

