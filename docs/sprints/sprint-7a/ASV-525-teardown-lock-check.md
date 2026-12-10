# ASV-525: Fail a test that leaves a process-wide lock held: the teardown lock check, with a declared allow-list (BACKLOG 13.8.2)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | infra | ASV-531 (`test/…/testing/RoomTestDb.kt`: the rule the check joins; `test/…/testing/RoomTestDbTest.kt`, which ASV-531 creates), ASV-530 (fallout order: its six flaky test files settle first), ASV-536 (fallout order: `PerfectionScreenTest`, `PerfectionTrackersTest`), ASV-545 (fallout order: `UpgradePlannerScreenTest`, `AnimalsScreenTest`) |

**Backlog:** `docs/sprints/BACKLOG.md` 13.8.2 (deleted from the backlog by the sprint-7 plan). Split out of ASV-531 at the sprint-7a gate review.
**Parity row:** — (backlog: test infrastructure)
**iOS reference (at `034ccf35`):** none (test infrastructure of the Android suite).

## Scope

- **The check, `test/…/testing/RoomTestDb.kt`.** `after()` (`:77-88`) cancels the scopes, drains Room's thread and closes the database. It never checks that the process-wide store locks are free, so a test that leaves one held deadlocks a later test in the same JVM (#227 hung CI for 45 minutes). Twenty test files wait by hand (`grep -rl isLocked app/src/test`: 20 files).
- Add, after `drain()` and before `db.close()`, a check over every process-wide lock, keyed by what the test's database holds, with **one production edit only**:
  - the farm ids: `1..seq` from `sqlite_sequence` for `Farm` (every farm the test ever inserted, deleted ones included), else `SELECT id FROM Farm`;
  - the player ids: `ProgressScope.HOST` (`""`), every distinct `playerId` of `tracker_progress`, and every roster entity id (`CoopRoster.DOMAIN` rows);
  - the maps, through their existing `internal` `lockFor` (each `computeIfAbsent` makes an unheld lock for a key never used, which passes):
    - `TodoStore.lockFor(farmId, domain)` for `TodoStore.DOMAIN` and `NotesStore.DOMAIN` (`notes/TodoStore.kt:204`);
    - `CoopPlayers.lockFor(farmId)` (`farm/CoopPlayers.kt:254`), `FarmSettingsModel.addLockFor(farmId)` (`farm/FarmSettingsModel.kt:281`), `PlantingsStore.lockFor(farmId)` (`crops/PlantingsStore.kt:90`), `AnimalRosterStore.lockFor(farmId)` (`animals/AnimalRosterStore.kt:81`);
    - per player: `SkillsProgress.lockFor` (`skills/SkillsProgress.kt:196`), `EquipmentScreenSource.lockFor` (`equipment/EquipmentScreenSource.kt:107`), `EradicationProgress.lockFor` (`monsters/EradicationProgress.kt:94`), `BuildingsProgress.lockFor` (`buildings/BuildingsProgress.kt:280`);
  - the global locks: `PerfectionListModels.toggleLock` (`perfection/PerfectionListModels.kt:215`, already `internal`) and `CraftingProgress`'s `lock` (`crafting/CraftingProgress.kt:130`, `private`: made `internal` with `@VisibleForTesting`, the one production edit).
  - Not added here: `FriendshipProgress.giftLock` (`villagers/FriendshipProgress.kt:191`, `private`) and ASV-533's friendship maps are added by ASV-534, which edits that file. BACKLOG 12.1's per-instance locks are ASV-535's: it drops the Books lock and adds four process-wide maps (Quests, Secret notes, Raccoon, Fish ponds) to the list as it makes them. `FarmStore`'s `selectionLock` (`farm/FarmStore.kt:413`, `private`, one global `Mutex`) is not added: it guards only the selected-farm read-modify-write of `selectFarm` and `deleteFarm`'s hand-over (`:110`, `:126`), each a `withLock` around one preference write; no recorded hang involved it; and adding it would be a second production edit to a hotspot file (`FarmStore.kt` is ASV-532 → ASV-549's). Sprint 7b's new locks are added by S7b-ASV-590. Each says so in its Scope.
- **The wait.** The check waits up to 5 s for every lock to be free, idling the main looper and draining Room between polls, so a write that releases on the main thread can finish. It then fails the test with the names and keys of the locks still held ("`CoopPlayers.lockFor(3)` still held at teardown"). The database still closes and Room's thread still stops when the check fails (the existing `finally`).
- **One list.** The check is one function over one list (`processLocks(farmIds, playerIds): List<Pair<String, Mutex>>`), so ASV-534, ASV-535 and S7b-ASV-590 each add a line.
- **The declared allow-list.** `RoomTestDb.KNOWN_HELD_LOCKS: List<KnownHeldLock>`, each entry `KnownHeldLock(testClass, testMethod, lockName, key, backlogRow)`; an entry matches a held lock on its lock name **and** key (`"CoopPlayers.lockFor"`, `"1"`), never the name alone.
  - A test on the list whose named lock is still held after the wait passes, and prints one stderr line naming the entry and its BACKLOG row. Any other held lock in that test still fails it.
  - An entry whose test ends with the lock free prints a "stale allow-list entry" line, so the ticket that fixes the defect removes the entry. It does not fail: the fixing ticket may not own `RoomTestDb.kt`.
  - Every entry carries its own BACKLOG row id (`backlogRow`, e.g. `"15.2"`), added to `docs/sprints/BACKLOG.md` by this ticket (section 15, "Sprint 7 plan rows": test, lock, the stack at teardown).
  - The list starts empty and grows only from this ticket's three full-suite runs.
- **Release after reporting.** The lock maps are JVM-wide, farm ids restart at 1 in every `RoomTestDb` and the suite runs with no `forkEvery` (`app/build.gradle:111-161`), so a lock left held would deadlock the next test on that key, or fail it naming a lock it never took: the allow-list would move the defect onto another test. So after the check reports (fail, or allow-listed pass), it **releases every lock still held, listed or not**:
  - a map lock is removed from its map (`remove(key, mutex)`), so the next test's `computeIfAbsent` makes a fresh, unheld lock;
  - a global lock (`CraftingProgress`'s `lock`, `PerfectionListModels.toggleLock`, later `giftLock`) is `unlock()`ed: `withLock` locks with a null owner, so `unlock()` with no owner releases it. A lock taken with an owner would throw there; the check catches it and fails the test naming it.
  - Risk, recorded in the KDoc: the leaking coroutine, if it ever resumes, later calls `unlock()` on a lock no longer locked (or on a removed map lock) and throws `IllegalStateException` in its own scope. `RoomTestDb` cancels the test's scopes before the check, so it normally never resumes; a throw there is that test's defect, already reported.
- **Leak cases clean up.** Every `RoomTestDbTest` case that leaves a lock held on purpose (here, and the cases ASV-534, ASV-535 and S7b-ASV-590 add) also releases its own lock in a `finally`, so the suite never relies on the check's release to stay unblocked.

## Fallout: what this ticket may edit, and what it records instead

- **Edits:** only the files under **Files**. It edits **no other test file**, so it cannot collide with another sprint-7a ticket's tests.
- **A test that fails the check** in any of the three full-suite runs is either:
  - a lock held by this ticket's own test code: fixed here; or
  - any other test: an allow-list entry plus its BACKLOG row. The owner of that test (a later ticket, or the S9 catch-up) fixes it and drops the entry.
- **Known:** `FarmSettingsScreenTest.addPlayerSam_thenTheHostCannotBeRemoved_thenRemoveSamShowsTheStepperAtOne` is already fixed by ASV-531 (it waits for the co-op lock).
- **Likely entries:** screen tests whose last step ticks through a locked path with no hand wait (Skills, Equipment, Monsters / Kill goals, Crafting, Perfection, Animals, Buildings, Notes and to-do screens).
- **Order:** this ticket follows ASV-530, ASV-536 and ASV-545, which edit lock-path screen tests (Equipment, Fish ponds, Community Center, Machines, Perfection, Animals, Buildings). The runs then see those tests in their sprint-7a shape, and no entry names a test those tickets are about to rewrite.
- **Budget:** the fallout costs one list line and one BACKLOG row per failing test, about 3 lines each. Past 15 entries, the implementer stops and records the count in the close-out instead of growing the list. The sprint's orchestrator then decides between two outcomes: ship the check in report-only mode (it prints and releases held locks but fails no test, behind a `REPORT_ONLY` constant in `RoomTestDb`, with one BACKLOG row to turn it on), or split the ticket again.

## Out of scope

- The watchdog, Gradle timeouts and test-shell helper (ASV-531).
- Fixing any test outside **Files** (recorded instead, above).
- The friendship locks (ASV-534), the 12.1 maps (ASV-535) and sprint 7b's locks (S7b-ASV-590).
- Removing the twenty hand waits: they stay.

**Files:** `test/…/testing/RoomTestDb.kt` (the check, the list, the allow-list), `test/…/testing/RoomTestDbTest.kt` (lock-check cases; the class is ASV-531's), `…/crafting/CraftingProgress.kt` (the lock's visibility), `docs/sprints/BACKLOG.md` (section 15, one row per allow-list entry). No golden. About 230 lines (Kotlin main about 3; tests and test helpers about 180; allow-list and BACKLOG rows about 45 at the 15-entry cap).

## Acceptance criteria

- [x] `RoomTestDbTest.aLockLeftHeld_failsTheTestThatLeftIt`: a statement run through the rule takes `CoopPlayers.lockFor(farmId)` of a farm it inserted and never releases it. It fails at teardown naming that lock, and the database is closed anyway.
- [x] `RoomTestDbTest.aLockReleasedWithinTheWait_passes`: a lock released 1 s after the statement ends passes.
- [x] `RoomTestDbTest.everyProcessLockIsChecked`: a held `CraftingProgress` lock and a held `PerfectionListModels.toggleLock` each fail, and the check's list names every map in Scope.
- [x] `RoomTestDbTest.anAllowListedLock_passesAndOnlyThatLock`: a statement named by a test-only entry passes with its named lock and key held, prints the entry's BACKLOG row, and still fails when a second, unlisted lock is held too, or the same lock under another key.
- [x] `RoomTestDbTest.aHeldLockIsReleasedForTheNextTest`: two rules in sequence. The first leaves an allow-listed `CoopPlayers.lockFor(1)` held and passes; the second takes `CoopPlayers.lockFor(1)` within 1 s and passes. The same with an unlisted held lock: the first fails, the second still takes it within 1 s.
- [x] Every leak case in `RoomTestDbTest` releases its own lock in a `finally` (read in review).
- [x] `RoomTestDbTest.everyAllowListEntryNamesABacklogRow`: every `KNOWN_HELD_LOCKS` entry has a non-blank `backlogRow` matching `^\d+(\.\d+)+$`, and that id appears as a row of `docs/sprints/BACKLOG.md` (read from the repo root).
- [x] `git diff --name-only $(git merge-base HEAD origin/master)..HEAD -- app/ docs/sprints/BACKLOG.md` lists only the files under **Files** (this ticket's own doc and its status surfaces are outside the filter).
- [x] The close-out records `grep -c "stale allow-list entry"` over the three runs' stderr (expected 0).
- [x] The full suite ran three times with the check on; every failure is fixed in this ticket's own tests or listed (entry plus BACKLOG row), and the close-out lists them with their count.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Gate review) Split out of ASV-531. | The reviewer preferred the split: the check's fallout is unbounded and would edit other tickets' test files. A declared allow-list turns each recorded defect into a BACKLOG row instead of a red suite, and the ticket keeps a fixed file list. |
| (Plan) The lock check reads the keys from the test's database and calls the existing `internal` `lockFor`s, rather than adding a lock registry to production code. | One production edit (`CraftingProgress`'s visibility) instead of about ten. The lock files are edited by other sprint-7 tickets (ASV-532, ASV-533, ASV-537, ASV-549), so a registry would order this ticket against all of them. A key no row records (a lock under a farm the test never inserted) escapes the check: accepted, since every recorded hang was on the test's own farm. |
| (Delta review) The check releases every held lock after reporting. | The maps are JVM-wide and farm ids repeat across `RoomTestDb`s with no `forkEvery`; an unreleased lock moves the defect onto the next test with that key. |
| (Gate review) A stale allow-list entry warns, it does not fail. | The ticket that fixes a listed test may not own `RoomTestDb.kt` in its stage. Failing would force an order on it; the warning plus the BACKLOG row keeps the entry visible. |
| (Gate review) Ordered after ASV-530, ASV-536 and ASV-545. | Those tickets edit lock-path screen tests; running the fallout after them lists each test in its final sprint-7a shape. |
| (Plan) Ports about 0 iOS lines. | Android test infrastructure. |
| (Implementer) `processLocks(farmIds, playerIds)` returns `List<RoomTestDb.ProcessLock>` (name, key, the `Mutex`, and how to release it), not `List<Pair<String, Mutex>>`. Still one function over one list, one line per lock. | The allow-list matches on the name **and** the key, and the release must know a map lock's map and key; a `Pair` would have had to be parsed back. ASV-534, ASV-535 and S7b-ASV-590 add an `add(mapLock(...))` or `add(ProcessLock(...))` line. |
| (Implementer) A map lock is released by `remove(key, mutex)` on its owner's static `ConcurrentHashMap`, found by reflection (`ProcessLock.release`). | The maps are `private`; making each `internal` would be nine production edits against the ticket's one. Test code only. |
| (Implementer) The lock check runs even when the drain fails (its failure is added as suppressed). | A failed drain would otherwise leave a held lock unreleased and deadlock the next test on its key. |
| (Implementer) `RoomTestDb` takes `knownHeldLocks` (default `KNOWN_HELD_LOCKS`) and `lockWaitMillis` (default 5 s) as constructor parameters. | The test-only allow-list entries of `RoomTestDbTest`, and a 300 ms wait for its leak cases so each costs a fraction of a second; every suite test keeps the defaults. |
| (Implementer) Farm ids are `1..seq` (from `sqlite_sequence`) plus the stored `Farm` ids, and only the stored ids past a `seq` of 1,000. | A test that inserts a farm with a huge explicit id would otherwise make a million map entries at teardown. |
| (Review of #322, B1) The farm and player ids are read on a daemon thread bounded by the lock wait (at least 2 s). When the read times out or fails, the failure says so ("Room's connection is held") and the check walks every locked entry of every lock map instead (`lockedMapEntries`, through the same reflection as the release), plus the global locks. The drain's bound is a constructor parameter (`drainTimeoutMillis`, default 30 s). | A transaction left open after a drain timeout holds the in-memory database's only connection, and the pool's wait ignores interrupts; teardown is outside the watchdog, so the read hung the whole Gradle task (the reviewer's 50 s latch). The 2 s floor keeps a short test wait from timing out a healthy read. |
| (Review of #322, N2) The wait and the report run in a `try`, the release in its `finally`. | A throw during the wait (an interrupt) still releases every held lock. |
| (Review of #322, N7) Farm ids also include every `farmId` of `tracker_progress`. | A test may write rows for a farm with no `Farm` row; its locks are then checked too. |
| (Review of #322, N6) `SaveImportModel.READ_LIMIT` (`saveimport/SaveImportModel.kt:561`, a process-wide `SaveReadLimit(2)` semaphore) is not checked. Owner: ASV-549 (save-import rules and races), which may add it to `processLocks` if a test is found leaving a permit taken. | It is a semaphore, not a `Mutex`: "held" means fewer than 2 permits, and a release would hand back a permit the test never took. No recorded hang involved it. |
| (Implementer) Line cites moved since the ticket was written: `after()` is `RoomTestDb.kt:92-103` on the base (`:77-88` in Scope); `FriendshipProgress.giftLock` is at `villagers/FriendshipProgress.kt:220`; after the merge of `origin/master` (#310, ASV-537) `SkillsProgress.lockFor` is at `skills/SkillsProgress.kt:202` and `EquipmentScreenSource.lockFor` at `equipment/EquipmentScreenSource.kt:133`. | ASV-531, ASV-533 and ASV-537 merged after the ticket was written. |

## Close-out

- **The check:** `RoomTestDb.after()` cancels the scopes, drains, then runs `checkProcessLocks()` before `db.close()`; the close and the thread stop stay in the `finally`. `processLocks` lists 11 locks: `TodoStore.lockFor` (both domains), `CoopPlayers.lockFor`, `FarmSettingsModel.addLockFor`, `PlantingsStore.lockFor`, `AnimalRosterStore.lockFor`, per player `SkillsProgress`, `EquipmentScreenSource`, `EradicationProgress` and `BuildingsProgress` `.lockFor`, and the globals `CraftingProgress.lock` (made `internal` + `@VisibleForTesting`, the one production edit) and `PerfectionListModels.toggleLock`.
- **Full-suite runs with the check on** (`testDebugUnitTest`, the second and third with `--rerun`, base `8ee454d4`): run 1: 3,609 tests, 0 failed (7m56s); run 2: 3,609, 0 failed (7m41s); run 3: 3,609, 0 failed (8m06s). No test failed the check in any run, so `KNOWN_HELD_LOCKS` stays empty and BACKLOG section 15 gains no row (0 of the 15-entry budget; no `REPORT_ONLY` needed).
- **After merging `origin/master`** (`11b69a24`: #301 ASV-532, #310 ASV-537, #312 ASV-543), a fifth run (`assembleDebug testDebugUnitTest`): 3,662 tests, 0 failed, 0 stale (9m34s). Those merges add no process-wide lock.
- **`grep -c "stale allow-list entry"`** over the three runs' stderr (the Gradle logs and every result XML's `system-err`): 0, 0, 0. In those runs the only `RoomTestDb:` stderr lines were `RoomTestDbTest`'s own test-only entry (`BACKLOG 15.99`, two lines per run); since the review fix (N5) those cases capture their stderr, so the suite prints none.
- **Mutations** (each applied alone, `RoomTestDbTest` run, then reverted; all 10 caught): no check called (5 cases fail); match on name only (`anAllowListedLock_…`); no release (`anAllowListedLock_…`, `everyProcessLockIsChecked`, `aHeldLockIsReleased…`); no wait (`aLockReleasedWithinTheWait_passes`); the `BuildingsProgress` line dropped (`everyProcessLockIsChecked`); stored farms only, no `sqlite_sequence` (`everyProcessLockIsChecked`); roster ids not read (`everyProcessLockIsChecked`); a global lock not unlocked (`everyProcessLockIsChecked`); the stale line not printed (`anAllowListedLock_…`); a bogus allow-list entry with row 15.998 (`everyAllowListEntryNamesABacklogRow`).
- **Validate** (split as the orchestrator set it): `assembleDebug lintDebug performanceTest` green (2m01s); `testDebugUnitTest verifyRoborazziDebug --rerun-tasks` green (9m19s; a fourth full run with the check on: 3,609 tests, 0 failed, 0 stale); the four Python checks exit 0.
- **Review of #322 (APPROVE WITH PRE-MERGE FIXES):** B1 and N1 to N8 done on the same branch: the key read is bounded with the map walk as its fallback (B1), the release is in a `finally` (N2), seven new cases (a transaction left open, a lock in the rule's own scope, the host's lock with no tracker rows, a farm only `tracker_progress` records, a main-thread release, a failed drain with a lock held, and no stale line when the listed lock is held), a made-up BACKLOG text for the row checker (N3), the KDoc risk note (N4), the 15.99 cases' stderr captured (N5: no `RoomTestDb:` line in the suite's stderr), `READ_LIMIT` recorded (N6), the `tracker_progress` farm ids (N7), and the moved cites (N8).
- **Open PRs checked for new process-wide locks** (at branch time): #306 (ASV-548), #316 (ASV-542), #315 (ASV-541), #317 (ASV-504), #310 (ASV-537): none adds one (#310 only moves `SkillsProgress.lockFor` and `EquipmentScreenSource.lockFor` within their files; the check calls them by name). #305 (ASV-544) adds a `private val lock = Mutex()` per `ContentPackApplier` instance (`ui/shell/ContentPackApplier.kt`), not process-wide: not for this list. Nothing left for the orchestrator to add.

