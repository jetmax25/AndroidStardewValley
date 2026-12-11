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

- `FarmRepository` itself: no production code iterates the cache off the main thread, so it did not cause this flake. Its one latent race, `getSelectedFarm()`'s indexed lookup on io (criteria 2), is recorded as BACKLOG 15.4 and left for S8. Any other test class.

**Files:** `app/src/test/java/com/pickledgames/stardewvalleyguide/repositories/FarmRepositoryRefreshTest.kt`, `docs/parity/PROCESS.md` ("Known CI flakes" only), `docs/sprints/BACKLOG.md` (new row 15.4 only; out-of-ticket edit, review of #330), this ticket.

## Acceptance criteria

- [x] Root cause named from the stack: lines 954 and 969 are past the file's 832 lines, so they are inlined code, Kotlin's `Iterable.map` in `repo.getFarms().blockingGet().map { it.id }` inside `assertEventually` (`:387` and `:582` of the old file). `FarmRepository.getFarms()` returns the live cache list (`Single.just(farms)`); the test's main scheduler (`Schedulers.from(Executor { task.run() })`) runs each refresh's `apply` on the refresh's io thread, which appends or removes a farm (`apply` / `removeDeleted`) while the test thread is mid-`map`.
- [x] Production checked: no production code iterates the cache off the main thread. Every apply runs on `AndroidSchedulers.mainThread()`, and `EditFarmsFragment.setup` copies the list after `observeOn(AndroidSchedulers.mainThread())`. So the CME exists only because the test's "main" scheduler is not one thread. There is one latent race in production, a different one (review of #330). `getSelectedFarm()`'s indexed lookup (`FarmRepository.kt:183-200`) runs on io in `CommunityCenterFragment`, `FishingFragment` and `MuseumFragment` (`Single.zip(…).subscribeOn(Schedulers.io())`). It reads the live list and `selectedFarmIndex` while a refresh changes them on main, which can cause a rare `IndexOutOfBoundsException` or the wrong farm. Today it is reachable from the debug `ShellActivity` only. It is recorded as BACKLOG 15.4, together with `getFarms()` handing out the live mutable list.
- [x] The test makes the race impossible. Every main-scheduler task holds one lock (`mainLock`), and every `eventually` condition and `assertEventually` message (now a lambda, built after the wait) is read under it (`onMain`). Every read of the cache goes through `cachedFarms()`, a copy taken under it. No sleep or retry was added.
- [x] `aReadOnMain_neverOverlapsARefreshsApply` pins the harness. It passes with the lock. With the executor's `synchronized(mainLock)` removed it fails (`ConcurrentModificationException at FarmRepositoryRefreshTest.kt:876`, recorded below).
- [x] Deterministic reproduction on the old harness, a gated two-thread test (recorded below): fails with `ConcurrentModificationException`; on the new harness the same apply waits until the read ends.
- [x] The class passes 30 runs in a row with `--rerun` (command and result below).
- [x] `docs/parity/PROCESS.md` "Known CI flakes" records the signature and the fix.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fix the test, not `FarmRepository`; record the production race as BACKLOG 15.4. | No production code iterates the cache off the main thread, so the flake is the harness's. `getSelectedFarm()`'s indexed lookup on io is a separate latent race with a different symptom (criteria 2). Fixing it changes the old screens' threading and needs its own two-thread test, so it goes to S8 as BACKLOG 15.4 (an out-of-ticket edit of `BACKLOG.md`, asked for by the review of #330). |
| A lock that stands for the main thread, rather than a real single-thread executor for `main`. | Several hooks (`beforeNextMainTask` calling `updateSelectedFarm(…).blockingGet()` / `addFarm(…).blockingGet()`) schedule a main task from inside a main task and block on it; with one real thread that deadlocks, while a re-entrant monitor runs it at once, as the app's `finishOnMain` does on the main thread. The lock also serialises two main tasks scheduled from two io threads (an `addFarm` cache update and a refresh apply), which the old harness let overlap. |
| All 42 `repo.getFarms().blockingGet()` reads and the two `repoUnderTest` reads go through `cachedFarms()`; the checklist-set reads (`farm.fishes`, `farm.museumItems`) are guarded inside `eventually` only. | The cache list is what CI hit. The sets are changed in place by an apply too, but outside `eventually` every set read follows `settle()` (no main task for 300 ms after the writes), the assumption the class's other assertions already rest on; inside `eventually`, where applies are expected, the whole condition is read under the lock. |
| Keep the inside-lock probe as a permanent harness test (`aReadOnMain_neverOverlapsARefreshsApply`, 200 ms latch wait). | Review of #330 (N4): removing the executor's lock must fail a test, not only the 30-run loop. 200 ms is enough: without the lock the apply lands inside the read, and the test fails with a CME. |
| `assertEventually`'s message is a lambda built under `onMain` only on failure. | Review of #330 (N2): the old string messages were built before the wait, outside the lock, so they showed the state before the wait. |

## Close-out

**Root cause.** `FarmRepositoryRefreshTest`'s main scheduler ran each task on the thread that scheduled it, so a refresh's `apply` changed `FarmRepository.farms` on an io thread while the test thread iterated the same list (`getFarms()` hands out the live list) with `.map { it.id }` inside `assertEventually`. Kotlin reports inlined `map` at virtual line numbers past the end of the file (954, 969).

**Fix.** `mainLock`: each main-scheduler task runs under it; `onMain { }` reads under it; `eventually` reads its condition with `onMain`; `cachedFarms()` returns a copy of the cache taken with `onMain`. The test thread now never sees the cache mid-apply, as the app's main thread never does.

**Evidence.**

- Old harness, gated reproduction (a temporary test, not committed): farms A and B loaded; `beforeNextMainTask` waits on a latch; `store.createFarm("New")`; the test thread takes `repo.getFarms().blockingGet().iterator()`, calls `next()`, opens the latch, waits for `afterEachMainTask` (the apply appended "New"), calls `next()` again → `FarmRepositoryRefreshTest > asv550Repro FAILED java.util.ConcurrentModificationException at FarmRepositoryRefreshTest.kt:850` (`./gradlew testDebugUnitTest --tests '*.FarmRepositoryRefreshTest.asv550Repro'`, 1 of 1 runs).
- New harness, the same read inside `onMain { }` with `store.createFarm("New")` issued mid-read: no apply for 2 s while the read holds the lock (`assertFalse(applied.await(2, SECONDS))` passed), the second `next()` succeeds, and the apply runs 0 ms after the read ends; the cache then lists A, B, New. The whole class (22 tests plus the probe) passed in the same run.
- 30 runs: `./gradlew testDebugUnitTest --rerun --tests '*.FarmRepositoryRefreshTest'` 30 times in a row, a fresh Gradle and test JVM each: 30 of 30 green (22 tests each, 0 failures; load average 3.6 to 13.1 on the 10-core Mac, other sessions' builds running; no load generator).
- Review round (#330): the class passes 10 of 10 `--rerun` runs (23 tests each, with the harness test): 10 of 10 green (load average 3.0 to 5.8). Mutation: with the executor's `synchronized(mainLock)` replaced by `run`, `aReadOnMain_neverOverlapsARefreshsApply` fails with `java.util.ConcurrentModificationException at FarmRepositoryRefreshTest.kt:876`.
- Validate: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (3803 unit tests, 0 failures); `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check` all exit 0.
