# ASV-165: Save list choices and port the Sort & filter menu model

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | S2 ASV-127, S2 ASV-128 |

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

- [x] `ListDisplayOptionsStoreTest`: write `villagers` extra `romance=romanceable`, a new store instance reads it back; `friendship` is untouched.
- [x] `ListDisplayOptionsMenuTest`: pill rows beyond the maximum go to the sheet; `changedCount` counts sheet sections off their default (iOS `ListDisplayOptionsMenu.swift:161`), not pill rows; session mode writes nothing to `SharedPreferences`.
- [x] Golden committed: `list_header_pills_light`.
- [x] `ANDROID.md` lists the new components with their iOS names.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| `ListSort` moved to `ui/design/ListDisplayOptions.kt`; `villagers/CalendarSort.kt` keeps `typealias ListSort = ui.design.ListSort`. | The design layer imports no feature package; the alias is clean (`ListSort.IN_GAME`, `ListSort.entries` compile unchanged in every ASV-164 caller and test), so no mapping was needed. Added `ListSort.fromRaw`. |
| Own preferences file `list_display_options`, key = the list id, value = iOS's `JSONEncoder` JSON (`sort`, `showCompleted`, `extras`), written with `org.json`. | One JSON value per list id as the ticket says; a separate file keeps list ids from colliding with the app's other default-preference keys, so no `listDisplayOptions.` prefix is needed. Same JSON as iOS, so a later import or comparison needs no translation. |
| An entry that is not JSON, misses a field, has a wrong type or a sort this build does not know reads as the list's `fallback` (whole entry). Unknown top-level keys and unknown extras are kept on save. | iOS's synthesized `Decodable` fails the same way and falls back (`ListDisplayOptionsStore.options`); keeping unknown keys is the ticket's "unknown keys kept". |
| `ListDisplayOptionsStore.observe(listId)` is a `callbackFlow` on the preference listener, `distinctUntilChanged`, emitting only for that list's key. | Same pattern as `FarmStore.selectedFarmId()`; per-list isolation. |
| Menu is a plain Kotlin class with `options: StateFlow` and two factories, `saved(listId, store, …)` and `sessionOnly(…)` (no list id, never touches a store). | Compose screens collect the flow; session mode cannot write because it holds no store. |
| A section's fallback is the choice marked `isDefault` (`Section.fallback`), read from the menu's `fallback: ListDisplayOptions` for Sort and Completed. | iOS SVG-478: a default is a choice declared on the section; `changedCount` = sheet sections off it (`ListDisplayOptionsMenu.swift:161`). |
| `InGameSort.HEARTS` (title "Hearts", after A–Z) lives in the design layer beside `STANDARD`. | Heart Events is the one sprint-3 user; the ticket names its shape. The stored value stays `inGame`. |
| `Layout.select(pillSection, pillChoice)` maps `StardewListHeader`'s `onSelectPill` back to the model by row and choice position. | Reuses `StardewListHeader` unchanged (no new drawing); pill words are not unique keys across sections. |
| `TrackerListState` is an object holding the persisted constants (`relevantNow` / `off`), the section words and `relevantNowSection(menu)`. | Ticket scope is the constants; the section builder is iOS `makeMenu`'s, shared by `events` and `friendship`. The rest of the tracker pattern is later. |
| iOS `CustomSort` not ported. | No sprint-3 list has one; its key would sit in `extras`, which are kept. |
| Menu words ("Sort", "A–Z", "Missing", …) are English constants on `ListDisplayOptionsMenu`. | Same precedent as `StardewComponentStrings` until S9 (D9). |
| Golden in its own class `ListDisplayOptionsScreenshotTest` under `app/src/test/`, Heart Events-like content, `sessionOnly` menu. | `ComponentScreenshotTest`/`ComponentCatalog` go to ASV-166 next; a session menu keeps the shot independent of preferences. |

## Close-out

- Files: `…/ui/design/ListDisplayOptions.kt` (`ListSort`, `ListDisplayOptions`, `ListDisplayOptionsStore`, `TrackerListState`), `…/ui/design/ListDisplayOptionsMenu.kt` (`ListDisplayOptionsMenu`, `Choice`, `Section`, `InGameSort`, `Layout`), `…/villagers/CalendarSort.kt` (typealias only), `docs/design-system/ANDROID.md` (new "List display options (ASV-165)" section, INVENTORY rows, counts, screenshot list).
- Tests (`app/src/test/…/ui/design/`): `ListDisplayOptionsStoreTest` 8 (villagers `romance=romanceable` read back by a new store, `friendship` untouched and absent from the file; round trip; iOS JSON form; iOS-encoded entry decodes; unknown keys kept; broken entry → fallback; `withExtra`; `observe` emits for its own list only), `ListDisplayOptionsMenuTest` 14 (section order; pill rows past 2 go to the sheet; unknown pill key skipped; "Missing | All"; `changedCount` counts sheet sections only — 0 with two pill rows off default, 2 with two sheet sections off, 4 with no pills; no-default section never counts; save reaches a new menu, other list untouched; pill select writes same entry; session mode writes nothing (`preferences.all` empty after 3 choices + reload); Heart Events "A–Z | Hearts" with A–Z default, stored `inGame`; standard "In-game | A–Z"; saved beats fallback, nothing written until chosen; `reload`; empty sheet), `ListDisplayOptionsScreenshotTest` 1. All pass (`tests="8"/"14"/"1" failures="0" errors="0"`).
- Golden: `app/src/test/screenshots/list_header_pills_light.png` (recorded with `recordRoborazziDebug`; `verifyRoborazziDebug` passes): search field, "Sort & filter · 1", pill rows "A–Z | Hearts" and "Missing | All".
- Validate command green: `BUILD SUCCESSFUL in 1m 18s`, `Reference data ok. 830 image names checked…`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- Left for later: the filter sheet (ASV-177); feature screens wire their list ids and extras.
