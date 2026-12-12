# ASV-590: Add the Cave Guide's three process-wide locks to the teardown lock check

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | infra | S7a-ASV-534 (`test/…/testing/RoomTestDb.kt`, `test/…/testing/RoomTestDbTest.kt`: the last sprint-7a writer of both, after S7a-ASV-525's check and S7a-ASV-535's maps), ASV-562 (`caveguide/MinesProgress.kt`: `MinesProgress.lockFor`), ASV-568 (`caveguide/MinesPrepChecklist.kt`: `MinesPrepChecklist.lockFor`), ASV-572 (`caveguide/SkullCavernProgress.kt`: `SkullCavernProgress.lockFor`) |

**Backlog:** none (found at the sprint-7b gate review: sprint 7b adds process-wide locks that S7a-ASV-525's list does not know).
**Parity row:** — (test infrastructure)
**iOS reference (at `034ccf35`):** none (test infrastructure of the Android suite).

## Scope

- Sprint 7b adds three process-wide per-farm lock maps, each a `companion object` map of `Mutex` with an `internal` `lockFor(farmId)`:
  - `MinesProgress.lockFor` (ASV-562: `stepDeepestFloor`'s read-modify-write);
  - `MinesPrepChecklist.lockFor` (ASV-568: the prep list's add, remove and Reset; not the day advance: `FarmStore.advanceDay` clears the daily domains with no prep lock, see Decisions);
  - `SkullCavernProgress.lockFor` (ASV-572: the kit and luck writes).
- `test/…/testing/RoomTestDb.kt`: add the three to `processLocks(farmIds, playerIds)`, the one list S7a-ASV-525 defines, one line each, keyed by the test's farm ids as the other per-farm maps are.
- `test/…/testing/RoomTestDbTest.kt`: one held-lock case per map, in the form of S7a-ASV-535's `aHeldChecklistSourceLock_failsTheTest`.

## Out of scope

- Any change to the three lock maps themselves (their tickets own them).
- Any other sprint-7b store: the Volcano, secret-area and island toggles are one-row transactions with no lock (ASV-575, ASV-580; LANES rule 2).

**Files:** `test/…/testing/RoomTestDb.kt` (three list lines), `test/…/testing/RoomTestDbTest.kt` (three cases), `docs/sprints/BACKLOG.md` (section 15: a row per allow-list entry it adds). No main code, no golden. About 60 lines.

## Acceptance criteria

- [x] `RoomTestDbTest.aHeldMinesProgressLock_failsTheTest`: a test body that leaves `MinesProgress.lockFor(farm)` held fails at teardown naming it, and the database is closed anyway.
- [x] `RoomTestDbTest.aHeldMinesPrepLock_failsTheTest`: the same for `MinesPrepChecklist.lockFor(farm)`.
- [x] `RoomTestDbTest.aHeldSkullCavernLock_failsTheTest`: the same for `SkullCavernProgress.lockFor(farm)`.
- [x] The full suite passes with the three maps on the list. This ticket edits no test file outside **Files**: a failure is listed on S7a-ASV-525's allow-list (lock name and key) with a BACKLOG row, and only for tests of 7b tickets already merged, each named in its PR.
- [x] Each of the three cases releases its own lock in a `finally` (S7a-ASV-525).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Gate review) One small ticket after S7a-ASV-534 instead of three edits inside ASV-562, 568 and 572. | `RoomTestDb.kt` is a single-writer hotspot chained S7a-ASV-531 → 525 → 535 → 534. Three 7b tickets joining that chain would order the Cave lane behind sprint 7a's last co-op ticket; one ticket at the end keeps the lane free. |
| (Plan) Ports 0 iOS lines. | Android test infrastructure. |
| Scope corrected: `MinesPrepChecklist.lockFor` covers `addCustomItem`, `removeCustomItem` and `resetChecks` (Reset), not "its day-advance clear". | On master `farm/FarmStore.kt:160` `advanceDay` runs `resetDailyDomains(…, DailyDomains.all, …)` with no prep lock, and ASV-568's close-out names only those three writers. The check's line is unchanged by this: it reads the lock whoever takes it. |
| Each lock's line is keyed by the farm id alone (`mapLock(name, Owner::class.java, farm, Owner.lockFor(farm))`), as `CoopPlayers` / `QuestsSource` are. | All three are `internal fun lockFor(farmId: Long): Mutex` over a companion `private val locks = ConcurrentHashMap<Long, Mutex>()` (`MinesProgress.kt:123-126`, `MinesPrepChecklist.kt:170-173`, `SkullCavernProgress.kt:118-121`); a companion's private val compiles to a static field of the outer class, which `lockMaps(owner)` finds (each case asserts the lock left its map, so a miss fails it as "could not be released"). |
| The three cases share one private helper, `assertHeldCaveLockFails(name, lockFor)`, instead of three copies of the body. | Same form as `aLockLeftHeld_failsTheTestThatLeftIt` / `aHeldChecklistSourceLock_failsTheTest` (insert a farm, hold the lock, assert the named failure, the closed database and the fresh map entry, release in `finally`); one body keeps the three identical. |
| No BACKLOG row added. | The full suite passes with the three lines, so the allow-list gains no entry, and **Files** allows a section-15 row only per allow-list entry. The sprint's review follow-ups go to the Close-out for the sprint close instead. |

## Close-out

- **Done.** `RoomTestDb.processLocks` gains three per-farm lines, `MinesProgress.lockFor`, `MinesPrepChecklist.lockFor` and `SkullCavernProgress.lockFor`, each `mapLock(name, Owner::class.java, farm, Owner.lockFor(farm))` beside the other farm-keyed maps; its KDoc names them. No main code, no golden, no allow-list entry.
- **Tests added (3).** `RoomTestDbTest.aHeldMinesProgressLock_failsTheTest`, `aHeldMinesPrepLock_failsTheTest`, `aHeldSkullCavernLock_failsTheTest`, through one helper `assertHeldCaveLockFails`: a fresh rule (`knownHeldLocks = emptyList()`, 300 ms wait) whose body inserts a farm and holds `Owner.lockFor(farm)`; asserts the failure contains `` `Owner.lockFor(<farm>)` still held at teardown ``, `rule.db.isOpen` is false, and `Owner.lockFor(farm)` is now a different `Mutex` (the reflection `lockMaps(owner)` found the companion's static `locks` field and removed the entry); the held lock is released in a `finally`. `RoomTestDbTest` 23/23 green.
- **Mutations** (each applied alone by dropping one line of `processLocks`, `RoomTestDbTest` run, the file restored; 3/3 killed):

  | # | Mutation | Killed by |
  |---|---|---|
  | M1 | drop the `MinesProgress.lockFor` line | `aHeldMinesProgressLock_failsTheTest` (23 run, 1 failed) |
  | M2 | drop the `MinesPrepChecklist.lockFor` line | `aHeldMinesPrepLock_failsTheTest` (23 run, 1 failed) |
  | M3 | drop the `SkullCavernProgress.lockFor` line | `aHeldSkullCavernLock_failsTheTest` (23 run, 1 failed) |

- **Validate** on `origin/master` `aff4b364` plus this change: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL in 2m 20s; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL in 9m 52s, 428 classes, 4217 tests, 0 failures, 0 errors, 0 skipped, and no `RoomTestDb:` allow-list line in any test's output; the four Python checks print ok (`guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`).
- **Allow-list.** Empty before and after: the full suite passes with the three maps on the list, so no `KNOWN_HELD_LOCKS` entry and no BACKLOG row.
- **A19.** The merge-base diff lists `RoomTestDb.kt`, `RoomTestDbTest.kt` and this ticket file only.

### For the sprint close (7b review follow-ups, outside this ticket's BACKLOG scope)

**Files** allows a section-15 row only per allow-list entry, so these go to the sprint close for BACKLOG rows:

- `caveguide/MinesProgressTest.kt`: its two-thread race gate waits 1 s (`reads.await(1, TimeUnit.SECONDS)`, `setDone.await(1, TimeUnit.SECONDS)`); raise it to 3 s as ASV-568 and ASV-572 did (a 1 s gate let a read-above-the-lock mutation pass once under load).
- `caveguide/MinesPrepChecklist.kt:99`: `addCustomItem` trims with Kotlin `trim()` (`Char.isWhitespace`), while iOS trims Swift's whitespace set; compare the two sets and match iOS.
- Extract a shared `StardewProgressBar` into `ui/design`: three screens hand-draw the same progress bar (found in 7b reviews).
