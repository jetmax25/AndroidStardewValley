# ASV-454: Make the Villagers and Notes screen tests wait instead of racing

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | — |

**Origin:** an orchestrator-created sprint-6a follow-up, added mid-sprint: three screen tests that intermittently fail CI or the full suite under load.
**Parity row:** — (test only)
**iOS reference:** — (what each test asserts is unchanged)

## Problem

- `test/…/ui/villagers/VillagersFarmLineTest.kt` (ASV-411): `friendshipPage_drawsTheFarmLineInItsFirstFrame` failed on CI run 47328450068 with `java.lang.IllegalArgumentException: performMeasureAndLayout called during measure layout` at `InlineClassHelper.kt:36`; `heartEvents_drawsTheFarmLineInItsFirstFrame` failed on CI run 47318834324 (ASV-411's own branch) with `ArrayIndexOutOfBoundsException` at `SlotTable.kt:4483`. ASV-411 had already held the clock once after a `SlotTable` error; the race outlived it.
- `test/…/ui/villagers/VillagerDetailScreenshotTest.kt`: under full-suite load `detail_light` was captured before the Friendship section loaded, and showed the gifts list in its place.
- `test/…/ui/notes/NotesScreenTest.kt`, `testToDosAndNotesArePerFarm`: expected the Notes row's label "Notes" after the switch to farm B and got "Notes, 1 note". `TodosListModel` combines the to-dos and the note count, and each follows the farm on its own, so the rows can switch a frame before the count.

## Scope

- `VillagersFarmLineTest`: use the v2 Compose rule (`junit4.v2.createComposeRule`, a `StandardTestDispatcher`), as every other screen test does; the KDoc says why.
- `VillagerDetailScreenshotTest.capture`: wait until the Friendship card (`VillagerRelationshipTags.HEARTS`) and the Marriage card (`VillagerRelationshipTags.MARRIAGE`) are drawn before capturing.
- `NotesScreenTest.testToDosAndNotesArePerFarm`: wait for the Notes row's label to settle ("Notes, 1 note" on farm A, "Notes" on farm B) instead of asserting it at once. ASV-428's `@After` lock wait and the `withTimeout` in `blocking { }` stay.

## Out of scope

- Production code (`TodosListModel`, the villager screens, `FarmStore`): each race is in what a test waits for, not in the app.
- `RoomTestDb` and other test classes.

**Files:** `test/…/ui/villagers/VillagersFarmLineTest.kt`, `test/…/ui/villagers/VillagerDetailScreenshotTest.kt`, `test/…/ui/notes/NotesScreenTest.kt`, this ticket.

## Acceptance criteria

- [x] `VillagersFarmLineTest`, `VillagerDetailScreenshotTest` and `NotesScreenTest` each pass 10 times in a row with `--rerun`.
- [x] The Close-out records how each failed before (CI run where there is one).
- [x] No `fetchSemanticsNode()` inside `waitUntil`; every `runBlocking` that takes a store lock is in `withTimeout`.
- [x] `ui.villagers.*` and `ui.notes.*` tests (goldens verified) and `lintDebug` green locally (4 GB heap).
- [x] CI green on the PR head. (Ticked when CI is green.) **Close-out:** CI `build` green on PR #250's head `88d8cc19` (the full validate command on Linux).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The farm-line race is fixed by moving `VillagersFarmLineTest` to the v2 Compose rule, not by another clock hold or a gate on Room's thread. | It was the only test class in `app/src/test` on the v1 rule (129 use v2). A probe (removed) recorded the thread each screen effect resumed on: under v1, `room-test-db` (a `FarmStore.currentFarm()` collector); under v2, the main thread only. The CI stack shows the frame measured on a thread-pool worker (`ThreadPoolExecutor`, the shape of `RoomTestDb`'s Room thread) from `Snapshot.sendApplyNotifications`, which is that resume. A clock hold cannot stop it: the store resumes the effect whatever the clock does. |
| The farm line's first-frame guard is re-checked under v2. | Under v2 effects do not run until the scheduler is advanced, so a store-only farm line (`farmName = null`) must still fail: it did, 9 of 9 (the test file was restored after). |
| `VillagerDetailScreenshotTest.capture` waits for the Marriage card's tag (`MARRIAGE`) as well as the Friendship stepper's (`HEARTS`). | Both cards are in the golden. They come from one model state, but waiting for both costs nothing and makes the wait match the picture. Applies to `detail_light` and `detail_dark` (one helper). |
| The screenshot test's two `runBlocking` store writes (`captureMarriage`, `giftMenu_light`) go through a `blocking { }` with a 10 s `withTimeout`. | The brief's rule: every `runBlocking` that takes a store lock (`updateContext`, `FriendshipProgress` writes) is in `withTimeout`. `runBlocking { guideData.itemGraph() }` takes no lock and is unchanged. |
| `testToDosAndNotesArePerFarm` also waits (not asserts) for "Notes, 1 note" on farm A before the switch. | The same two reads race on first load as after the switch: the to-do row can draw before the count. |

## Close-out

Files: `test/…/ui/villagers/VillagersFarmLineTest.kt` (v2 Compose rule, KDoc on why), `test/…/ui/villagers/VillagerDetailScreenshotTest.kt` (`capture` waits for the Friendship and Marriage cards; store writes under `withTimeout`), `test/…/ui/notes/NotesScreenTest.kt` (`notesRow(label)` matcher; the per-farm test waits for the row's label), this ticket. No production code changed.

How each failed before:

- `VillagersFarmLineTest`: CI run 47328450068 (attempt 1, PR #236), `friendshipPage_drawsTheFarmLineInItsFirstFrame`: `IllegalArgumentException: performMeasureAndLayout called during measure layout` at `InlineClassHelper.kt:36`, the frame measured on a thread-pool worker from `Snapshot.sendApplyNotifications` after a `withContext` resume (`DispatchedCoroutine.afterResume`). CI run 47318834324 (ASV-411's branch), `heartEvents_drawsTheFarmLineInItsFirstFrame`: `ArrayIndexOutOfBoundsException` at `SlotTable.kt:4483`. Locally the class passed 10 of 10 with `--rerun` under the shared Mac's load (load average about 500); the race was shown with a thread probe instead: under the v1 rule a screen effect's `currentFarm()` collector resumed on `room-test-db`; under v2 every frame and effect ran on the main thread (3 of 3 runs).
- `VillagerDetailScreenshotTest.detail_light`: per the brief, under full-suite load the shot was taken before the Friendship section loaded and showed the gifts list. No CI run in the last 40 failed runs shows it, and the old test passed 5 of 5 runs of `ui.villagers.*` + `ui.notes.*` locally; the wait closes the window between the Schedule button (what `show()` waited for) and the cards.
- `NotesScreenTest.testToDosAndNotesArePerFarm` (`:398`): per the brief, expected "Notes" and got "Notes, 1 note". No CI run in the last 40 failed runs shows it, and the old test passed 5 of 5 local runs; `TodosListModel` switches the rows and the count separately, so the immediate assert could read the old count.

Verification (local Mac, 4 GB heap, `--rerun`):

- `VillagersFarmLineTest` 10/10 green (9 tests each); `VillagerDetailScreenshotTest` 10/10 (6 tests each); `NotesScreenTest` 10/10 (11 tests each).
- `ui.villagers.*` and `ui.notes.*` under `verifyRoborazziDebug`: 222 tests, 0 failures. `lintDebug`: green (no new errors over the baseline).
