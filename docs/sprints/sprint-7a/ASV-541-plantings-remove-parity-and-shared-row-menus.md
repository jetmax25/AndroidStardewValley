# ASV-541: My plantings drops the swipe iOS lacks, the long-press menu and the removable row move into the design system, and the editors keep their scroll on rotation (BACKLOG 13.5.2, 14.2.2)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.5.2, 14.2.2 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Crops (profit, my plantings, fruit trees, best use) (fixes on a ticked row); Notes & to-dos (the shared editor frame)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/PlantingsView.swift:57-75` (`PlantingRowView`: "Remove planting" as `.accessibilityAction(named:)` (`:70`) and `.contextMenu` (`:71-73`) only; **no swipe**); `Packages/NotesFeature/Sources/NotesFeature/NotesViews.swift:123-169` (`notesDeletable` / `NotesSwipeToDelete`: the action, the context menu and a leftward swipe past `NotesMetric.swipeThreshold` that shows "Delete", for the Notes rows only); `NotesViews.swift:177` and `:244` (the editors' `ScrollView`, whose offset survives a rotation).

## Scope

- **13.5.2 (parity)** `…/ui/crops/PlantingsScreen.kt`'s private `PlantingRemovable` (KDoc `:218-223`, body `:224-292`) adds a leftward swipe that shows a "Remove planting" button (`.draggable`, `revealed`, the `StardewButton` tagged `PlantingsMetric.SWIPE_REMOVE_TAG`, `:303`; `swipeThreshold`, `:306`). iOS's planting row has the accessibility action and the context menu only (`PlantingsView.swift:70-73`). Remove the swipe, its button, `SWIPE_REMOVE_TAG` and `swipeThreshold`; the long press and the TalkBack action stay.
- **13.5.2 (one component)** `ui.crops` imports the notes-internal `NotesPopupMenu` (`PlantingsScreen.kt:68`; defined `…/ui/notes/TodosScreen.kt:319`, KDoc from `:313`) and copies `NotesDeletable` (`TodosScreen.kt:244`, KDoc `:236-242`) as `PlantingRemovable`. Move both into the design system in this one single-writer ticket:
  - new `…/ui/design/StardewRowMenus.kt`: `StardewPopupMenu(options, onDismiss)` (the body of `NotesPopupMenu`, unchanged) and `StardewRemovableRow(actionName, onRemove, swipe: Boolean, modifier, content)` (the body of `NotesDeletable`: the accessibility action handed to `content`, the long press that opens `StardewPopupMenu` with [actionName], and, only when `swipe` is true, the leftward swipe past `StardewRemovableRowMetric.swipeThreshold` (50 dp) that shows [actionName] beside the row). The swipe button's test tag is the caller's (`NotesTags` keeps its own).
  - `…/ui/notes/TodosScreen.kt` (the to-do row `:184`), `…/ui/notes/NotesListScreen.kt:102` (the note row) call `StardewRemovableRow(NotesText.DELETE, …, swipe = true)`; `…/ui/notes/TodoEditorScreen.kt:279` calls `StardewPopupMenu`; `PlantingsScreen.kt` calls `StardewRemovableRow(PlantingsText.REMOVE_ACTION, …, swipe = false)`. `NotesDeletable`, `NotesPopupMenu`, `NotesMetric.swipeThreshold` and `PlantingRemovable` are deleted; `NotesMetric` keeps nothing else and goes (or keeps its other members, if any by then).
- **14.2.2** `NotesEditorFrame` (`…/ui/notes/TodoEditorScreen.kt:183-206`; scroll `rememberScrollState()` at `:198`), shared by the to-do, note and animal editors (`TodoEditorScreen.kt:94`, `NoteEditorScreen.kt:45`, `…/ui/animals/AnimalEditorScreen.kt:150`), was reported to jump to the top on rotation (review of #276). `rememberScrollState` is saveable, but a recreated editor whose model loads after the first frame measures an empty column first, and `ScrollState` clamps its restored value to that frame's `maxValue` of 0. Confirm with the test below; if it fails, keep the restored offset until the content has loaded (for example a `rememberSaveable` target offset applied with `scrollTo` once `maxValue` can hold it, or composing the scrolling column only once the editor's content is ready), in the one frame.

## Out of scope

- Any other row's actions; the to-do and note rows' swipe (iOS has it there, `NotesViews.swift:123-169`).
- Moving the editors' other shared pieces (`NotesTextField`, the pickers) out of `ui/notes`.

**Files:** new `…/ui/design/StardewRowMenus.kt`; `…/ui/crops/PlantingsScreen.kt`, `…/ui/notes/TodosScreen.kt`, `…/ui/notes/NotesListScreen.kt`, `…/ui/notes/TodoEditorScreen.kt`; tests `test/…/ui/crops/PlantingsScreenTest.kt`, `test/…/ui/notes/NotesScreenTest.kt`, new `test/…/ui/design/StardewRowMenusTest.kt`. About 260 lines (mostly moved code).

## Acceptance criteria

- [ ] `PlantingsScreenTest.aSwipeShowsRemove` (`:322`) becomes `aSwipe_showsNoRemoveButton_asIos`: a leftward swipe on a planting row shows no "Remove planting" button and removes nothing (the index still lists the planting).
- [ ] `PlantingsScreenTest.aLongPressRemovesThePlanting` (`:306`) and `testAPlantingRowIsOneElementWithItsActions` (`:241`, iOS's case: the actions are "Mark done" then "Remove planting") pass unchanged.
- [ ] The Notes screens' delete cases in `NotesScreenTest` (the swipe, the long press and the TalkBack "Delete") pass, unchanged except for imports.
- [ ] `StardewRowMenusTest.aRemovableRowWithoutSwipe_ignoresASwipe_andWithSwipe_revealsTheButton`: one row of each kind on a test host; the swipe reveals the button only on the `swipe = true` row; both rows' long press opens the menu with the given name.
- [ ] `grep -rn "NotesPopupMenu\|NotesDeletable\|PlantingRemovable\|SWIPE_REMOVE_TAG" app/src` finds nothing (output recorded).
- [ ] `NotesScreenTest.aLongEditorScrolledDown_keepsItsScrollAcrossRecreation`: a note editor with enough text to scroll, scrolled down, then recreated with `StateRestorationTester.emulateSavedInstanceStateRestore()` while its model reloads; the scroll offset after restore equals the one before (±1 px). The close-out records whether it failed before the fix (if it passed on the old frame, the row was not reproducible: record that, keep the test, and change no frame code).
- [ ] No golden changes (`NotesScreenshotTest`, the plantings shots untouched).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports about 70 iOS lines: `PlantingsView.swift:57-75`, `NotesViews.swift:123-169`. iOS `CropsPlanningTests.testAPlantingRowIsOneElementWithItsActions` (`CropsPlanningTests.swift:457`) is already ported (`PlantingsScreenTest:241`) and stays; iOS has no swipe test for plantings (no swipe). | Budget (BRIEF). |
| (Plan) Remove the plantings swipe. | D1: iOS's planting row has no swipe (`PlantingsView.swift:70-73`). |
| (Plan) One component with a `swipe` switch, in `ui/design`, moved in this single ticket. | The backlog row: one single-writer move (LANES rule 1); Notes keeps iOS's swipe, Plantings does not. |
| (Plan) Layer `logic`: no pixel changes, no golden. | BRIEF. |
| (Plan) The rotation fix is conditional on the test reproducing it. | The row says "reported … confirm on device"; a Robolectric restore test is the device-free reproduction (A4: no device runs without an exception). |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
