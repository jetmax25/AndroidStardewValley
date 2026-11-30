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

- [x] Every test in `VillagerDetailScreenTest` passes 30 runs in a row locally (`./gradlew testDebugUnitTest --tests '*.ui.villagers.VillagerDetailScreenTest' --rerun`, 0 failures).
- [x] CI is green on the PR (run 46430517246, `build` pass in 7m43s).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| `show()` also waits until the bar names the farm (`"<name>, …"`, `Unnamed Farm` with none), not only for the tables. | From the store's first farm on, a gift's availability is settled (Kent year 1 is unavailable for good), so the tests asserting "no tile offers it" check a settled screen, not an early frame. |
| Waits are `waitUntil(5_000)` on the condition each test then asserts (`awaitGiftTiles`, `awaitPlanks`, the menu entry showing / gone, the no-matches row); the teardown art wait is 10 s like ASV-172. No fixed sleeps. | Ticket rule; same timeouts as the existing waits in the class. |
| `VillagerDetailNavTest` and `VillagerDetailScreenshotTest` are not changed. | They share no helper with this class (each builds its own database and teardown); the Scope allows them only if they share helpers. Recorded as a follow-up. |

## Close-out

- Cause 1, no waits: `longPress` (`:157`) fired the long press and returned; `menuEntry()` was then read before the menu had composed. Seen locally before the fix: 1 of 6 class runs failed `gaveAsGiftToday_isDisabledForKent_inYearOne` with "could not find any node that satisfies: (Text … contains 'Gave as gift today')", the same failure ASV-172 recorded. Likewise `:257` read the tiles right after the stamp landed in the database, before `canGiftToday` had re-emitted to the screen, and the pill / search assertions read tiles a frame early.
- Cause 2, teardown: `@After` disposed and closed the database, but a query or the gift write (`launchEdit`) could still be on Room's executor ("connection pool has been closed").
- Fix, `VillagerDetailScreenTest.kt` only: the database runs queries and writes on one test-owned thread; `@After` waits for `StardewArtCache.isIdle` (10 s), disposes, waits for idle, repeats "drain Room's thread, wait for idle" until nothing new was handed to it, then closes the database and shuts the thread (ASV-172 / PR #97 pattern). `show()` waits for the farm line; `longPress` waits for the menu entry; new `awaitGiftTiles`, `awaitPlanks`, `awaitMenuClosed` wait on what each test asserts. No production code changed; no test removed or weakened (the same 9 tests, same assertions).
- `./gradlew testDebugUnitTest --tests 'com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailScreenTest' --rerun` (JDK 21) 30 times in a row: 30 × (tests="9" failures="0" errors="0"), every run exit 0. The Kent test alone with `--rerun`, 10 times: 10 × (tests="1" failures="0").
- Validate command: first run, `testDebugUnitTest` 1090 tests, 0 failed; `performanceTest` 1 failed, `SearchKeystrokePerformanceTest.keystrokeToRowsOnScreen` ("keystroke to rows for "s" took 184.97 ms") with the machine at load average 38 (other worktrees building); unrelated to this test-only change. Re-run: `BUILD SUCCESSFUL in 22s` (`testDebugUnitTest` up to date, `performanceTest` 5 tests, 0 failed), "Reference data ok. 830 image names checked…", "missing 0", "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date", exit 0. No local JVM crash seen.

## Follow-ups

- `VillagerDetailNavTest` and `VillagerDetailScreenshotTest` still close their database right after disposing (no Room-thread drain); same hazard as cause 2 if they ever flake. `ChildrenScreenTest` and `VillagersNavGraphTest` build their own databases too.
