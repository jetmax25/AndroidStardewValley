# ASV-525: Fail a test that leaves a process-wide lock held: the teardown lock check, with a declared allow-list (BACKLOG 13.8.2)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | infra | ASV-531 (`test/…/testing/RoomTestDb.kt`: the rule the check joins; `test/…/testing/RoomTestDbTest.kt`, which ASV-531 creates), ASV-530 (fallout order: its six flaky test files settle first), ASV-536 (fallout order: `PerfectionScreenTest`, `PerfectionTrackersTest`), ASV-545 (fallout order: `UpgradePlannerScreenTest`, `AnimalsScreenTest`) |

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
    - `CoopPlayers.lockFor(farmId)` (`farm/CoopPlayers.kt:236`), `FarmSettingsModel.addLockFor(farmId)` (`farm/FarmSettingsModel.kt:281`), `PlantingsStore.lockFor(farmId)` (`crops/PlantingsStore.kt:90`), `AnimalRosterStore.lockFor(farmId)` (`animals/AnimalRosterStore.kt:81`);
    - per player: `SkillsProgress.lockFor` (`skills/SkillsProgress.kt:196`), `EquipmentScreenSource.lockFor` (`equipment/EquipmentScreenSource.kt:107`), `EradicationProgress.lockFor` (`monsters/EradicationProgress.kt:94`), `BuildingsProgress.lockFor` (`buildings/BuildingsProgress.kt:280`);
  - the global locks: `PerfectionListModels.toggleLock` (`perfection/PerfectionListModels.kt:215`, already `internal`) and `CraftingProgress`'s `lock` (`crafting/CraftingProgress.kt:130`, `private`: made `internal` with `@VisibleForTesting`, the one production edit).
  - Not added here: `FriendshipProgress.giftLock` (`villagers/FriendshipProgress.kt:191`, `private`) and ASV-533's friendship maps are added by ASV-534, which edits that file. BACKLOG 12.1's per-instance locks are ASV-535's: it drops the Books lock and adds four process-wide maps (Quests, Secret notes, Raccoon, Fish ponds) to the list as it makes them. `FarmStore`'s `selectionLock` (`farm/FarmStore.kt:410`, `private`, one global `Mutex`) is not added: it guards only the selected-farm read-modify-write of `selectFarm` and `deleteFarm`'s hand-over (`:110`, `:126`), each a `withLock` around one preference write; no recorded hang involved it; and adding it would be a second production edit to a hotspot file (`FarmStore.kt` is ASV-532 → ASV-549's). Sprint 7b's new locks are added by S7b-ASV-590. Each says so in its Scope.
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

- [ ] `RoomTestDbTest.aLockLeftHeld_failsTheTestThatLeftIt`: a statement run through the rule takes `CoopPlayers.lockFor(farmId)` of a farm it inserted and never releases it. It fails at teardown naming that lock, and the database is closed anyway.
- [ ] `RoomTestDbTest.aLockReleasedWithinTheWait_passes`: a lock released 1 s after the statement ends passes.
- [ ] `RoomTestDbTest.everyProcessLockIsChecked`: a held `CraftingProgress` lock and a held `PerfectionListModels.toggleLock` each fail, and the check's list names every map in Scope.
- [ ] `RoomTestDbTest.anAllowListedLock_passesAndOnlyThatLock`: a statement named by a test-only entry passes with its named lock and key held, prints the entry's BACKLOG row, and still fails when a second, unlisted lock is held too, or the same lock under another key.
- [ ] `RoomTestDbTest.aHeldLockIsReleasedForTheNextTest`: two rules in sequence. The first leaves an allow-listed `CoopPlayers.lockFor(1)` held and passes; the second takes `CoopPlayers.lockFor(1)` within 1 s and passes. The same with an unlisted held lock: the first fails, the second still takes it within 1 s.
- [ ] Every leak case in `RoomTestDbTest` releases its own lock in a `finally` (read in review).
- [ ] `RoomTestDbTest.everyAllowListEntryNamesABacklogRow`: every `KNOWN_HELD_LOCKS` entry has a non-blank `backlogRow` matching `^\d+(\.\d+)+$`, and that id appears as a row of `docs/sprints/BACKLOG.md` (read from the repo root).
- [ ] `git diff --name-only $(git merge-base HEAD origin/master)..HEAD -- app/ docs/sprints/BACKLOG.md` lists only the files under **Files** (this ticket's own doc and its status surfaces are outside the filter).
- [ ] The close-out records `grep -c "stale allow-list entry"` over the three runs' stderr (expected 0).
- [ ] The full suite ran three times with the check on; every failure is fixed in this ticket's own tests or listed (entry plus BACKLOG row), and the close-out lists them with their count.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Gate review) Split out of ASV-531. | The reviewer preferred the split: the check's fallout is unbounded and would edit other tickets' test files. A declared allow-list turns each recorded defect into a BACKLOG row instead of a red suite, and the ticket keeps a fixed file list. |
| (Plan) The lock check reads the keys from the test's database and calls the existing `internal` `lockFor`s, rather than adding a lock registry to production code. | One production edit (`CraftingProgress`'s visibility) instead of about ten. The lock files are edited by other sprint-7 tickets (ASV-532, ASV-533, ASV-537, ASV-549), so a registry would order this ticket against all of them. A key no row records (a lock under a farm the test never inserted) escapes the check: accepted, since every recorded hang was on the test's own farm. |
| (Delta review) The check releases every held lock after reporting. | The maps are JVM-wide and farm ids repeat across `RoomTestDb`s with no `forkEvery`; an unreleased lock moves the defect onto the next test with that key. |
| (Gate review) A stale allow-list entry warns, it does not fail. | The ticket that fixes a listed test may not own `RoomTestDb.kt` in its stage. Failing would force an order on it; the warning plus the BACKLOG row keeps the entry visible. |
| (Gate review) Ordered after ASV-530, ASV-536 and ASV-545. | Those tickets edit lock-path screen tests; running the fallout after them lists each test in its final sprint-7a shape. |
| (Plan) Ports about 0 iOS lines. | Android test infrastructure. |

## Close-out

(Implementer fills.)
