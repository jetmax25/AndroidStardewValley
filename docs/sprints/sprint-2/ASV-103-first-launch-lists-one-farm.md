# ASV-103: List the default farm once on a fresh install

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (decision D10)
**iOS reference (at `034ccf35`):** — (bug in the old Android farm list; iOS creates one default farm, `FarmContext.newFarmDefault`)

**Files:** `app/src/main/java/com/pickledgames/stardewvalleyguide/repositories/FarmRepository.kt`; new test `app/src/test/java/com/pickledgames/stardewvalleyguide/repositories/FarmRepositoryFirstLoadTest.kt`

Source: `docs/sprints/BACKLOG.md` item 1.4. Citations are `master` at `33b07fd`.

## The bug

Two causes, both in `FarmRepository.getFarms` (`repositories/FarmRepository.kt:116-141`).

**Cause 1, every fresh install (certain).**

1. The database has no farm, so line 124 calls `addFarm(Farm("Unnamed", Standard))`.
2. `addFarm` already appends the saved farm to the cached `farms` list (line 109).
3. Line 126 then returns `farms + listOf(farmWithId)`: the same farm twice.
4. `EditFarmsFragment.setup` copies that list (`fragments/EditFarmsFragment.kt:68-74`) and shows two "Unnamed" rows. The cache itself holds one farm, so later calls return one.
5. Worse: the screen's "last farm" guard (`EditFarmsFragment.kt:112`) sees two rows, so the player can delete the second one. `FarmRepository.deleteFarm(farm, 1)` deletes the only database row (line 92), then `farms.removeAt(1)` on a one-farm cache throws `IndexOutOfBoundsException` (line 94); the `Completable` errors into `.subscribe()` with no error handler (`EditFarmsFragment.kt:117-120`; no `RxJavaPlugins` handler in the app), which crashes the app. The farm is gone.

**Cause 2, a race on first load (possible).**

1. The checklists tab is a view pager (`adapters/ChecklistsAdapter.kt:13-15`), so Community Center and Fishing are created together; each calls `getSelectedFarm()` → `getFarms()` on `Schedulers.io()` (`CommunityCenterFragment.kt:142-147`, `FishingFragment.kt:200-201`).
2. `getFarms` checks `farms.isNotEmpty()` (line 117) and fills the plain `MutableList` (line 121) with no lock. Two io threads can both see an empty cache and an empty database and both call `addFarm`: two real "Unnamed" rows, and a cache that holds both or interleaves.

**Root cause:** the first load returns its list with the new farm added twice, and the first load is not single-flight.

## Scope

- `getFarms()` returns the cached list itself after the first load (no `farms + listOf(...)`).
- The first load runs once per repository: concurrent first callers share one load (for example a `Single` cached until it succeeds, or a lock around the load); a failed load may be retried by the next caller. Later calls return the cache without touching the database, as today.
- The default farm is inserted only when the database read on that single load returns no farm.

## Out of scope

- Selection rules (ASV-102) and refreshing the cache from the database (ASV-104).
- Hardening `EditFarmsFragment`'s delete against a repository error (with one row listed, the guard at line 112 holds).

## Acceptance criteria

Tests in `repositories/FarmRepositoryFirstLoadTest.kt` (Robolectric, in-memory `StardewDatabase`, set up like `farm/LegacyChecklistAdapterTest.kt:27-37`). Each fails on `33b07fd`.

- [x] `aFreshInstallListsOneUnnamedFarm`: on an empty database, `getFarms().blockingGet()` has exactly one farm named `"Unnamed"`, and `farmDao.getAllFarms().blockingGet()` has one row with the same id.
- [x] `concurrentFirstLoadsInsertOneFarm`: the repository is built on a `FarmDao` wrapper (an anonymous subclass of `FarmDao` delegating to the Room DAO) whose `getAllFarms()` waits up to 1 s for a second caller to arrive before reading. Two threads call `getFarms().blockingGet()` at once. Both get the same single farm, and the database holds one row. (Before the fix both threads read an empty table and insert; after it the second caller never reaches `getAllFarms`, so the wait times out after 1 s.)
- [x] Existing `LegacyChecklistAdapterTest` (4) and `FarmStoreTest` (6) pass unchanged.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fix both causes in one ticket. | Same method, same symptom; the duplicate-list fix alone leaves the race that inserts two rows. |
| The race test uses a waiting DAO wrapper, not repeated random runs. | Deterministic: before the fix both threads are guaranteed to pass the empty check. |
| Single-flight by a lock (`synchronized(loadLock)`) around the load inside `Single.create` (try / `emitter.tryOnError`), not a cached `Single`. | The load runs on the subscriber's thread as before (callers already `subscribeOn(io)`); a thrown error leaves the cache empty, so the next caller retries with no reset logic. |
| The lock-free fast path checks a `@Volatile loaded` flag as well as `farms.isNotEmpty()`. | The flag is written after the list is filled, so a reader on another thread never sees a half-filled cache. An emptied cache still reloads from the database, as before. |
| The wrapper DAO overrides the open methods (`insertFarm`, `deleteFarm`, `updateFarm`) and stubs the protected abstract ones with `error(...)`. | A subclass cannot call the Room DAO's protected methods; the stubs are never reached because the open methods delegate. |

## Close-out

**Fix** (`repositories/FarmRepository.kt`): `getFarms()` now returns the cache itself after the first load (no `farms + listOf(...)`; `addFarm` already appends to the cache). The first load runs in `Single.fromCallable { synchronized(loadLock) { if (farms.isEmpty()) load(); farms } }`, so a second concurrent caller waits and then finds the cache filled without reading the database. The default farm is inserted only when that load reads no farm. The selection sync that ran in `doOnSuccess` runs at the end of `load()`, unchanged.

**Tests added:** `repositories/FarmRepositoryFirstLoadTest.kt` (2 tests).

**Fail before the fix** (test file alone on `origin/master` `9a9809c`, `./gradlew testDebugUnitTest --tests '*FarmRepositoryFirstLoadTest'`): `2 tests completed, 2 failed`:
- `aFreshInstallListsOneUnnamedFarm`: `expected:<[Unnamed]> but was:<[Unnamed, Unnamed]>`
- `concurrentFirstLoadsInsertOneFarm`: `expected:<1> but was:<3>` (two rows inserted; the shared cache held both plus the duplicate)

**After the fix**, validate command (`.claude/sprint-config.json`), exit 0:
```
BUILD SUCCESSFUL in 1m 5s
63 actionable tasks: 35 executed, 28 up-to-date
Reference data ok. 830 image names checked, 0 use the placeholder.
placeholders 0
missing 0
guidedata check ok: 79 files match MANIFEST.json
v4 id map and seed databases up to date
```
Test results: `FarmRepositoryFirstLoadTest` 2/2, `LegacyChecklistAdapterTest` 4/4, `FarmStoreTest` 6/6 (unchanged); all unit tests 150, 0 failures, 0 errors.

**Review round 1** (REQUEST CHANGES, one blocking finding): with `Single.fromCallable`, a caller that disposed mid-load interrupted the io thread; `blockingGet` threw and the error went to `RxJavaPlugins.onError` as an `UndeliverableException`, which crashes the app. The load now runs in `Single.create` with try / `emitter.tryOnError`, so an error after disposal is dropped. Tests added: `disposingMidLoadRaisesNoUndeliverableErrorAndARetryListsOneFarm` (from the reviewer's probe) and `aFailedFirstLoadIsRetriedByTheNextCaller`. Against the pre-fix repository the dispose test fails (`expected:<[]> but was:<[io.reactivex.exceptions.UndeliverableException: ...]>`; 4 tests, 1 failed). After the fix the validate command exits 0 (`BUILD SUCCESSFUL in 1m 8s`, all four checks ok); `FarmRepositoryFirstLoadTest` 4/4, `LegacyChecklistAdapterTest` 4/4, `FarmStoreTest` 6/6; all unit tests 152, 0 failures.

**Left:** nothing in scope. Thread safety of the cache's later writes (`addFarm`, `deleteFarm`, `updateFarm` from different threads) is unchanged; ASV-104 owns cache refresh.
