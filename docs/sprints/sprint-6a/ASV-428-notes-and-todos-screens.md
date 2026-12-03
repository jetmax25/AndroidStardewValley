# ASV-428: Build Notes & To-dos

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-400, ASV-427 |

**Parity row:** `docs/parity/MATRIX.md` → Notes & to-dos
**iOS reference (at `034ccf35`):** `Packages/NotesFeature/Sources/NotesFeature/NotesFeature.swift:45-66` (root title "Notes & To-dos" :48; pushes the notes list and the editors), `NotesViews.swift` (to-dos list :32 with the "Notes" and "Add to-do" rows and the group planks; notes list :86; delete: a swipe left past 50 pt reveals "Delete" :18, plus a long-press menu and an accessibility action, :123-170, no confirmation; editor forms), `NotesEditorModels.swift` (fields and buttons); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:265-266` (hub row, Planning, after Fish Ponds), `:1283-1298` (`makeNotesScreen`, `notesDeps`); tests `NotesFeatureTests/NotesScreenTests.swift` (`testTheRootIsTitledNotesAndToDosAndItsRowsPushTheirScreens`, `testTheRenderedToDosComposeEveryPartAndTheirControlsAct`, `testTheRenderedNotesListAndFormsAct`), `AppShellTests/NotesWiringTests.swift` (`testTheHubRowPushesTheToDosTitledAsTheRow`, `testToDosAndNotesArePerFarm`, `testTheScreensDeleteAndFormsNeverFireOnCheckOffAndTheBoxDoes`).

## Scope

- `ui/notes/TodosScreen.kt`: bar "Notes & To-dos" + `rememberShellFarmName()`; `StardewTrackerList` with the search header, the "Notes" row ("N notes"), "Add to-do", the group planks and boxes (box → `TodosListModel.toggle`, row body → the editor), the sort-and-filter sheet with "Show completed".
- `ui/notes/NotesListScreen.kt`: "Notes" list, "Add note", newest first / A–Z.
- `ui/notes/TodoEditorScreen.kt`, `ui/notes/NoteEditorScreen.kt`: the forms; Save and Delete pop back; state `rememberSaveable` (A13); writes through `launchEdit` (`ui/design/StardewEdits.kt`) so Back never cancels one.
- Delete on both lists: a swipe that reveals "Delete", a long-press menu item and a custom accessibility action "Delete"; no confirmation (README decision 7).
- `ui/notes/NotesRoutes.kt` (ASV-400's placeholders): `notes`, `notes/notes`, `todo/new`, `todo/{id}`, `note/new`, `note/{id}` render these on every tab (Today opens the editor, ASV-429). Lists draw only their header while loading (LANES rule 6). One source per screen group, keyed on the farm id (A14, LANES rule 3); the editors pushed off the group hold their own per-entry source (A18).

## Out of scope

- Today's section (ASV-429). "Add to to-do" buttons (ASV-430, 431). Calendar marks (S7).

**Files:** new `ui/notes/{TodosScreen,NotesListScreen,TodoEditorScreen,NoteEditorScreen}.kt`, `ui/notes/NotesRoutes.kt`; tests `test/…/ui/notes/{NotesScreenTest,NotesScreenshotTest}.kt`, goldens `todos_{light,dark}.png`, `todos_empty_light.png`, `notes_list_light.png`, `todo_editor_light.png`, `note_editor_light.png`. About 600 lines.

## Acceptance criteria

- [ ] `NotesScreenTest` (`RoomTestDb`): ports `testTheRootIsTitledNotesAndToDosAndItsRowsPushTheirScreens`, `testTheRenderedToDosComposeEveryPartAndTheirControlsAct`, `testTheRenderedNotesListAndFormsAct`, `testTheHubRowPushesTheToDosTitledAsTheRow` (Farm hub row → `tab/Farm/notes`, `ShellNavigator.currentRoute()`), `testToDosAndNotesArePerFarm`, `testTheScreensDeleteAndFormsNeverFireOnCheckOffAndTheBoxDoes`; swipe, long-press and accessibility delete each remove one row; Back from an editor keeps the list's search and scroll.
- [ ] Goldens listed above.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
