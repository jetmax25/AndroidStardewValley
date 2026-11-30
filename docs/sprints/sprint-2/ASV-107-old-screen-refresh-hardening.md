# ASV-107: Harden the old-screen live refresh

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-104 |

**Parity row:** none (old-app data safety, D10/D11; follow-up from the PR #60 review)

## Scope

From the ASV-104 review (PR #60, comment 7264239761):

- Adopt the reviewer's probe tests P1 and P2 (stage + persist during a read never drops a tick; a set changed but not yet staged at apply time is kept) as committed tests in `FarmRepositoryRefreshTest.kt`. Source: `/private/tmp/claude-501/-Users-michaelisasi--claude-spares-spare-HA83Va/dd9cafb2-d0e3-4bd0-b15c-32a4b4c8ae7b/scratchpad/keep/ProbeRefreshTest.kt` (adapt; do not commit it as a separate probe file).
- Fix finding 1 (`FarmRepository.kt` ~273): when a refresh skips a farm because an old-screen tick is pending and that tick then persists nothing (tick + untick before the save), schedule another refresh so the new-UI change is shown. Add a test (the reviewer's P3) that fails before the fix.
- Findings 3 and 4: confine writes to the in-memory `farms` list and emissions of `selectedFarmSubject` to one thread (main), so io code no longer mutates them concurrently. Keep public behaviour the same.

## Out of scope

- Any schema change; new-UI code.

## Acceptance criteria

- [x] P1, P2, P3 committed; P3 fails before the fix; with the version check or the unstaged-sets check removed, P1 or P2 fails (noted in Close-out).
- [x] All existing farm tests unchanged and passing.
- [ ] Validate command green; CI green. (Validate green locally; CI box ticked once the PR's `build` check is green.)

## Decisions taken by agents

| Decision | Why |
|---|---|
| Thread confinement: each writer (`updateSelectedFarm`, `updateFarm`, `deleteFarm`, `addFarm`) keeps its database work on the caller's thread and runs its cache update (and `deleteFarm`'s emission) on `mainScheduler`, or inline when the caller is already on the main thread; its `Single` succeeds after the cache update. | Callers and tests that block on the main thread (all existing repository tests, Robolectric) would deadlock on a queued main task; production callers subscribe on io, so their cache updates now run on main. |
| The cache update is scheduled with `scheduleDirect`, not `observeOn`, so it runs even when the subscriber disposed. | A screen clearing its disposables after the insert must not leave a saved farm missing from the cache (D10). |
| The first load's default "Unnamed" farm is inserted inline in `load()` (new private `insert`), not through `addFarm`. | `load()` runs under `loadLock` on any thread; waiting for main there could deadlock with a main-thread caller blocked on the same load. Before `loaded` is set nothing else sees the cache. |
| `deleteFarm` resolves its cached farm when called, not when subscribed. | Same as `updateFarm` already does; screens call it on the main thread, so the cache is read there. |
| Finding 1 fix: `apply` remembers a farm skipped while pending; after a persist of that farm, once nothing is pending, a persist that wrote nothing queues a retry. `LegacyChecklistAdapter.persist` now returns whether it wrote. | A persist that wrote invalidates the tables (refresh comes by itself), so only the write-nothing case needs a retry; avoids extra refreshes. |
| Writer database errors now go through `tryOnError` (dropped when disposed). | Data-safety note: no Rx error may reach `RxJavaPlugins`; live subscribers still get the error as before. |
| `refreshes()` KDoc corrected to "at most two more refreshes" (review nit 5). | It sits in a line this ticket rewrote; no behaviour change. |
| P5/P6 probes not committed. | Not in Scope (P1-P3 only); P6-style confinement was checked with an uncommitted probe (see Close-out). |

## Close-out

- **Tests added** (`FarmRepositoryRefreshTest`): `aTickPersistedDuringTheReadIsNeverDropped` (P1), `aTickNotYetStagedAtTheApplyIsKept` (P2), `aNewUiWriteSkippedWhileATickWasPendingShowsWhenThePersistWritesNothing` (P3). The test's main-scheduler executor gained two hooks (`beforeNextMainTask`, `afterEachMainTask`) for the interleavings; the five existing tests are unchanged.
- **Fail-without-fix / mutation runs** (`FarmRepositoryRefreshTest`, 8 tests, each variant restored after):
  - `origin/master` `FarmRepository.kt` + `LegacyChecklistAdapter.kt` (before the fix): 1 failure, P3 `Quartz shown: []`.
  - Version check removed from `LegacyChecklistAdapter.apply`: 1 failure, P1 `applies that dropped Anchovy expected:<0> but was:<1>`.
  - Unstaged-sets check removed: 1 failure, P2 `applies that dropped Anchovy expected:<0> but was:<1>`.
- **Thread confinement**, uncommitted probe (default `AndroidSchedulers.mainThread()`, Robolectric main looper): `addFarm` and `deleteFarm` subscribed on io leave the cache unchanged until the main looper runs, then update it; `addFarm`'s result and `deleteFarm`'s selected-farm emission arrive on the main looper; a refresh's emission also arrives on main. Passed (1 test, 0 failures); file deleted.
- **Farm suites**: `FarmRepositoryRefreshTest` 8, `FarmRepositoryEditFarmsTest` 5, `FarmRepositoryFirstLoadTest` 4, `FarmRepositoryTickTest` 3, `LegacyChecklistAdapterTest` 4: all pass.
- **Validate command** (JDK 21): exit 0. `BUILD SUCCESSFUL in 1m 16s`; 320 unit tests, 0 failures, 0 errors; "Reference data ok.", "missing 0", "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date".
- Not done here: review findings 5 (`TableChanges.kt` doc) and 6 (test setup notes) are outside this ticket's files.
