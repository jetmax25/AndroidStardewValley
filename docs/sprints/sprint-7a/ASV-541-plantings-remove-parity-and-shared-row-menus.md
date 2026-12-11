# ASV-541: My plantings drops the swipe iOS lacks, the long-press menu and the removable row move into the design system, and the editors keep their scroll on rotation (BACKLOG 13.5.2, 14.2.2)

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | — |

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

- [x] `PlantingsScreenTest.aSwipeShowsRemove` (`:322`) becomes `aSwipe_showsNoRemoveButton_asIos`: a leftward swipe on a planting row shows no "Remove planting" button and removes nothing (the index still lists the planting).
- [x] `PlantingsScreenTest.aLongPressRemovesThePlanting` (`:306`) and `testAPlantingRowIsOneElementWithItsActions` (`:241`, iOS's case: the actions are "Mark done" then "Remove planting") pass unchanged.
- [x] The Notes screens' delete cases in `NotesScreenTest` (the swipe, the long press and the TalkBack "Delete") pass, unchanged except for imports.
- [x] `StardewRowMenusTest.aRemovableRowWithoutSwipe_ignoresASwipe_andWithSwipe_revealsTheButton`: one row of each kind on a test host; the swipe reveals the button only on the `swipe = true` row; both rows' long press opens the menu with the given name.
- [x] `grep -rn "NotesPopupMenu\|NotesDeletable\|PlantingRemovable\|SWIPE_REMOVE_TAG" app/src` finds nothing (output recorded).
- [x] `NotesScreenTest.aLongEditorScrolledDown_keepsItsScrollAcrossRecreation`: a note editor with enough text to scroll, scrolled down, then recreated with `StateRestorationTester.emulateSavedInstanceStateRestore()` while its model reloads; the scroll offset after restore equals the one before (±1 px). The close-out records whether it failed before the fix (if it passed on the old frame, the row was not reproducible: record that, keep the test, and change no frame code).
- [x] No golden changes (`NotesScreenshotTest`, the plantings shots untouched).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports about 70 iOS lines: `PlantingsView.swift:57-75`, `NotesViews.swift:123-169`. iOS `CropsPlanningTests.testAPlantingRowIsOneElementWithItsActions` (`CropsPlanningTests.swift:457`) is already ported (`PlantingsScreenTest:241`) and stays; iOS has no swipe test for plantings (no swipe). | Budget (BRIEF). |
| (Plan) Remove the plantings swipe. | D1: iOS's planting row has no swipe (`PlantingsView.swift:70-73`). |
| (Plan) One component with a `swipe` switch, in `ui/design`, moved in this single ticket. | The backlog row: one single-writer move (LANES rule 1); Notes keeps iOS's swipe, Plantings does not. |
| (Plan) Layer `logic`: no pixel changes, no golden. | BRIEF. |
| (Plan) The rotation fix is conditional on the test reproducing it. | The row says "reported … confirm on device"; a Robolectric restore test is the device-free reproduction (A4: no device runs without an exception). |
| (Implementer) `StardewRemovableRow` takes one more parameter than the Scope's list, `swipeTag: String? = null`, the swipe button's test tag. | The Scope says the tag is the caller's; a parameter is the only way to hand it in. The Notes rows pass `NotesTags.SWIPE_DELETE`; My plantings passes none (no swipe). |
| (Implementer; **the "once `maxValue` can hold it" trigger is superseded by the next row, review #315 B1**) The rotation fix keeps a `rememberSaveable` target offset beside `rememberScrollState` (private `rememberEditorScroll` in `TodoEditorScreen.kt`), scrolled to once `ScrollState.maxValue` can hold it; a drag before then drops it. The saver writes the pending target while one is waiting, so a second recreation before the content loads keeps it. | The Scope's first suggested fix; it stays inside the one frame, so the to-do, note and animal editors all get it without touching their files. |
| (Review #315, B1) The target is applied once the content has **loaded**, not once `maxValue` can hold it: `scrollTo(minOf(target, maxValue))`, then the target is dropped in a `finally`, so a shorter restored note opens at its end and never jumps when it grows later. "Loaded" is detected inside the frame (no editor file changes): `Modifier.onSizeChanged` on the scrolling column, measured through `wrapContentHeight(Alignment.Top)` so the viewport's minimum height does not hide an empty column, is taller than its top and bottom padding, and `viewportSize > 0`. A drag (`DragInteraction.Start` on the scroll state's interaction source) before then drops the target. | The reviewer reproduced 8981 → 0 → 8981. The in-frame check keeps `NoteEditorScreen.kt` and `AnimalEditorScreen.kt` out of the diff. `wrapContentHeight(Alignment.Top)` places the children where the column placed them (top, `spacedBy`), so no golden moves. |
| (Implementer) `NotesMetric` is deleted (it held only `swipeThreshold`); the 50 dp is `StardewRemovableRowMetric.swipeThreshold`. | Scope: "`NotesMetric` keeps nothing else and goes". |

## Close-out

Implemented on `parity/asv-541-plantings-remove-and-row-menus` from `origin/master` `0dedfd54`.

**Changes**
- New `…/ui/design/StardewRowMenus.kt`: `StardewRemovableRow(actionName, onRemove, swipe, modifier, swipeTag, content)` (the old Notes row remover's body; the draggable and the revealed button only when `swipe`), `StardewPopupMenu(options, onDismiss)` (the old Notes popup's body, unchanged), `StardewRemovableRowMetric.swipeThreshold` (50 dp).
- `TodosScreen.kt` (the to-do row) and `NotesListScreen.kt` (the note row): `StardewRemovableRow(NotesText.DELETE, …, swipe = true, swipeTag = NotesTags.SWIPE_DELETE)`; the old remover, popup and `NotesMetric` deleted. `TodoEditorScreen.kt`'s `NotesMenuPicker` calls `StardewPopupMenu`.
- `PlantingsScreen.kt`: `StardewRemovableRow(PlantingsText.REMOVE_ACTION, …, swipe = false)`; its private remover copy, `SWIPE_REMOVE_TAG` and `swipeThreshold` deleted, and the `ui.notes` import gone.
- `TodoEditorScreen.kt`'s `NotesEditorFrame` scrolls with `rememberEditorScroll(isLoaded)` (see Decisions; reworked after review B1).

**Tests**
- `PlantingsScreenTest.aSwipe_showsNoRemoveButton_asIos` (was `aSwipeShowsRemove`): after a leftward swipe, no node has the text "Remove planting", `indexedIds` is still `[planting.id]`, and the row is still drawn.
- New `StardewRowMenusTest.aRemovableRowWithoutSwipe_ignoresASwipe_andWithSwipe_revealsTheButton`: two rows on a test host; each carries its named TalkBack action; the swipe reveals the tagged button only on the `swipe = true` row and its tap removes that row; both rows' long press opens the menu with their name, whose tap removes the row, and opens nothing.
- New `NotesScreenTest.aLongEditorScrolledDown_keepsItsScrollAcrossRecreation`: a 200-line note, scrolled to its Save button, recreated with `StateRestorationTester.emulateSavedInstanceStateRestore()` (the editor's model reloads through `produceState`), offset compared ±1 px.
- Review B1 tests (`NotesScreenTest`, on a host `NotesEditorFrame` whose content waits on a test gate, as an editor's model does): `aRestoreIntoShorterContent_endsAtItsEnd_andLaterGrowthNeverMovesIt` (restored offset == the new `maxValue` ±1, then 140 more lines → offset unchanged), `twoRecreationsBeforeTheContentLoads_keepTheTarget`, `aDragBeforeTheContentLoads_dropsTheTarget`, `aRestoredPageScrolledBackToTheTop_recreatesAtTheTop`.
- **The recreation row reproduced:** before the frame change the new test failed with `AssertionError: expected:<5158.0> but was:<0.0>` (`NotesScreenTest.kt:419`); after it, it passes.
- Unchanged and green: `PlantingsScreenTest.aLongPressRemovesThePlanting`, `testAPlantingRowIsOneElementWithItsActions`; `NotesScreenTest.swipeLongPressAndAccessibilityDelete_eachRemoveOneRow`, `testTheRenderedToDosComposeEveryPartAndTheirControlsAct`, `testTheRenderedNotesListAndFormsAct` (no edits to them; the imports `NotesScreenTest` gained serve only the new tests: `kotlin.math.abs` for the first, the rest for the review B1 tests and their gated host).

**Mutations (each run; every one caught except ME, which survives as noted)**
| Mutation | Failed |
|---|---|
| M1 `swipe` ignored (every row draggable, button shown) | `PlantingsScreenTest.aSwipe_showsNoRemoveButton_asIos`, `StardewRowMenusTest` |
| M2 the swipe never reveals | `StardewRowMenusTest`, `NotesScreenTest.swipeLongPressAndAccessibilityDelete_eachRemoveOneRow` |
| M3 the long press never opens the menu | `StardewRowMenusTest` |
| M5 the restored target never scrolled to | `NotesScreenTest.aLongEditorScrolledDown_keepsItsScrollAcrossRecreation` |
| M6 the menu's option hard-coded to "Delete" | `StardewRowMenusTest`, `PlantingsScreenTest.aLongPressRemovesThePlanting` |
| MA (review) the saver stores only `scroll.value` | `NotesScreenTest.twoRecreationsBeforeTheContentLoads_keepTheTarget` |
| MB (review) the target never cleared | `NotesScreenTest.aRestoredPageScrolledBackToTheTop_recreatesAtTheTop` |
| MC (review) a drag does not drop the target | `NotesScreenTest.aDragBeforeTheContentLoads_dropsTheTarget` |
| MD (review) B1 as first pushed: wait for `maxValue >= target`, no `minOf` | `NotesScreenTest.aRestoreIntoShorterContent_endsAtItsEnd_andLaterGrowthNeverMovesIt` |
| ME the `viewportSize > 0` guard removed | **Survives** (no test fails): an empty column already fails the height check before the first measure, so the guard is belt and braces for `ScrollState`'s initial `maxValue = Int.MAX_VALUE`; kept as the review asked |
| (pre-fix frame, `rememberScrollState()` alone) | `NotesScreenTest.aLongEditorScrolledDown_keepsItsScrollAcrossRecreation` |

**grep** `grep -rn "NotesPopupMenu\|NotesDeletable\|PlantingRemovable\|SWIPE_REMOVE_TAG" app/src` → no output, exit 1.

**Goldens:** no file under `app/src/test/screenshots/` changed (`git diff --stat` lists none); `verifyRoborazziDebug` green.

**Validate** (split as the dispatch asks): `assembleDebug lintDebug performanceTest` → `BUILD SUCCESSFUL`; `testDebugUnitTest verifyRoborazziDebug` → `BUILD SUCCESSFUL in 7m 46s` (3557 tests, 0 failures, 0 skipped); `check_reference_data.py` → "Reference data ok. …"; `check_item_images.py` → "missing 0"; `sync_ios_content.py --check` → "guidedata check ok: 79 files match MANIFEST.json"; `build_v4_id_map.py --check` → "v4 id map and seed databases up to date".

**Downstream notes (checked against the code)**
- Any new row with a removing action uses `StardewRemovableRow` (`ui/design/StardewRowMenus.kt`); pass `swipe = true` only where iOS's row has `NotesSwipeToDelete` (today the to-do and note rows), and give `swipeTag` for a test to find the button.
- Any small drop-down uses `StardewPopupMenu`; `ui/notes` no longer exports a popup, so `ui/crops` imports nothing from `ui/notes`.
- `NotesEditorFrame` (to-do, note and animal editors) now restores its scroll after recreation (the app is portrait-locked: a font or display size change, dark mode, a locale or window size change, process death); a new editor on that frame gets it for free. The animal editor's second `verticalScroll(rememberScrollState())` (`AnimalEditorScreen.kt:261`) is outside the frame and was not changed.
- `PlantingsMetric` keeps `SCREEN_TAG`, `NONE_YET_TAG` and `rowTag`.
- For the orchestrator (review #315, outside this ticket's Files, not changed): `…/crops/PlantingsModel.kt:168`'s KDoc on `remove` still says "a long press, a swipe or the custom action"; the design catalogue (`docs/design-system/ANDROID.md`) does not list `StardewRemovableRow` / `StardewPopupMenu`; app-wide, a drag across a row's content can still end as a tap (a swipe across a planting row's content opens the crop page, where iOS's `onTapGesture` fails once the finger moves).
