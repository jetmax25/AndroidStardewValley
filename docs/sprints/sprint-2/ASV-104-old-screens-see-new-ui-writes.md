# ASV-104: Show new-UI farm and progress changes in the old screens without a restart

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-101, ASV-102, ASV-103 |

**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (decision D10)
**iOS reference (at `034ccf35`):** — (bridge between the old Android screens and `FarmStore`; iOS has one store, observed live)

**Files:** `app/src/main/java/com/pickledgames/stardewvalleyguide/repositories/FarmRepository.kt`, `app/src/main/java/com/pickledgames/stardewvalleyguide/farm/LegacyChecklistAdapter.kt`, `app/src/main/java/com/pickledgames/stardewvalleyguide/dagger/RepositoryModule.kt`, new `app/src/main/java/com/pickledgames/stardewvalleyguide/database/TableChanges.kt`; new test `app/src/test/java/com/pickledgames/stardewvalleyguide/repositories/FarmRepositoryRefreshTest.kt`

Source: `docs/sprints/BACKLOG.md` item 1.5. Citations are `master` at `33b07fd`.

## The bug

1. `FarmRepository` and `FarmStore` are both app singletons (`dagger/RepositoryModule.kt:31-51`) on the same tables, in one process (the debug shell and the old `MainActivity` run side by side, D11).
2. `FarmRepository.getFarms` reads the database once and caches the list for the life of the process (`repositories/FarmRepository.kt:116-121`); each farm's checklist sets are filled once by `LegacyChecklistAdapter.load` (`farm/LegacyChecklistAdapter.kt:56-66`).
3. `FarmStore` writes go straight to the database (`farm/FarmStore.kt:52-60` context and type, `78-96` progress). Nothing tells `FarmRepository`.
4. So a tick, an untick or a farm-type change made in the new shell does not show in the old Community Center, Museum, Fishing or Edit Farms screens until the process restarts. ASV-006 chose this on purpose (its "Decisions taken by agents": "Old screens see a `FarmStore` write the next time `FarmRepository` loads farms from the database (process start), not live"), and documented it at `LegacyChecklistAdapter.kt:23-25`.

**Root cause:** the old screens' cache has no invalidation; ASV-006 deferred it because a naive re-read could clobber an old-screen tick that is staged but not yet persisted.

ASV-101 removes the old screens' stale write of name and type; this ticket removes the stale read. It supersedes the ASV-006 decision above.

## Scope

- `database/TableChanges.kt`: a function returning an `Observable<Unit>` that emits when Room invalidates `Farm`, `tracker_progress` or `legacy_unmapped` (Room 2.8 `InvalidationTracker`; observer removed on dispose).
- `FarmRepository` gains two constructor parameters with defaults, so existing tests compile unchanged: `changes: Observable<Unit> = Observable.never()` and `mainScheduler: Scheduler = AndroidSchedulers.mainThread()`. `RepositoryModule` passes the real `changes` from `StardewDatabase`.
- After the first load, on each change: read every cached farm's name, type and checklists off the main thread; then on `mainScheduler`, for each farm:
  - skip it if the old screens have a change staged and not yet persisted, or if a stage happened since the read began (the persist that follows invalidates again and the next refresh picks the farm up);
  - otherwise update its three sets **in place** (the fragments and adapters hold these set instances) and, if name or type changed, replace the cached `Farm` with a copy that shares those sets;
  - if the selected farm changed in any way, emit it once on `selectedFarmSubject` (the fragments already redraw from it: `CommunityCenterFragment.kt:165-179`, same in Museum and Fishing).
- `LegacyChecklistAdapter` gets what that needs: "is anything pending for this farm", a per-farm stage counter (or similar) to detect a stage during the read, and an apply that sets both snapshots (`staged`, `persisted`) to the read state. `load` keeps its behaviour.
- The old screens' own writes cause no emission and no set replacement (the read state equals the persisted snapshot).
- Update the KDoc at `LegacyChecklistAdapter.kt:23-25` and `FarmRepository.kt:13-17`.

## Out of scope

- Farms added or deleted by the new UI (`FarmStore` has neither today; S6 farm settings).
- Refreshing an open Edit Farms list (`EditFarmsFragment` keeps its own copy, `fragments/EditFarmsFragment.kt:26, 68-74`; it re-reads when reopened, which this fixes).
- Any change to `FarmStore` or the Compose shell.

## Acceptance criteria

Tests in `repositories/FarmRepositoryRefreshTest.kt` (Robolectric, in-memory `StardewDatabase`, `FarmStore` with `Dispatchers.Unconfined`, the real `TableChanges` observable, `mainScheduler = Schedulers.trampoline()` or the Robolectric main looper idled; "within 5 s" = poll and idle the main looper until true or 5 s). Each fails on `33b07fd` (nothing refreshes).

- [ ] `aNewUiTickAndUntickShowInTheSameOldRepository`: the old repository loads farm 1 with `"Pufferfish"` checked; the test holds the `Farm` from `getSelectedFarm()`. `FarmStore` checks `QuartzMinerals`' key and unchecks the Pufferfish key. Within 5 s the **same** `Farm` instance's `museumItems` = `{QuartzMinerals}` and `fishes` is empty, and `getSelectedFarmChanges()` emitted exactly once.
- [ ] `aNewUiFarmTypeChangeShowsInTheOldScreens`: `FarmStore.updateContext(id, …farmType = Forest)`. Within 5 s `getSelectedFarm().farmType` = `Forest` and `getFarms()` lists it as `Forest`; the selected farm's sets are the same instances as before.
- [ ] `aStagedOldScreenTickIsNotClobbered`: the old screen adds `"Anchovy"` and calls `updateSelectedFarm(farm)` without subscribing (staged, not persisted); `FarmStore` checks `QuartzMinerals`. After the refresh has run, `fishes` still contains `"Anchovy"`; then `blockingGet()` the pending write; within 5 s the farm shows both, and `FarmStore.completedIds` holds both keys.
- [ ] `aChangeOnAnotherFarmRefreshesItWithoutTouchingTheSelection`: two farms, the first selected; `FarmStore` checks an item on the second. Within 5 s `getFarms()[1]` shows it; `getSelectedFarmChanges()` emitted nothing.
- [ ] `oldScreenWritesCauseNoRefreshEmission`: after the first criterion's emission, an old-screen tick through `updateSelectedFarm(...).blockingGet()` causes no further emission within 1 s (guard against a refresh loop; fails on `33b07fd` only through its setup, which needs the first emission).
- [ ] Existing `LegacyChecklistAdapterTest` (4) and `FarmStoreTest` (6) pass unchanged, and the ASV-101, ASV-102, ASV-103 tests still pass.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Refresh on Room invalidation, not on fragment `onResume`. | Covers screens that stay alive (view-pager pages) and needs no fragment test harness; own writes are filtered by comparing with the persisted snapshot. |
| Skip a farm with a pending stage instead of merging per key. | The pending persist always invalidates again, so the farm converges on the next refresh; a per-key merge adds a second write path to reason about. |
| Update sets in place and replace only the `Farm` wrapper for name/type. | Fragments and list adapters keep references to the sets; `Farm.name`/`farmType` are `val`s. |
| Supersedes ASV-006's "not live" decision. | That decision existed only to avoid clobbering staged ticks, which the skip rule now prevents. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
