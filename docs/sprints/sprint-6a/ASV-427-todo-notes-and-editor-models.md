# ASV-427: Port the to-do list, notes list and editor models

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-426 |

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

- [ ] `TodosListModelTest` ports every `TodosViewModelTests` case by name (`testTheListIDAndPlaceholderAreTheFrozenOnes`, `testGroupsForAFixedFarmDate`, `testTheGroupRuleAtItsEdges`, `testHideCompletedHidesTheCompletedGroupAndTheEmptyStateShowsItAgain`, `testADailyToDoReopensAfterNextDayAndAMissedOneIsOverdue`, `testOnlyTheBoxIsACheckOff`, `testSearchSortAndNoMatches`, `testToDosArePerFarm`, `testTheNotesRowCountsNotes`).
- [ ] `NotesEditorModelTest` ports every `NotesEditorTests` case by name (`testAddingAToDoWithAnInGameDueDateAndRepeat`, `testABlankTitleSavesNothingAndStays`, `testEditingAndDeletingAToDoAreEditsNotCheckOffs`, `testNotesAddEditDeleteAndTheListNeverCheckOff`, `testNotesArePerFarm`, `testDatesAndRepeatsReadAsWords`).
- [ ] `TodosListModelTest.aDayChangeReGroupsWithoutRebuildingTheSource` (the source keys on the farm id only).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
