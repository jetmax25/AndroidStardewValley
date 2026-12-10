# ASV-543: Go back once per visit from the farm editor's Cancel and Import from Save's Cancel and Done, and drop the primary farm row's dead long-press (BACKLOG 13.1.3, 14.2.1)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] `GoBackOnceTest.aSecondCall_doesNothing` and `GoBackOnceTest.aCallBelowResumed_doesNothing`: the returned function calls `onBack` once for two calls, and not at all while the lifecycle is `STARTED`.
- [ ] `FarmsScreenTest.aDoubleTapOnCancel_popsOnce`: Farms list → "Add New Farm" editor (`tab/Farm/farms/edit/-1`) → two clicks on **Cancel** with `mainClock.autoAdvance = false` before the exit fade ends; after settling, `ShellNavigator.currentRoute()` is the Farms list's route, not the Farm root. Fails on the old plain `back` (recorded).
- [ ] `FarmsScreenTest.thePrimaryFarmRow_offersNoLongClickAction`: the primary row's node has no `SemanticsActions.OnLongClick`; a deletable row keeps it and its "Delete" custom action. Fails on the old modifier (recorded).
- [ ] `SaveImportScreenTest.aDoubleTapOnCancelOrDone_popsOnce`: from the Farm hub, Import from Save → pick → two clicks on **Cancel** before the exit fade ends leave the route on `ShellTab.Farm.rootRoute` with the Farm tab still showing its hub (no pop past it); the same for **Done** after "Created “Willow”". Fails on the old `rememberGoBack` (recorded). `testDoneAndCancelLeaveTheScreen` green, unchanged.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports 0 iOS lines (an Android-only guard). | UIKit's pop is once by construction; the exit fade that keeps a popped page tappable is Navigation Compose's. |
| One shared `rememberGoBackOnce` in `ui/design/StardewEdits.kt`, beside `rememberToggleThenGoBack`. | BACKLOG 14.2.1 asks for "one guarded go-back in `ui/design`"; the same lifecycle rule as the existing helper (DECISIONS A12's mechanics). |
| `layer: logic` (no golden). | Nothing drawn changes; screen tests pin it. |
| Edits `saveimport/**`' route file (`ui/saveimport/SaveImportRoutes.kt`) in sprint 7a, before any sprint-7b Island-lane walnut-import edit. | The orchestrator orders it (BRIEF: feature lanes may edit `saveimport/**`). |
| No edit of `SaveImportModel.kt` or `SaveImportModelTest.kt`. | ASV-549 edits `SaveImportModelTest.kt` (14.1.14); this ticket stays unordered with it. |

## Close-out

(Implementer fills.)
