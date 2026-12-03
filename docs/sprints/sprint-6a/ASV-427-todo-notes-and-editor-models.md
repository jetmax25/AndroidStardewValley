# ASV-427: Port the to-do list, notes list and editor models

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-426 |

**Parity row:** `docs/parity/MATRIX.md` → Notes & to-dos
**iOS reference (at `034ccf35`):** `Packages/NotesFeature/Sources/NotesFeature/TodosViewModel.swift` (groups :6-31 Overdue / Today / Upcoming / No date / Completed, English keys; list id `notes.todos` :62, placeholder "Search to-dos" :63, rows "Notes" (subtitle "N notes", none at 0) :64 and "Add to-do" :65, empty text :66; Completed hidden unless "Show completed" :77; in-game sort by due day then insertion order, A–Z by title :107-140; subtitle "Due Summer 3, year 1 · Every week" :150-156; a row body opens the editor, never the linked entity :172-174), `NotesViewModel.swift:15-94` (list id `notes.notes` :21, "Search my notes" :22, "Notes" :23, "Add note" :24, empty text :25, no completed filter :35; newest first or A–Z by first line; row = first line, subtitle "Edited <date>"), `NotesEditorModels.swift` (to-do editor :104-185: "Add to-do" / "Edit to-do", "Title" :12, "Repeat" :15 ("Doesn't repeat", "Every day", "Every week", "Every season"), "Due date" :13 toggle seeding today, "Season" :14, Day 1…28, Year 1…99 :18, "Save" :16 nothing on a blank title, "Delete to-do" :17 only when editing; note editor :188-228, "Note" :96, "Save" :97, "Delete note" :98), `NotesFeature.swift:103-131` (`NotesText.date` "Summer 3, year 1"); tests `NotesFeatureTests/{TodosViewModelTests,NotesEditorTests}.swift`.

## Scope

- `…/notes/TodosListModel.kt`, `…/notes/NotesListModel.kt`: the rows, groups, sorts, search and empty states above over `ListDisplayOptionsStore` (ids `notes.todos`, `notes.notes`, in the id record since ASV-400) and the stores (ASV-426), keyed on the farm id (LANES rule 3); `toggle(id)` calls `TodoStore.toggleDone` (the store decides from its fresh read).
- `…/notes/TodoEditorModel.kt`, `…/notes/NoteEditorModel.kt`: add or edit, save, delete; editing shows the due day the to-do reads on today.
- `…/notes/NotesText.kt`: every string above, the date and repeat words.

## Out of scope

- Screens (ASV-428). Today (ASV-429). Confirmation on delete (iOS has none, README decision 7).

**Files:** new `…/notes/{TodosListModel,NotesListModel,TodoEditorModel,NoteEditorModel,NotesText}.kt`; tests `test/…/notes/{TodosListModelTest,NotesEditorModelTest}.kt`. About 600 lines.

## Acceptance criteria

- [x] `TodosListModelTest` ports every `TodosViewModelTests` case by name (`testTheListIDAndPlaceholderAreTheFrozenOnes`, `testGroupsForAFixedFarmDate`, `testTheGroupRuleAtItsEdges`, `testHideCompletedHidesTheCompletedGroupAndTheEmptyStateShowsItAgain`, `testADailyToDoReopensAfterNextDayAndAMissedOneIsOverdue`, `testOnlyTheBoxIsACheckOff`, `testSearchSortAndNoMatches`, `testToDosArePerFarm`, `testTheNotesRowCountsNotes`).
- [x] `NotesEditorModelTest` ports every `NotesEditorTests` case by name (`testAddingAToDoWithAnInGameDueDateAndRepeat`, `testABlankTitleSavesNothingAndStays`, `testEditingAndDeletingAToDoAreEditsNotCheckOffs`, `testNotesAddEditDeleteAndTheListNeverCheckOff`, `testNotesArePerFarm`, `testDatesAndRepeatsReadAsWords`).
- [x] `TodosListModelTest.aDayChangeReGroupsWithoutRebuildingTheSource` (the source keys on the farm id only).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| **Edits outside the ticket:** `…/notes/TodoStore.kt` (`toggleDone` now returns `TodoToggle` — `TICKED` / `UNTICKED` / `NONE` — decided inside the lock from the fresh read) and `test/…/notes/TodoStoreTest.kt` (two cases: `toggleDoneReturnsWhatEveryRealBoxTapDid`, `twoToggleDonesAtOnceReportOneTickAndOneUntick`). | Decided by the orchestrator for ASV-429 (`testEveryRealBoxTapOfAReopenedTodoGivesTheSameFeedback`); ASV-427 is `TodoStore.kt`'s next owner. iOS `toggleDone` returns nothing and its host infers the feedback from the `setCompleted(done)` it writes: `TICKED` is that `true`, `UNTICKED` that `false`, `NONE` no write (gone, undecodable or index id). |
| `NotesSource` (in `TodosListModel.kt`, as `QuestsSource` lives in `QuestsListModel.kt`) holds one `FarmNotesStores` (a `TodoStore` + `NotesStore`) per farm id, keyed on `currentFarm().map { it?.id }.distinctUntilChanged()`; `today` is a separate flow of the current farm's `absoluteDay`. | LANES rule 3 / A14: a day change or rename regroups without a new store pair. The holder (remembered once per screen group) is ASV-428's. |
| The stores' `today` reads the farm row fresh at each write (`store.farms().first()` by farm id), never the day the list drew. | LANES rule 2 ("never decide from drawn state"). |
| No `playerId`: `todo` and `note` are shared domains (`ProgressScope.of`). | LANES rule 12 covers per-player domains only. |
| Editors are built by suspend `load` (`NotesSource.todoEditor(id)` / `noteEditor(id)`); form state is a plain `TodoForm` / `String` in a `StateFlow`, with `restore(form)` for `rememberSaveable`. `setHasDueDate` is suspend, reading today fresh as iOS's `dependencies.today()`. `save()` returns false on a blank title (iOS stays on the form). | Store reads are suspend on Android. |
| `TodosListModel.toggle` returns the store's `TodoToggle` (NONE with no farm). | So ASV-428 can give the box feedback without a second read. |
| "Edited" date: `DateTimeFormatter.ofLocalizedDate(MEDIUM)` in the device zone and locale ("Jan 15, 2027" in en-US), as iOS `.formatted(date: .abbreviated, time: .omitted)`; tests pin UTC / `Locale.US`. | iOS's abbreviated date is locale-driven. |
| A note row's title is the first non-empty line (Swift `split(whereSeparator: \.isNewline)` drops empty pieces), the whole text when it has none. | iOS `firstLine`. |
| Check-offs in the ported tests are counted as changed completion flags (as `TodoStoreTest.flagged`). | Android has no check-off hook (ASV-426 decision). |
| The farm-switch tests idle the main looper while waiting: `FarmStore`'s selection listener is a `SharedPreferences` listener delivered on Robolectric's paused main looper. | Test-only. |

## Close-out

Done. Files: new `…/notes/{TodosListModel,NotesListModel,TodoEditorModel,NoteEditorModel,NotesText}.kt`, new tests `test/…/notes/{TodosListModelTest,NotesEditorModelTest}.kt`; recorded out-of-ticket edit `…/notes/TodoStore.kt` + `test/…/notes/TodoStoreTest.kt`.

Tests (Robolectric, Room via `RoomTestDb`):
- `TodosListModelTest` (10): the 9 `TodosViewModelTests` cases by name, and `aDayChangeReGroupsWithoutRebuildingTheSource` (Next day moves a to-do from Today to Overdue and a rename follows, with `NotesSource.current()` the same instance and `buildCount` 1; a farm switch makes it 2).
- `NotesEditorModelTest` (8): the 6 `NotesEditorTests` cases by name, `editingAReopenedToDoShowsTheDayItReadsWithToday`, `aNoteRowReadsItsFirstNonEmptyLine`.
- `TodoStoreTest` (+2): `toggleDoneReturnsWhatEveryRealBoxTapDid` (TICKED ×3 on a reopened daily, UNTICKED, NONE ×3 with no flag written); `twoToggleDonesAtOnceReportOneTickAndOneUntick` (`RacingDb`, `Dispatchers.IO`, gated reads). With the lock removed (`private val writes: Mutex get() = Mutex()`) it failed: `expected:<[TICKED, UNTICKED]> but was:<[TICKED]>`; restored, it passes.

`notes.*` suite: 70 tests, 0 failures.
