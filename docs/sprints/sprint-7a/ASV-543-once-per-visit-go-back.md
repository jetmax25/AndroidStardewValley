# ASV-543: Go back once per visit from the farm editor's Cancel and Import from Save's Cancel and Done, and drop the primary farm row's dead long-press (BACKLOG 13.1.3, 14.2.1)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.1.3, 14.2.1 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Farm list and editor; Save import (fixes on ticked rows)
**iOS reference (at `034ccf35`):** none ported. iOS pops with `popViewController` / `dismiss`, which UIKit runs once (a popped controller's buttons stop receiving taps); Android keeps a popped destination composed and tappable through its exit fade (`…/ui/design/StardewEdits.kt:32-33`), so the guard is Android's.

## Scope

- **A shared guarded go-back** in `…/ui/design/StardewEdits.kt`: `rememberGoBackOnce(onBack: () -> Unit): () -> Unit`, the go-back half of `rememberToggleThenGoBack` (`:40-52`): a remembered flag drops every call after the first, and a call while the lifecycle is below `RESUMED` does nothing (the entry leaving after Back, or its enter fade). KDoc in the style of `:26-38`, naming its callers.
- **13.1.3, Cancel** `…/ui/farm/FarmEditorScreen.kt:78, 84`: `back` (`{ dispatcher?.onBackPressed() }`) is passed straight to `onCancel`; only Submit goes through `rememberToggleThenGoBack` (`:79`). `onCancel` becomes `rememberGoBackOnce(back)`; Cancel and Submit share one visit (a Submit after a Cancel does nothing, and the reverse), as `rememberToggleThenGoBack`'s flag and the new one are one flag per screen (one remembered helper serves both, or Submit's flag is checked by Cancel; record which). The KDoc (`:64-66`) says so.
- **13.1.3, the dead long-press** `…/ui/farm/FarmsScreen.kt:211-218`: `combinedClickable(onLongClick = { if (row.canDelete) onShowDelete(!deleteShown) })` gives the primary farm's row a long-click semantics action that does nothing (`clearAndSetSemantics` at `:219` sits after it and does not remove it). Pass `onLongClick = null` when `!row.canDelete` (the comment at `:215` moves with it).
- **14.2.1** `…/ui/saveimport/SaveImportRoutes.kt:45` builds the model with `onFinished = rememberGoBack()`, the plain pop at `:133-138`; the model's Cancel and Done (`…/saveimport/SaveImportModel.kt:540-552`, `cancel()` / `done()` call `dependencies.onFinished()`) pop twice on a double tap during the exit fade (ASV-486 Decisions). `onFinished` becomes `rememberGoBackOnce` over the same dispatcher pop, and the private `rememberGoBack` is deleted. The model is not edited. The note and to-do editors (`…/ui/notes/NoteEditorScreen.kt:43`, `…/ui/notes/TodoEditorScreen.kt:92`) already go through `rememberToggleThenGoBack`: unchanged.

## Out of scope

- DECISIONS A12's caller list (14.9.1, ASV-545); `rememberToggleThenGoBack`'s behaviour.
- The Farm Settings screen and its tests (ASV-531, ASV-532).
- Any save-import model logic (ASV-548, ASV-549).

**Files:** `…/ui/design/StardewEdits.kt`, `…/ui/farm/FarmEditorScreen.kt`, `…/ui/farm/FarmsScreen.kt`, `…/ui/saveimport/SaveImportRoutes.kt`; tests `test/…/ui/farm/FarmsScreenTest.kt`, `test/…/ui/saveimport/SaveImportScreenTest.kt`, new `test/…/ui/design/GoBackOnceTest.kt`. No golden changes. About 190 lines.

## Acceptance criteria

- [x] `GoBackOnceTest.aSecondCall_doesNothing` and `GoBackOnceTest.aCallBelowResumed_doesNothing`: the returned function calls `onBack` once for two calls, and not at all while the lifecycle is `STARTED`. Evidence: both green; M4/M5 fail them ("expected:<1> but was:<2>", "expected:<0> but was:<2>").
- [x] `FarmsScreenTest.aDoubleTapOnCancel_popsOnce`: Farms list → "Add New Farm" editor (`tab/Farm/farms/edit/-1`) → two clicks on **Cancel** with `mainClock.autoAdvance = false` before the exit fade ends; after settling, `ShellNavigator.currentRoute()` is the Farms list's route, not the Farm root. Fails on the old plain `back` (recorded). Evidence: green; M1 (`onCancel = back`) fails it (timeout at the wait for the Farms list, `FarmsScreenTest.kt:265`: the second tap popped to the Farm hub).
- [x] `FarmsScreenTest.thePrimaryFarmRow_offersNoLongClickAction`: the primary row's node has no `SemanticsActions.OnLongClick`; a deletable row keeps it and its "Delete" custom action. Fails on the old modifier (recorded). Evidence: green (and the deletable row's long-click action shows its Delete); M3 (the old modifier order) fails it ("the primary row offers a long click expected null, but was: AccessibilityAction(…)"). Mechanism differs from Scope: see Decisions.
- [x] `SaveImportScreenTest.aDoubleTapOnCancelOrDone_popsOnce`: from the Farm hub, Import from Save → pick → two clicks on **Cancel** before the exit fade ends leave the route on `ShellTab.Farm.rootRoute` with the Farm tab still showing its hub (no pop past it); the same for **Done** after "Created “Willow”". Fails on the old `rememberGoBack` (recorded). `testDoneAndCancelLeaveTheScreen` green, unchanged. Evidence: green; M2 (`onFinished = goBack`, the old plain pop) fails it (timeout at the Farm-hub wait, `SaveImportScreenTest.kt:372`); `testDoneAndCancelLeaveTheScreen` green, its body unchanged.
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: run split locally (`assembleDebug lintDebug performanceTest`; `testDebugUnitTest verifyRoborazziDebug`; the 4 Python checks), each green; then CI on the PR.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports 0 iOS lines (an Android-only guard). | UIKit's pop is once by construction; the exit fade that keeps a popped page tappable is Navigation Compose's. |
| One shared `rememberGoBackOnce` in `ui/design/StardewEdits.kt`, beside `rememberToggleThenGoBack`. | BACKLOG 14.2.1 asks for "one guarded go-back in `ui/design`"; the same lifecycle rule as the existing helper (DECISIONS A12's mechanics). |
| `layer: logic` (no golden). | Nothing drawn changes; screen tests pin it. |
| Edits `saveimport/**`' route file (`ui/saveimport/SaveImportRoutes.kt`) in sprint 7a, before any sprint-7b Island-lane walnut-import edit. | The orchestrator orders it (BRIEF: feature lanes may edit `saveimport/**`). |
| No edit of `SaveImportModel.kt` or `SaveImportModelTest.kt`. | ASV-549 edits `SaveImportModelTest.kt` (14.1.14); this ticket stays unordered with it. |
| Cancel and Submit share **Submit's flag**: `onCancel = rememberGoBackOnce { submitThenGoBack {} }`, so Cancel goes back through `rememberToggleThenGoBack` with nothing to write (an empty `launchEdit`). A Submit after a Cancel, a Cancel after a Submit and a second tap on either are dropped by that one flag. | Scope offers "one remembered helper serves both, or Submit's flag is checked by Cancel; record which". This is the second, with no new API: `rememberGoBackOnce` keeps the ticket's signature `(onBack) -> () -> Unit`, which cannot share its flag with another helper. |
| **Deviation from Scope (the dead long-press):** the primary row's TalkBack long-click is removed by moving `clearAndSetSemantics` **outside** `combinedClickable` (it then replaces the clickable's own semantics) and setting `onLongClick` in it only when `canDelete`; the gesture keeps `onLongClick = { if (row.canDelete) … }`. Not `onLongClick = null`. | Compose's `combinedClickable` with `onLongClick = null` takes a long press as a tap on release, which broke the pinned `thePrimaryFarmOffersNoDelete_andAnotherDeletesAtOnce` ("a long press is not a tap", ASV-402) — the comment Scope moves says the same. Decided by a jury of 3 independent agents, 3–0 for this option (each 80 % sure); iOS's hold-then-release-is-a-tap, if wanted, is its own ticket. |
| `FarmsScreenTest` and `SaveImportScreenTest` build their shell environment with `buildTestShellEnvironment` (its one direct `ShellEnvironment(…)` each). | BACKLOG 15.2: "move each file onto … the builder when its owning ticket next edits it"; same values as before (null farm line, no co-op, host). |

## Close-out

- Files: the ticket's Files line only (`ui/design/StardewEdits.kt`, `ui/farm/FarmEditorScreen.kt`, `ui/farm/FarmsScreen.kt`, `ui/saveimport/SaveImportRoutes.kt`; tests `FarmsScreenTest` (+2), `SaveImportScreenTest` (+1), new `GoBackOnceTest` (2)) and this ticket. No golden added, changed or re-recorded. `SaveImportModel.kt` untouched; `rememberToggleThenGoBack` unchanged.
- No read-modify-write added, so no lock. Each wait holds the condition the next line asserts (the Farms list route; the Farm root route and the hub).
- Mutations (`mutate.py` in the session scratchpad, all applied at once, the 3 classes run: all 5 new tests failed, each for its own mutation; the 4 files then restored from the script's copies, `git status` showing only this ticket's files):
  - M1, the editor's `onCancel = back`: `aDoubleTapOnCancel_popsOnce` FAILED (timeout, `FarmsScreenTest.kt:265`).
  - M2, `onFinished = goBack` (the old plain pop): `aDoubleTapOnCancelOrDone_popsOnce` FAILED (timeout, `SaveImportScreenTest.kt:372`).
  - M3, the old modifier order (`combinedClickable` outside `clearAndSetSemantics`, no `onLongClick` in it): `thePrimaryFarmRow_offersNoLongClickAction` FAILED ("the primary row offers a long click").
  - M4 + M5, `rememberGoBackOnce`'s flag and its `RESUMED` check removed: `aSecondCall_doesNothing` FAILED ("expected:<1> but was:<2>"), `aCallBelowResumed_doesNothing` FAILED ("expected:<0> but was:<2>"). Each test exercises only one of the two conditions.
- PR #312 review additions: `GoBackOnceTest.aCallDroppedBelowResumed_leavesTheVisitForTheFirstCallOnceResumed`; `thePrimaryFarmRow_offersNoLongClickAction` also asserts `Role.Button` and an `OnClick` on both rows. The semantics move drops the clickable's `RequestFocus` action and `Focused` state from the row's semantics; keyboard focus (the clickable's focusable) and TalkBack focus are unaffected (noted at the modifier in `FarmsScreen.kt`).
  - M6, the flag set before the `RESUMED` check (a dropped call uses up the visit): the new `GoBackOnceTest` case FAILED ("the call once resumed went back expected:<1> but was:<0>").
  - M7, the `RESUMED` check read in composition (a value captured by the returned function) instead of at each call: the new case FAILED (the same message; run on its own).
  - M8, `role = Role.Button` dropped from the row's `clearAndSetSemantics` block: `thePrimaryFarmRow_offersNoLongClickAction` FAILED ("primary row's role expected:<Button> but was:<null>"). M6 and M8 ran together, M7 alone; the files then restored.
- Limit: the Cancel/Submit shared flag is by construction (Cancel calls Submit's helper), not pinned by a test: after the first pop the entry is already below `RESUMED`, so a screen test cannot tell a shared flag from two.
- Notes for downstream, verified against the code at this head:
  - DECISIONS A12's caller list (`rememberToggleThenGoBack`) now also covers the farm editor's Cancel indirectly (it calls Submit's helper with no write); `rememberGoBackOnce`'s KDoc names its two callers (the editor's Cancel, Import from Save's `onFinished`). A12's text is not edited here (out of scope).
  - ASV-548 / ASV-549 (save import): `SaveImportRoutes.kt`'s destination now builds `onFinished` from `rememberGoBackOnce`; `rememberSaveImportModel` and `SaveImportModelHolder` are unchanged.
  - `FarmsScreen.kt`'s row: `clearAndSetSemantics` now sits before `combinedClickable`, so any semantics a later edit adds to the clickable is cleared; add it in the `clearAndSetSemantics` block instead.
  - A long press on the primary farm still does nothing (not a tap); iOS's hold-then-release selects the cell. If parity there is wanted, it is its own ticket.
- Validate: see the acceptance box; the PR body has the logs' summaries.
