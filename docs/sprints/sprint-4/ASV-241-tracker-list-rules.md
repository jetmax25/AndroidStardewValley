# ASV-241: Port the tracker list's rules (rows, sections, empty state, menu)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Quests + special orders; Secret notes + lost books; Raccoon requests, books, fish ponds (shared list pattern)
**iOS reference (at `034ccf35`):** `Packages/CoreUI/Sources/CoreUI/Patterns/List/Tracker/TrackerRow.swift:14-45`; `TrackerListState.swift:13-194` (`visibleRows` 74-89, `sections` 99-111, `emptyState` 116-127, `progress` 131-133, `offersRelevantNow` 136-138, `makeMenu` 150-180); `TrackerListView.swift:93-105` (`resolve`); tests `Packages/CoreUI/Tests/CoreUITests/TrackerListStateTests.swift`.

## Scope

- New `app/src/main/java/com/pickledgames/stardewvalleyguide/ui/design/TrackerList.kt` (pure Kotlin, no Compose):
  - `interface TrackerRow` with iOS defaults: `id`, `title`, `isCompleted`, `inGameOrder` required; `subtitle`, `sectionTitle`, `relevantNow`, `linkedItemId`, `trailingText`, `badge` null and `isToggleable` true by default.
  - `TrackerSection<R>(title: String?, rows)`.
  - `TrackerListRules(options: ListDisplayOptions)`: `visibleRows(rows, search)` (search on title and subtitle, case-insensitive; then hide-completed; then "Relevant now" drops only `relevantNow == false`; sort in-game, or A–Z with `inGameOrder` breaking ties); `sections(rows, search)` (a section keeps the lowest `inGameOrder` among **all** its rows, whatever the sort; empty sections left out); `emptyState(rows, search)` (via the existing `ListEmptyState.resolve`); `progress(rows, title, icon)` → `StardewPlankForm.Progress`; `offersRelevantNow(rows)`.
  - `trackerMenu(listId, store, rows, showsCompletedSection = true, fallback, extraSections, onChange)`: `ListDisplayOptionsMenu.saved` plus the existing `TrackerListState.relevantNowSection(menu)` first among the extras, only while `offersRelevantNow(rows())`.
  - `trackerResolve(empty, search)`: the empty state's way out as a display-choice change (all done → show completed; no matches → clear the search, or with no search turn Relevant now off). Never a completion write.

## Out of scope

- The Compose list (ASV-242). Regular-width columns (`StardewAdaptiveColumns`, iOS 21-22 of `TrackerListView.swift`): tablet layout is S9 (D5).
- Changing `TrackerListState` (persisted constants stay in `ListDisplayOptions.kt`, ASV-165).

## Acceptance criteria

- [x] `TrackerListRulesTest` ports every case of iOS `TrackerListStateTests.swift` (cite each iOS test name in the Kotlin test name or a comment): search order, hide-completed, Relevant now ignoring `null`, A–Z tie-break, section order stable under A–Z, `emptyState` all-done vs nothing-matches (with and without a search), progress counts all rows, menu offers "Relevant now" only when some row has a non-null `relevantNow`, `showsCompletedSection = false` leaves "Completed" out.
- [x] Saved JSON after choosing "Show all" is `{"sort":"inGame","showCompleted":…,"extras":{"relevantNow":"off"}}` under the list id (iOS persisted form).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Rules in a new `TrackerList.kt`, not in `ListDisplayOptions.kt`. | Keeps ASV-165's file untouched; the S3 friendship list keeps its own model. |
| `TrackerRow.id` is a `String` (iOS: any `Identifiable.id`). | Every part-B domain keys rows by a string entity id (`tracker_progress.entity_id`); a generic id would only add a type parameter to ASV-242. |
| Search goes through the shared `StardewListSearch` (trimmed, case- and accent-insensitive). | Same matcher as every other Android list; iOS `localizedCaseInsensitiveContains` is case-insensitive only, so an accented title also matches its unaccented query here (a strict superset). |
| A–Z uses `java.text.Collator` (device locale, `SECONDARY` strength), then `inGameOrder`. | Nearest JVM match to iOS `localizedCaseInsensitiveCompare` (case ignored, language order). |
| `trackerResolve(empty, search)` returns a `TrackerWayOut` (`SHOW_COMPLETED`, `CLEAR_SEARCH`, `SHOW_ALL`) whose `apply(menu, clearSearch)` makes the change. | Keeps the decision pure and testable; the search field is screen state (ASV-242), so clearing it is a callback; no path writes completion. |
| `trackerMenu` and `trackerResolve` are top-level functions; `progress` and `offersRelevantNow` are `TrackerListRules` companion functions. | Mirrors iOS (`makeMenu` instance, `progress`/`offersRelevantNow` static); the Kotlin menu passes itself to `extraSections`, so iOS's `TrackerMenuHolder` is not needed. |
| iOS persistence tests (`testTheThreeToggles…`, `testReloadTakesWhatTheMenuSaved`) are ported through the menu and `ListDisplayOptionsStore`. | Android's `TrackerListState` keeps only the persisted constants (ticket Out of scope), so the menu is the writer. |

## Close-out

- `ui/design/TrackerList.kt` (new): `TrackerRow`, `TrackerSection`, `TrackerListRules` (`visibleRows`, `sections`, `emptyState`, `progress`, `offersRelevantNow`), `trackerMenu`, `TrackerWayOut` + `trackerResolve`.
- `TrackerListRulesTest` (19 cases, Robolectric for `SharedPreferences`): every iOS `TrackerListStateTests` case, named in each KDoc, plus A–Z tie-break, section order by hidden rows, Relevant now first among extras, saved JSON `{"sort":"inGame","showCompleted":true,"extras":{"relevantNow":"off"}}`, and the three ways out (none writes completion).
- No custom sort or High / Low used (ASV-208); nothing outside the Files list touched.

Files: `…/ui/design/TrackerList.kt` (new); test `app/src/test/…/ui/design/TrackerListRulesTest.kt`. About 350 lines.
