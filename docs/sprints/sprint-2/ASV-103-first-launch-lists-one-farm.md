# ASV-103: List the default farm once on a fresh install

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] `aFreshInstallListsOneUnnamedFarm`: on an empty database, `getFarms().blockingGet()` has exactly one farm named `"Unnamed"`, and `farmDao.getAllFarms().blockingGet()` has one row with the same id.
- [ ] `concurrentFirstLoadsInsertOneFarm`: the repository is built on a `FarmDao` wrapper (an anonymous subclass of `FarmDao` delegating to the Room DAO) whose `getAllFarms()` waits up to 1 s for a second caller to arrive before reading. Two threads call `getFarms().blockingGet()` at once. Both get the same single farm, and the database holds one row. (Before the fix both threads read an empty table and insert; after it the second caller never reaches `getAllFarms`, so the wait times out after 1 s.)
- [ ] Existing `LegacyChecklistAdapterTest` (4) and `FarmStoreTest` (6) pass unchanged.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Fix both causes in one ticket. | Same method, same symptom; the duplicate-list fix alone leaves the race that inserts two rows. |
| The race test uses a waiting DAO wrapper, not repeated random runs. | Deterministic: before the fix both threads are guaranteed to pass the empty check. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
