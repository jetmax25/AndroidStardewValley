# ASV-550: Fix the FarmRepositoryRefreshTest ConcurrentModificationException flake

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** — (CI flake: tests only)
**iOS reference (at `034ccf35`):** none (an Android test harness bug).

## Scope

- CI (Linux) failed twice in `test/…/repositories/FarmRepositoryRefreshTest.kt`, a class ASV-532 (#301, "tell the old screens about new and deleted farms") grew:
  - PR #324, run 48648915784: `aFarmCreatedThroughFarmStore_appearsInTheOldScreensFarms` → `java.util.ConcurrentModificationException at FarmRepositoryRefreshTest.kt:954`.
  - PR #325, run 48673114345: `aNewUiDeleteAboveTheSelection_keepsTheSameFarmSelected` → `java.util.ConcurrentModificationException at FarmRepositoryRefreshTest.kt:969`.
- Find which collection is iterated while another thread changes it; fix it where the race is (production code with a gated two-thread test, or the test so the race cannot occur), without sleeps or retries.
- Record the fix in `docs/parity/PROCESS.md` "Known CI flakes" (the flake history ASV-530 kept).

## Out of scope

- `FarmRepository` itself: its contract (class KDoc, "Threads (ASV-107)") is that after the first load the cache is written, and iterated by the screens, only on the main thread; it holds in the app (below). Any other test class.

**Files:** `app/src/test/java/com/pickledgames/stardewvalleyguide/repositories/FarmRepositoryRefreshTest.kt`, `docs/parity/PROCESS.md` ("Known CI flakes" only), this ticket.

## Acceptance criteria

- [x] Root cause named from the stack: lines 954 and 969 are past the file's 832 lines, so they are inlined code, Kotlin's `Iterable.map` in `repo.getFarms().blockingGet().map { it.id }` inside `assertEventually` (`:387` and `:582` of the old file). `FarmRepository.getFarms()` returns the live cache list (`Single.just(farms)`); the test's main scheduler (`Schedulers.from(Executor { task.run() })`) runs each refresh's `apply` on the refresh's io thread, which appends or removes a farm (`apply` / `removeDeleted`) while the test thread is mid-`map`.
- [x] Production checked, not racy: the only screen caller, `EditFarmsFragment.setup`, copies the list after `observeOn(AndroidSchedulers.mainThread())`; `getSelectedFarm` and `toggleSelectedFarm` index the list (clamped), never iterate it; every apply runs on `AndroidSchedulers.mainThread()`. The race exists only because the test's "main" scheduler is not one thread.
- [x] The test makes the race impossible: every main-scheduler task holds one lock (`mainLock`), every `eventually` condition is read under it (`onMain`), and every read of the cache goes through `cachedFarms()`, a copy taken under it; no sleep or retry added.
- [x] Deterministic reproduction on the old harness, a gated two-thread test (recorded below): fails with `ConcurrentModificationException`; on the new harness the same apply waits until the read ends.
- [x] The class passes 30 runs in a row with `--rerun` (command and result below).
- [x] `docs/parity/PROCESS.md` "Known CI flakes" records the signature and the fix.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fix the test, not `FarmRepository`. | The repository's documented contract is main-thread confinement, and the app keeps it (criteria 2). Making the cache a `CopyOnWriteArrayList` or returning copies would change production for a harness that runs "main" tasks on io threads. |
| A lock that stands for the main thread, rather than a real single-thread executor for `main`. | Several hooks (`beforeNextMainTask` calling `updateSelectedFarm(…).blockingGet()` / `addFarm(…).blockingGet()`) schedule a main task from inside a main task and block on it; with one real thread that deadlocks, while a re-entrant monitor runs it at once, as the app's `finishOnMain` does on the main thread. The lock also serialises two main tasks scheduled from two io threads (an `addFarm` cache update and a refresh apply), which the old harness let overlap. |
| All 42 `repo.getFarms().blockingGet()` reads and the two `repoUnderTest` reads go through `cachedFarms()`; the checklist-set reads (`farm.fishes`, `farm.museumItems`) are guarded inside `eventually` only. | The cache list is what CI hit. The sets are changed in place by an apply too, but outside `eventually` every set read follows `settle()` (no main task for 300 ms after the writes), the assumption the class's other assertions already rest on; inside `eventually`, where applies are expected, the whole condition is read under the lock. |
| No permanent test of the harness lock. | The race is in the test, not production code; the gated reproduction is recorded here and the 30-run loop shows the class stable. |

## Close-out

**Root cause.** `FarmRepositoryRefreshTest`'s main scheduler ran each task on the thread that scheduled it, so a refresh's `apply` changed `FarmRepository.farms` on an io thread while the test thread iterated the same list (`getFarms()` hands out the live list) with `.map { it.id }` inside `assertEventually`. Kotlin reports inlined `map` at virtual line numbers past the end of the file (954, 969).

**Fix.** `mainLock`: each main-scheduler task runs under it; `onMain { }` reads under it; `eventually` reads its condition with `onMain`; `cachedFarms()` returns a copy of the cache taken with `onMain`. The test thread now never sees the cache mid-apply, as the app's main thread never does.

**Evidence.**

- Old harness, gated reproduction (a temporary test, not committed): farms A and B loaded; `beforeNextMainTask` waits on a latch; `store.createFarm("New")`; the test thread takes `repo.getFarms().blockingGet().iterator()`, calls `next()`, opens the latch, waits for `afterEachMainTask` (the apply appended "New"), calls `next()` again → `FarmRepositoryRefreshTest > asv550Repro FAILED java.util.ConcurrentModificationException at FarmRepositoryRefreshTest.kt:850` (`./gradlew testDebugUnitTest --tests '*.FarmRepositoryRefreshTest.asv550Repro'`, 1 of 1 runs).
- New harness, the same read inside `onMain { }` with `store.createFarm("New")` issued mid-read: no apply for 2 s while the read holds the lock (`assertFalse(applied.await(2, SECONDS))` passed), the second `next()` succeeds, and the apply runs 0 ms after the read ends; the cache then lists A, B, New. The whole class (22 tests plus the probe) passed in the same run.
- 30 runs: `./gradlew testDebugUnitTest --rerun --tests '*.FarmRepositoryRefreshTest'` 30 times in a row, a fresh Gradle and test JVM each: 30 of 30 green (22 tests each, 0 failures; load average 3.6 to 13.1 on the 10-core Mac, other sessions' builds running; no load generator).
- Validate: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (3803 unit tests, 0 failures); `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check` all exit 0.
