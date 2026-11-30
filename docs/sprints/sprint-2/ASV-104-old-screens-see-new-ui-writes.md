# ASV-104: Show new-UI farm and progress changes in the old screens without a restart

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-101, ASV-102, ASV-103 |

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

- [x] `aNewUiTickAndUntickShowInTheSameOldRepository`: the old repository loads farm 1 with `"Pufferfish"` checked; the test holds the `Farm` from `getSelectedFarm()`. `FarmStore` checks `QuartzMinerals`' key and unchecks the Pufferfish key. Within 5 s the **same** `Farm` instance's `museumItems` = `{QuartzMinerals}` and `fishes` is empty, and `getSelectedFarmChanges()` emitted exactly once.
- [x] `aNewUiFarmTypeChangeShowsInTheOldScreens`: `FarmStore.updateContext(id, …farmType = Forest)`. Within 5 s `getSelectedFarm().farmType` = `Forest` and `getFarms()` lists it as `Forest`; the selected farm's sets are the same instances as before.
- [x] `aStagedOldScreenTickIsNotClobbered`: the old screen adds `"Anchovy"` and calls `updateSelectedFarm(farm)` without subscribing (staged, not persisted); `FarmStore` checks `QuartzMinerals`. After the refresh has run, `fishes` still contains `"Anchovy"`; then `blockingGet()` the pending write; within 5 s the farm shows both, and `FarmStore.completedIds` holds both keys.
- [x] `aChangeOnAnotherFarmRefreshesItWithoutTouchingTheSelection`: two farms, the first selected; `FarmStore` checks an item on the second. Within 5 s `getFarms()[1]` shows it; `getSelectedFarmChanges()` emitted nothing.
- [x] `oldScreenWritesCauseNoRefreshEmission`: after the first criterion's emission, an old-screen tick through `updateSelectedFarm(...).blockingGet()` causes no further emission within 1 s (guard against a refresh loop; fails on `33b07fd` only through its setup, which needs the first emission).
- [x] Existing `LegacyChecklistAdapterTest` (4) and `FarmStoreTest` (6) pass unchanged, and the ASV-101, ASV-102, ASV-103 tests still pass.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Refresh on Room invalidation, not on fragment `onResume`. | Covers screens that stay alive (view-pager pages) and needs no fragment test harness; own writes are filtered by comparing with the persisted snapshot. |
| Skip a farm with a pending stage instead of merging per key. | The pending persist always invalidates again, so the farm converges on the next refresh; a per-key merge adds a second write path to reason about. |
| Update sets in place and replace only the `Farm` wrapper for name/type. | Fragments and list adapters keep references to the sets; `Farm.name`/`farmType` are `val`s. |
| Supersedes ASV-006's "not live" decision. | That decision existed only to avoid clobbering staged ticks, which the skip rule now prevents. |
| ASV-104 implementer: a per-farm version counter in `LegacyChecklistAdapter` (bumped by a stage that changes the staged state, a persist that writes, a load and an apply), taken under the adapter lock before the read; `apply` skips when it moved, when a stage is pending, or when the farm's sets differ from the staged state (a change not yet staged). | One check covers "staged during the read" and "persisted during the read" (a persist mid-read could otherwise let a read from before it overwrite the farm). The unstaged-sets check never lets a refresh undo a tick an old screen made but has not staged. |
| ASV-104 implementer: a farm skipped because its version moved, with nothing pending at apply time, asks for one more refresh. | A stage that persists nothing (no row changed) triggers no invalidation, so the skipped new-UI change would otherwise wait for the next unrelated write. Bounded: it repeats only while the old screens keep staging during reads. |
| ASV-104 implementer: refreshes run one at a time; changes that arrive meanwhile collapse into one more refresh (`BackpressureStrategy.LATEST`). | Each refresh reads the whole state when it starts, so the latest pending change covers the earlier ones; no change is lost and no farm is refreshed twice concurrently. |
| ASV-104 implementer: the read lists farms from the database (`getAllFarms`) and only farms the adapter tracks; the cached list is touched only in the apply step on `mainScheduler`. | Reading `farms` off the main thread could race an add or delete there. |
| ASV-104 implementer: the test makes `FarmStore`'s check and uncheck in one Room transaction for the "emitted exactly once" criteria. | Two separate commits may be refreshed separately (two correct emissions); one transaction makes the count deterministic. |
| ASV-104 implementer: `FarmStore.advanceDay` needs no extra code: it writes the `Farm` row and `tracker_progress`, both observed, so its reset of daily checklist keys reaches the old screens like any other write. The old screens show no date, so the cached `Farm`'s context fields are not refreshed. | Scope is name, type and checklists. |
| ASV-104 implementer: a v4 id kept only as an old spelling (pre 3->4) in an old screen's set reads back as its current id, so the first refresh after a new-UI write on that farm may replace that spelling in the set. | Same key, same completion; only the displayed id spelling settles to what a restart already showed. |

## Close-out

- New `database/TableChanges.kt`: `RoomDatabase.tableChanges()` (Room `InvalidationTracker` observer on `Farm`, `tracker_progress`, `legacy_unmapped`; removed on dispose).
- `FarmRepository(changes, mainScheduler)` with defaults `Observable.never()` / `AndroidSchedulers.mainThread()`; the refresh subscribes once, at the end of the first successful load. Read errors use `tryOnError` and are dropped (`onErrorComplete`), so nothing reaches `RxJavaPlugins` (the test installs an `RxJavaPlugins` error handler and asserts it saw nothing, including after closing the database).
- `LegacyChecklistAdapter`: `version`, `isPending`, `apply` (+ `Refresh` result); `load`, `stage`, `persist` behave as before apart from bumping the version. KDoc updated in both files (ASV-006's "not live" sentence removed).
- `RepositoryModule` passes `stardewDatabase.tableChanges()`.
- Test `repositories/FarmRepositoryRefreshTest.kt` (5 tests): 5/5 pass. With the refresh disabled (`load()` not subscribing, the "nothing refreshes" state of `33b07fd`), 5/5 fail: `selected farm type`, `second farm shows it`, `a refresh ran`, `museum items: []`, `first emission`. With `apply`'s pending and unstaged-sets checks removed, `aStagedOldScreenTickIsNotClobbered` fails (`Anchovy kept: []`).
- `mainScheduler` in the test is a counting direct executor, so "after the refresh has run" is observed (one task per refresh) instead of a fixed sleep.
- Validate command: exit 0; Gradle `assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug` passed (168 unit tests, 0 failures, incl. `LegacyChecklistAdapterTest` 4, `FarmStoreTest` 6, `FarmRepositoryTickTest` 3, `FarmRepositoryEditFarmsTest` 5, `FarmRepositoryFirstLoadTest` 4, `FarmRepositoryRefreshTest` 5); scripts: "Reference data ok.", "placeholders 0", "missing 0", "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date".

