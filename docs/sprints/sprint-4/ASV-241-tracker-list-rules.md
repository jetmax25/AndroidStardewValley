# ASV-241: Port the tracker list's rules (rows, sections, empty state, menu)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] `TrackerListRulesTest` ports every case of iOS `TrackerListStateTests.swift` (cite each iOS test name in the Kotlin test name or a comment): search order, hide-completed, Relevant now ignoring `null`, A–Z tie-break, section order stable under A–Z, `emptyState` all-done vs nothing-matches (with and without a search), progress counts all rows, menu offers "Relevant now" only when some row has a non-null `relevantNow`, `showsCompletedSection = false` leaves "Completed" out.
- [ ] Saved JSON after choosing "Show all" is `{"sort":"inGame","showCompleted":…,"extras":{"relevantNow":"off"}}` under the list id (iOS persisted form).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Rules in a new `TrackerList.kt`, not in `ListDisplayOptions.kt`. | Keeps ASV-165's file untouched; the S3 friendship list keeps its own model. |

## Close-out

(Implementer fills.)

Files: `…/ui/design/TrackerList.kt` (new); test `app/src/test/…/ui/design/TrackerListRulesTest.kt`. About 350 lines.
