# ASV-178: Stop the villager detail tests flaking

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** none (test stability).
**iOS reference (at `034ccf35`):** none.

## Scope

- `app/src/test/java/com/pickledgames/stardewvalleyguide/ui/villagers/VillagerDetailScreenTest.kt` (ASV-169) flakes locally and on CI (Temurin x86, runs 46425470524 and 46394226733): `gaveAsGiftToday_writesTodaysStamp_thenIsDisabledOnEveryTileThatDay` (`:257`) and `gaveAsGiftToday_isDisabledForKent_inYearOne` (about 1 in 5 run alone). Fix both causes the review found, in the test only:
  - the helpers at `:157-159` (`longPress`, `menuEntry`) and the assertions after a pill, a search or the gift write do not wait for the UI: wait with `waitUntil` on the condition each test asserts, never a fixed sleep;
  - `@After` closes the database while a `FarmStore` collector (or the gift write) may still be running: apply the ASV-172 pattern from `VillagerRelationshipCardTest` (PR #97): Room runs on one test-owned thread; teardown waits for `StardewArtCache.isIdle`, disposes the screen, drains that thread, then closes the database.
- The other `VillagerDetail*Test.kt` files only if they share those helpers.

## Out of scope

- Production code. A real app bug found here stops the ticket and is reported with evidence.
- Other test classes with the same teardown shape (see Close-out, Follow-ups).

## Acceptance criteria

- [x] Every test in `VillagerDetailScreenTest` passes 30 runs in a row locally (round 1: 50 in a row) (`./gradlew testDebugUnitTest --tests '*.ui.villagers.VillagerDetailScreenTest' --rerun`, 0 failures).
- [x] CI is green on the PR (round 0: run 46430517246; round 1: run 46744071585 on `f658ac1`, `build` pass in 7m19s).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `show()` also waits until the bar names the farm (`"<name>, …"`, `Unnamed Farm` with none), not only for the tables. | From the store's first farm on, a gift's availability is settled (Kent year 1 is unavailable for good), so the tests asserting "no tile offers it" check a settled screen, not an early frame. |
| Waits are `waitUntil` on the condition each test then asserts (`awaitGiftTiles`, `awaitPlanks`, the menu entry showing / gone, the no-matches row). No fixed sleeps. (Round 0 used 5 s, and 10 s for the art; round 1 made them all `WAIT_MS`, below.) | Ticket rule. |
| (Review round 1) `show()` with a farm also waits for the Friendship card (`VillagerRelationshipTags.HEARTS`); `longPress` scrolls the tile into view, waits for idle, presses once with `longClick()` (long-press timeout + 100 ms) and, if no menu shows in 5 s, fails naming the tile's bounds before and after and what a tap opened. No retry. | The measured cause (Close-out, round 1): the card lands above the gifts during the press and the tile moves under the finger. A retry would hide a broken long press. |
| (Review round 1) One wall-clock limit, `WAIT_MS` = 20 s, for every wait in the class (was 5 s, 10 s for the art). | One of the first 50 unloaded runs (run 14, load average 144) timed out in `show()`'s first wait: reading the tables and the farm line took over 5 s, with no race involved. `waitUntil` returns as soon as its condition holds, so the limit only bounds a failure. |
| (Review round 1) Waits that guard an assertion (`settle`) swallow their timeout so the `assertEquals` after them reports expected and actual; the teardown drain is capped at 50 passes and the teardown is a `try/finally` that always closes the database and shuts its thread. | Review non-blocking findings 1, 3 and 4. |
| `VillagerDetailNavTest` and `VillagerDetailScreenshotTest` are not changed. | They share no helper with this class (each builds its own database and teardown); the Scope allows them only if they share helpers. Recorded as a follow-up. |

## Close-out

- Cause 1, no waits: `longPress` (`:157`) fired the long press and returned; `menuEntry()` was then read before the menu had composed. Seen locally before the fix: 1 of 6 class runs failed `gaveAsGiftToday_isDisabledForKent_inYearOne` with "could not find any node that satisfies: (Text … contains 'Gave as gift today')", the same failure ASV-172 recorded. Likewise `:257` read the tiles right after the stamp landed in the database, before `canGiftToday` had re-emitted to the screen, and the pill / search assertions read tiles a frame early.
- Cause 2, teardown: `@After` disposed and closed the database, but a query or the gift write (`launchEdit`) could still be on Room's executor ("connection pool has been closed").
- Fix, `VillagerDetailScreenTest.kt` only: the database runs queries and writes on one test-owned thread; `@After` waits for `StardewArtCache.isIdle` (10 s), disposes, waits for idle, repeats "drain Room's thread, wait for idle" until nothing new was handed to it, then closes the database and shuts the thread (ASV-172 / PR #97 pattern). `show()` waits for the farm line; `longPress` waits for the menu entry; new `awaitGiftTiles`, `awaitPlanks`, `awaitMenuClosed` wait on what each test asserts. No production code changed; no test removed or weakened (the same 9 tests, same assertions).
- `./gradlew testDebugUnitTest --tests 'com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailScreenTest' --rerun` (JDK 21) 30 times in a row: 30 × (tests="9" failures="0" errors="0"), every run exit 0. The Kent test alone with `--rerun`, 10 times: 10 × (tests="1" failures="0").
- Validate command: first run, `testDebugUnitTest` 1090 tests, 0 failed; `performanceTest` 1 failed, `SearchKeystrokePerformanceTest.keystrokeToRowsOnScreen` ("keystroke to rows for "s" took 184.97 ms") with the machine at load average 38 (other worktrees building); unrelated to this test-only change. Re-run: `BUILD SUCCESSFUL in 22s` (`testDebugUnitTest` up to date, `performanceTest` 5 tests, 0 failed), "Reference data ok. 830 image names checked…", "missing 0", "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date", exit 0. No local JVM crash seen.
- Review round 1 (REQUEST CHANGES): the reviewer saw the Kent test fail 1 in 30 class runs under load (`ComposeTimeoutException` in `longPress`, the menu never opened). Real cause, measured with a throwaway parameterized test (not committed) that ran the Kent body 150 times in one JVM with 12 CPU burners and logged, per run, whether the Friendship card (`HEARTS` tag) was on screen before the press, the tile's bounds before and after, and `opened`:
  - before the fix: **18 of 150 failed**. All 18 had no card before the press, and the tile moved from top 980 px to 1248 px (the card, 268 px, inserted above the gifts by `VillagerDetailScreen.kt:276-286` once `VillagerRelationshipModel.state`'s three Room flows emitted). `opened` stayed empty, so the press never resolved as a tap; it was cancelled by the move. The other 31 runs without the card before the press passed (it landed before the down or after the up); 101 had the card already.
  - with `show()` waiting for the card: **150 of 150 passed**, all with the card before the press.
  - Cause (b) in the review (a tap instead of a long press) is ruled out: `opened` was empty in every failure.
- Round-1 evidence (after merging `origin/master` at `bada598`):
  - the class with `--rerun`, under heavy load (12 CPU burners plus other sessions, load average 155 to 276): 39 runs in a row, 39 × (9 tests, 0 failures, 0 errors), stopped at 39 by the orchestrator because the burners were starving other builds;
  - the class with `--rerun`, no extra burners (other sessions building, load average 12.7 to 187): 49 of 50; run 14 (load 144) timed out after 5 s in `show()`'s first wait (tables + farm line), the search test taking 27.6 s in all. Slowness, not a race; the waits now share a 20 s limit (`WAIT_MS`, Decisions);
  - after that change, the class with `--rerun`, no extra burners (load average 8.5 to 76): **50 runs in a row, 50 × (9 tests, 0 failures, 0 errors)**, every run exit 0, no JVM crash.
- Round-1 validate command (JDK 21, after the merge):
  - Run 1: `VillagerRelationshipCardTest.theEventsCount_followsTheRoommate` failed with "connection pool has been closed". That is the ASV-170 flake PR #97 (ASV-172) fixes; #97 is not on `master` yet, and the file is outside this ticket.
  - Run 2: `testDebugUnitTest` 1338 tests, 0 failed; `performanceTest` failed only on `SearchKeystrokePerformanceTest.keystrokeToRowsOnScreen` at load average about 40, the known timing failure under load, unrelated to this change.
  - Run 3: `BUILD SUCCESSFUL` (`testDebugUnitTest` up to date from run 2, `performanceTest` 5 of 5), "Reference data ok. 830 image names checked…", "missing 0", "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date", exit 0.

## Follow-ups

- `VillagerDetailNavTest` and `VillagerDetailScreenshotTest` still close their database right after disposing (no Room-thread drain); same hazard as cause 2 if they ever flake. `ChildrenScreenTest` and `VillagersNavGraphTest` build their own databases too.
