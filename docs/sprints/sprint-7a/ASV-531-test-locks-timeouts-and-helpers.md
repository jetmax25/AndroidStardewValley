# ASV-531: Make a hung test fail fast: a per-test watchdog, Gradle task timeouts, bounded co-op test waits and one test-shell helper (BACKLOG 13.8.3, 14.8.2, 13.8.6, 13.8.7)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.8.3, 14.8.2, 13.8.6 (the rest: `CoopSprintFiveTest`'s timeouts were done by ASV-496, #260; `withTimeout` at `test/…/ui/shell/CoopSprintFiveTest.kt:134-145` on `c3204d5b`), 13.8.7 (deleted from the backlog by the sprint-7 plan). 13.8.2 (the teardown lock check) was split out to ASV-525 at the sprint-7a gate review.
**Parity row:** — (backlog: test infrastructure)
**iOS reference (at `034ccf35`):** none (test infrastructure of the Android suite).

## Scope

- **13.8.3 a per-test watchdog and Gradle task timeouts.** No JUnit `Timeout` rule and no Gradle `Test.timeout` exist (`grep -rn "rules.Timeout" app/src/test`: none; `app/build.gradle`'s `tasks.withType(Test)` blocks at `:111`, `:135` and `:161` set no timeout); the only suite-wide bound is the job's `timeout-minutes: 45` (the CI workflow `android.yml:20`).
  - **The 13 existing `@Test(timeout = …)`** are all in `saveimport`: `SaveElementNamesRulesTest.kt:310`; `CoopSaveRulesTest.kt:159, 445, 476, 508, 538, 573, 592`; `SaveProgressRulesTest.kt:105, 174, 467`; `SaveSnapshotPerformanceTest.kt:25`; `SaveHeaderRulesTest.kt:231` (`grep -rn "@Test(timeout" app/src/test`: 13 lines, 5 files). None of the five classes uses `RoomTestDb` or a `@RunWith` runner (`grep -c "RoomTestDb\|RunWith"`: 0 in each), so the watchdog never wraps them and they keep JUnit's own per-method bound unchanged. For any later test that has both: JUnit's `FailOnTimeout` is applied to the method statement, inside every rule, so the smaller bound wins. A `@Test(timeout)` shorter than the watchdog fails first with JUnit's own message (its body runs on JUnit's timeout thread, so such a test must not be a Robolectric one; recorded in `TestWatchdog`'s KDoc). The watchdog fires only past its own bound and interrupts the thread waiting on JUnit's. `RoomTestDbTest.aJUnitTimeoutInsideTheWatchdog_failsWithJUnitsMessage` pins this.
  - New `test/…/testing/TestWatchdog.kt`: a `TestRule` that runs the test **on the thread JUnit gave it**. Robolectric runs each test on its sandbox's main thread, and JUnit's `Timeout` / `FailOnTimeout` moves the statement to a new thread, which breaks a Robolectric test's looper and Compose rule; try `Timeout` first and record what fails. The rule starts a daemon timer. On expiry it prints every thread's stack (`Thread.getAllStackTraces()`) to stderr and interrupts the test thread (`runBlocking`, a `Mutex.lock` under `runBlocking` and `Thread.sleep` all end on an interrupt); the test then fails with a message naming the bound. The bound is 3 × the slowest single test of a full `testDebugUnitTest` run, read from `app/build/test-results/` and recorded, rounded up to whole minutes.
  - `RoomTestDb` applies it. It becomes a `TestRule` wrapping its `ExternalResource` behaviour, still outermost, `ORDER` unchanged. 190 of the suite's 355 test files reference `RoomTestDb` (`grep -rl RoomTestDb app/src/test | wc -l`: 190; `grep -rl "@Test" app/src/test | wc -l`: 355): every one that opens a database, which is where every recorded hang came from (#227's held lock, ASV-453's `CoopChromeTest`). No test class is edited to get it.
  - `app/build.gradle`: `tasks.withType(Test).configureEach { timeout = Duration.ofMinutes(N) }` (one N for `testDebugUnitTest`, one for `performanceTest`). Each is about 1.5 × the task's current CI duration (read from three recent CI runs, recorded), and both stay under the job's 45 minutes. A hang outside a `RoomTestDb` test then still ends the task with Gradle's own failure instead of the job's cancel. Single-writer hotspot (PROCESS "Parallelism"): claimed at dispatch.
- **14.8.2 `test/…/ui/checklists/CoopChecklistsTest.kt`.** Bare `runBlocking` with no timeout at `:135` (`addSam`), `:138` (`setViewedPlayer`) and `:143` (`farm()`); `:146` is already bounded (`withTimeout` at `:148`). Wrap each in `withTimeout(TIMEOUT)` as `:140` does.
- **13.8.6 (the rest).**
  - `test/…/ui/farm/FarmSettingsScreenTest.kt`: the `@After` (`clear`, `:100-103`) clears preferences only. After `addPlayerSam_thenTheHostCannotBeRemoved_thenRemoveSamShowsTheStepperAtOne` (`:263`, its KDoc's "Remove Sam" at `:260`) the co-op lock may still be held. The test waits for `!CoopPlayers.lockFor(home).isLocked` after "Remove Sam", as `CoopChromeTest` does (`:157`), so ASV-525's teardown check finds it free.
  - `test/…/ui/shell/CoopChromeTest.kt`: `testRosterEditsAndSwitchesNeverFireACheckOffOrAMilestone` (`:251-266`) reads the rows only after removing Ben (`:260`, rows read `:262-265`), so a stray completion under Ben's id is hidden behind his tombstone. Read and assert the rows (no completion, only roster rows) once before `removePlayer` too. `choose(id, viewing = id)` (`:151-158`) has no precondition and a default `viewing = id` that is wrong for the host, whose progress id is `ProgressScope.HOST`, as the call at `:258` has to pass. Default `viewing` to `PlayerRecord.progressPlayerId(id, home)` and assert the chosen row exists before tapping it.
  - `test/…/ui/itemdetail/ItemDetailScreenTest.kt`: bare `runBlocking` at `:356`, `:391` and `:426` (`:322` runs inside `waitUntil`); wrap each in `withTimeout`.
- **13.8.7 one test-shell helper.** `test/…/ui/shell/ShellTestEnvironment.kt` (`shellTestEnvironment` `:31`, `liveShellEnvironment` `:55`, `WithShellEnvironment` `:68`) and `test/…/ui/checklists/ChecklistsTestShell.kt` (`rememberTestShellEnvironment` `:29`, `WithTestShell` `:45`, `TestShell.composer`) each build a `ShellEnvironment`.
  - Make one builder (in `ShellTestEnvironment.kt`) the only place a test `ShellEnvironment` is constructed. `ChecklistsTestShell.kt`'s two functions become thin delegates to it.
  - Keep every function's signature and its first frame. The Checklists helper's farm line starts `null` and follows the store; `shellTestEnvironment`'s is read now and fixed; `liveShellEnvironment`'s is read now and follows.
  - **No call site changes** (33 test files call the Checklists helper, 14 the shell one), so no other ticket's test file is touched and no golden moves.

## Test files this ticket may edit

Exactly these, and no other: `test/…/testing/RoomTestDb.kt`, `test/…/testing/TestWatchdog.kt` (new), `test/…/testing/RoomTestDbTest.kt` (new), `test/…/ui/checklists/CoopChecklistsTest.kt`, `test/…/ui/farm/FarmSettingsScreenTest.kt`, `test/…/ui/shell/CoopChromeTest.kt`, `test/…/ui/itemdetail/ItemDetailScreenTest.kt`, `test/…/ui/shell/ShellTestEnvironment.kt`, `test/…/ui/checklists/ChecklistsTestShell.kt`.

- None of these is edited by ASV-530 (`FarmsListModelTest`, `EquipmentScreenTest`, `FishPondsScreenTest`, `CommunityCenterScreenTest`, `MachinesScreenTest`, `SearchPerformanceTest`), ASV-536 (`PerfectionScreenTest`, `PerfectionTrackersTest`, `NextBestStepTest`) or ASV-545 (`UpgradePlannerScreenTest`, `AnimalsScreenTest`).
- This ticket edits none of theirs: a watchdog or timeout failure in any other test file is **not fixed here**. It is recorded as a new BACKLOG row (test, bound, stack) and the bound is raised only if the test is merely slow (recorded).
- So this ticket needs no order against 530, 536 or 545. ASV-525, which can make other tests fail, is ordered after all four.

## Out of scope

- The teardown lock check (ASV-525) and the locks ASV-534 and ASV-535 add to it.
- The flakes of ASV-530 (other test files).
- Removing the twenty hand waits: they stay; each is harmless and some wait for more than a lock.
- `CoopSprintFiveTest` (done by ASV-496; ASV-547 adds a case).

**Files:** `test/…/testing/RoomTestDb.kt` (the watchdog only), `test/…/testing/TestWatchdog.kt` (new), `test/…/testing/RoomTestDbTest.kt` (new), `app/build.gradle` (`Test.timeout` only), `test/…/ui/checklists/CoopChecklistsTest.kt`, `test/…/ui/farm/FarmSettingsScreenTest.kt`, `test/…/ui/shell/CoopChromeTest.kt`, `test/…/ui/itemdetail/ItemDetailScreenTest.kt`, `test/…/ui/shell/ShellTestEnvironment.kt`, `test/…/ui/checklists/ChecklistsTestShell.kt`, `docs/sprints/BACKLOG.md` (section 15: a row per watchdog failure recorded). About 240 lines (tests and test helpers about 230; Gradle about 10; no production code).

## Which existing tests this may make fail

- **The watchdog:** a test slower than the bound (3 × the slowest measured test, so none on the run it is measured from); a test that swallows an interrupt. Either is recorded as a BACKLOG row, not fixed here (see "Test files this ticket may edit").
- **Gradle `Test.timeout`:** none, unless the task's duration grows past 1.5 × today's; the close-out records the figures.

## Acceptance criteria

- [ ] `RoomTestDbTest.aHungTestFailsWithEveryThreadsStack`: a statement blocked in `runBlocking { CompletableDeferred<Unit>().await() }` under a 2 s watchdog fails within 5 s. Its failure names the bound, and stderr holds the `room-test-db` thread's stack.
- [ ] `RoomTestDbTest.theWatchdogKeepsRobolectricsThread`: a Robolectric test under the rule sees `Looper.getMainLooper().isCurrentThread` true.
- [ ] `RoomTestDbTest.aJUnitTimeoutInsideTheWatchdog_failsWithJUnitsMessage`: a plain JVM statement with a 1 s JUnit timeout under a 10 s watchdog fails with JUnit's `TestTimedOutException`, not the watchdog's message.
- [ ] `testDebugUnitTest` and `performanceTest` carry the configured `timeout`, printed by a one-off `doFirst` or `./gradlew help --task` and recorded. The bounds and the durations they come from are in the close-out.
- [ ] `CoopChecklistsTest` has no `runBlocking` without a `withTimeout` inside it (grep recorded), and `ItemDetailScreenTest` none at the three cited calls.
- [ ] `FarmSettingsScreenTest.addPlayerSam_thenTheHostCannotBeRemoved_thenRemoveSamShowsTheStepperAtOne` waits for the co-op lock and passes.
- [ ] `CoopChromeTest.testRosterEditsAndSwitchesNeverFireACheckOffOrAMilestone` asserts the rows before the removal too. It fails when a stray completion is written under Ben's id before the removal (a local edit, recorded). `choose()` checks the row exists and derives `viewing` from `PlayerRecord.progressPlayerId`.
- [ ] `grep -rn "ShellEnvironment(" app/src/test` finds one construction site (the shared builder); no golden changed.
- [ ] `git diff --name-only $(git merge-base HEAD origin/master)..HEAD -- app/src/test` lists only the files in "Test files this ticket may edit" (`-- app/src/test`).
- [ ] The full suite ran three times; every watchdog failure is recorded as a BACKLOG row (close-out).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Gate review) 13.8.2, the teardown lock check, is split out to ASV-525. | The check can turn unknown tests red, and fixing them would edit test files other tickets own. ASV-525 carries that fallout with a declared allow-list and its own ordering; this ticket keeps a fixed file list. |
| (Plan) The watchdog rides on `RoomTestDb`, not a base class or a rule added to 355 test files. | A rule in every class would touch every test file (a suite-wide hotspot); every recorded hang was in a database test. Gradle's `Test.timeout` bounds the rest. |
| (Plan) A watchdog that interrupts, not JUnit's `Timeout`, unless the implementer shows `Timeout` keeps Robolectric's thread. | `FailOnTimeout` runs the statement on a new thread; Robolectric tests run on the sandbox's main thread. Recorded either way. |
| (Gate review) The 13 `@Test(timeout)` in `saveimport` are left as they are. | None runs under `RoomTestDb`, so the two bounds never meet today. If they meet later, the smaller one wins (pinned by a test). |
| (Plan) 13.8.7 without call-site edits. | 47 test files call the two helpers; editing them would collide with most sprint-7 tickets' tests. |
| (Plan) No dependency. ASV-525 depends on this ticket (it adds the lock check to the same rule and test class). Tickets that edit `FarmSettingsScreenTest`, `CoopChromeTest`, `ItemDetailScreenTest` or `CoopChecklistsTest` follow it. | Infra startable on day one (the brief). |
| (Plan) Ports about 0 iOS lines. | Android test infrastructure. |

## Close-out

(Implementer fills.)
