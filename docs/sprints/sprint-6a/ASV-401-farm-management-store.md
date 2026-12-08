# ASV-401: Create, edit, delete and switch farms in `FarmStore`, and make the first-farm insert a real suspend transaction (BACKLOG 11.1.6)

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Farms list, farm settings
**Backlog:** `docs/sprints/BACKLOG.md` 11.1.6 (deleted from the backlog by the sprint-6 plan).
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/Services.swift:8-24` (`FarmServiceProtocol`: allFarms, currentFarm, canDelete, createFarm, updateFarm, deleteFarm, switchToFarm), `Records.swift:5-17` (`FarmRecord`, `isPrimary`); `StardewValleyGuide/StardewValleyGuide/SwiftData/SDFarmService.swift:157-161` (`canDelete` = `!isPrimary`), `:164-180` (`ensureDefaultFarm`: the primary farm), `:182-196` (`createFarm`: not primary, **no switch**), `:198-205` (`updateFarm`: name and type only), `:207-219` (`deleteFarm`: deletes the farm's tracker rows; deleting the current farm makes the first farm current), `:248-252, 269-277` (`switchToFarm`, posts `.farmSwitched`); `FarmRecord+DisplayName.swift:14-19`; tests `StardewValleyGuideTests/FarmContextServiceTests.swift` (`testFarmsKeepIndependentDates`, `testEverySwitchPathPosts`, `testDefaultFarmDoesNotPostWhenAlreadyCurrent`).

**The only S6a edit of `database/FarmDao.kt`; the first of `farm/FarmStore.kt`** (ASV-405 follows, LANES).

## Scope

- `…/farm/FarmStore.kt`:
  - `suspend fun createFarm(name: String, type: FarmType): Long` — `FarmContext.NEW_FARM_DEFAULT` with `type`, stored name as typed (blank allowed: it displays "Unnamed Farm", `farm/FarmDisplayName.kt`); does **not** change the current farm (iOS `createFarm`).
  - `suspend fun updateFarm(id, name, type)` through `FarmDao.updateNameAndType` (`FarmDao.kt:64-65`); context untouched.
  - `fun canDelete(id, farms): Boolean` — false for the **primary** farm, the lowest id (README decision 7).
  - `suspend fun deleteFarm(id): Boolean` — refuses the primary farm; `FarmDao.deleteFarm` already deletes tracker and legacy rows (`:44-58`); when it was current, the first remaining farm becomes current (writes `FarmRepository.SELECTED_FARM_ID`).
  - `suspend fun selectFarm(id)` — writes the selected id; `currentFarm()` already follows it (`selectedFarmId()`, `distinctUntilChanged`). Selecting the current farm writes nothing.
  - The old screens' `FarmRepository` cache must see these writes as it sees the old Edit Farms writes (D11): reuse its insert/delete bookkeeping where `ensureFirstFarm` (ASV-333) did, or record why not.
- `…/database/FarmDao.kt` (11.1.6): `insertFirstFarmIfEmpty` (`:33-34`) calls a suspend insert, not the blocking `insertFarm` through Room's compatibility path; its KDoc (`:36-38`) states the WAL / transaction caveat. Add the queries the store needs (no schema change, no migration).
- **One atomic farm-context write (review of #204, finding 3; LANES rule 2).** Today `FarmStore.updateContext(farmId, context)` (`FarmStore.kt` about line 66) writes every context column from a value the caller holds, and `advanceDay` (about lines 81–85) reads the farm, then writes; `launchEdit` starts each edit undispatched and hops to `io` (`StardewEdits.kt` about lines 23–24), so two taps can commit out of order. Add:
  - `FarmDao`: a new **blocking** single-farm read, `@Query("SELECT * FROM Farm WHERE id = :id") abstract fun farmById(id: Long): Farm?` (non-suspend, so it runs on the transaction's own connection: `getAllFarms` is Rx and would wait for the transaction forever, `FarmDao.kt` about lines 36–38's note on `countFarms`; `observeFarms` is a Flow). Then `@Transaction open fun updateContextAtomically(farmId: Long, change: (FarmContext) -> FarmContext): FarmContext?` — reads the farm row with `farmById` inside the transaction, applies `change` to `FarmContext.of(farm)`, writes the clamped result with the existing `updateContext` query, returns it (null when the farm is gone). Same shape as `TrackerProgressDao.writeSlots` (a Room transaction: every `FarmStore` instance and every thread is serialised by Room's single writer).
  - `FarmStore.updateContext(farmId) { ctx -> newCtx }` (suspend, on `io`) over it. The old `updateContext(farmId, context)` stays as a wrapper that replaces the whole context (its callers keep compiling) and is documented as "last write wins".
  - `advanceDay` moves onto it: the daily reset, then `updateContext(farmId) { it.advancedOneDay() }` decided from the fresh row, never from the farm read before the reset.
  - Every S6 writer of the farm row uses the lambda form and decides from the `ctx` it is handed: Farm Settings (ASV-403), the co-op player count (ASV-405), and sprint 6b's import apply and co-op farmhand apply. README / LANES record it as the one farm-row write path.
- Every write runs on `io`; the read-modify-write of `deleteFarm` (is it current? which is first?) decides inside one `@Transaction` DAO call or under a process-wide farms `Mutex`, from a fresh read (LANES rule 2).

## Out of scope

- Screens (ASV-402, ASV-403). Co-op (ASV-404/405). `FarmContext.kt`: unchanged (its weekday exists in `FarmWeekday.kt`; the year range 1…99,999 is Farm Settings' stepper range, `FarmSettingsViewModel.swift:14-16`, ASV-403).

**Files:** `…/farm/FarmStore.kt`, `…/database/FarmDao.kt`; tests `test/…/farm/FarmStoreTest.kt`, new `test/…/farm/FarmStoreFarmsTest.kt`, new `test/…/farm/FarmContextWriteTest.kt`, `test/…/repositories/FarmRepositoryFirstLoadTest.kt` and `test/…/repositories/FarmRepositoryRefreshTest.kt` (their anonymous `object : FarmDao()`, about line 53 and line 382, must override the new abstract `farmById`; `FarmStoreTest.kt`'s at about line 251 too). ASV-440 edits `FarmRepositoryRefreshTest.kt` near line 378 (a comment) and runs after this ticket. About 520 lines.

## Acceptance criteria

- [x] `FarmStoreFarmsTest` (`RoomTestDb`): `createAddsAFarmAndDoesNotSwitch`; `updateChangesNameAndTypeOnly` (date kept); `thePrimaryFarmCannotBeDeleted`; `deletingAFarmDeletesItsTrackerRows`; `deletingTheCurrentFarmMakesTheFirstCurrent`; `deletingAnotherFarmKeepsTheCurrent`; `selectingTheCurrentFarmWritesNothing`; `farmsKeepIndependentDates` (iOS `testFarmsKeepIndependentDates`).
- [x] `FarmContextWriteTest` (its own in-memory database with a query callback, as `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan` (about lines 166–210): the callback holds each `farmById` read until both writers have read, so without the transaction both read day 1; two threads from a two-thread executor): `twoDayStepsOnTwoThreads_landTwoDaysLater` (each `updateContext(farmId) { it.copy(day = it.day + 1) }` from day 1 → day 3) and `aDayStepRacingAPlayerCountWrite_keepsBoth` (one thread steps the day, the other sets `playerCount = 3`: both values are stored). Each fails deterministically when the lambda is applied to a context read outside the transaction (both threads read before either writes; record which value was lost).
- [x] `FarmStoreTest`: `advanceDay` still clears the daily domains and moves one day; `advanceDayRacingADayEdit_keepsBoth` (two threads, the same query-callback gate) fails on the old read-then-write.
- [x] `twoConcurrentDeletesOfTheCurrentFarmLeaveOneCurrent` (two threads, `Dispatchers.IO`): fails without the transaction / lock (record how).
- [x] `FarmStoreTest` and `FarmRepositoryFirstLoadTest` green; the first-farm test still makes exactly one farm on a farmless database.
- [x] Validate command green.
- [x] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The farm-context write is a Room `@Transaction` in `FarmDao` (a read and a write of the one row), not a `Mutex` in `FarmStore`. | Room serialises transactions on its single writer connection, so every `FarmStore` instance (the shell's, a test's, the old app's process) is covered; a `Mutex` would cover only callers in this process that go through `FarmStore`. The old screens never write the farm context: `FarmRepository.updateFarm` (`FarmRepository.kt` about lines 194–200) writes only the name and type through `FarmDao.updateFarm` → `updateNameAndType` (`FarmDao.kt` about lines 60–67), so they cannot race the context write. |
| Primary = lowest farm id. | README decision 7; Android has no `isPrimary` column and no schema change is wanted. |
| `deleteFarm` decides and deletes in one DAO transaction, `FarmDao.deleteFarmUnlessPrimary` (fresh `farmById` and `primaryFarmId` reads, then the existing `deleteFarm`), which returns the primary id; the hand-over of `SELECTED_FARM_ID` then runs under a process-wide `Mutex` (`FarmStore.selectionLock`, a `companion object` field) that `selectFarm` takes too. | The current-farm id lives in `SharedPreferences`, which a Room transaction cannot cover. Since the primary farm can never be deleted, "the first remaining farm" is always the primary. The lock has its own test (`selectingAFarmWhileItIsDeleted_neverLeavesItSelected`) that fails without it (LANES rule 2). |
| `selectFarm` writes nothing for an id that names no farm, and treats "no choice" or a choice naming no farm as the first farm (as `currentFarm()` does). | Without the existence check a select racing a delete could store a deleted farm's id, which SQLite can hand to the next new farm (ids are `autoGenerate` without `AUTOINCREMENT`). |
| `deleteFarm` returns whether a farm was deleted; `canDelete` is also false for an id the list does not hold. | iOS `canDelete(at:)` is false out of range; the Boolean lets ASV-402 and the race test see a refused or lost delete. |
| `createFarm` inserts through the new suspend insert (`FarmDao.insertFarmSuspending`), the same one `insertFirstFarmIfEmpty` now uses (11.1.6). | One insert path for the new UI; no blocking insert on the coroutine path. |
| The old screens' `FarmRepository` cache is **not** told about farms the new store creates or deletes; its insert/delete bookkeeping is not reused. | `ensureFirstFarm` (ASV-333) never touched the cache either: the old first load reads the stored farm instead. `FarmRepository.kt` is outside this ticket's Files and frozen for the old app (D11). Renames already reach the cache through its live refresh (`tableChanges`); a created or deleted farm shows on the old screens after their next first load (process restart). Only the debug shell can create or delete farms this way until the S9 cut-over removes the old screens. |
| `advanceDayRacingADayEdit_keepsBoth` runs on its own WAL **file** database, with a second gate (the first context write waits for the daily reset), not an in-memory one. | An in-memory Room database has one connection, so the old `advanceDay`'s read outside a transaction queued behind the edit's transaction and read year 5: the old code passed. On a WAL file the read runs beside the transaction and the old code fails every time. `FarmContextWriteTest` stays in memory as the AC says: there both writers read outside any transaction when `@Transaction` is removed. |

## Close-out

**Files:** `…/database/FarmDao.kt` (`insertRowSuspending` / `insertFarmSuspending`; `insertFirstFarmIfEmpty` on the suspend insert, KDoc with the WAL / transaction caveat; blocking `farmById`, `primaryFarmId`; `@Transaction updateContextAtomically`, `@Transaction deleteFarmUnlessPrimary`), `…/farm/FarmStore.kt` (`createFarm`, `updateFarm`, `canDelete`, `deleteFarm`, `selectFarm`, `updateContext(farmId) { ctx -> … }`, the old `updateContext(farmId, context)` as a last-write-wins wrapper over it, `advanceDay` on it after the reset, the process-wide `selectionLock`); tests: new `FarmStoreFarmsTest` (10), new `FarmContextWriteTest` (2), `FarmStoreTest` (+2, its fake `FarmDao` overrides), `FarmRepositoryFirstLoadTest` and `FarmRepositoryRefreshTest` (fake `FarmDao` overrides only). No schema change, no migration; no out-of-ticket edit.

**Race proofs** (each run against a mutated file, then restored with `git checkout`):
- `@Transaction` removed from `FarmDao.updateContextAtomically` and `deleteFarmUnlessPrimary` (the lambda then runs on a context read outside any transaction): `twoDayStepsOnTwoThreads_landTwoDaysLater` failed (day 2, one step lost); `aDayStepRacingAPlayerCountWrite_keepsBoth` failed (`playerCount` 1: the player-count write was lost, the day step's write of the day-1 context landed last); `advanceDayRacingADayEdit_keepsBoth` failed (day 1: the day step was lost); `twoConcurrentDeletesOfTheCurrentFarmLeaveOneCurrent` failed (`[true, true]`: both calls read the farm and both reported a deletion).
- The old `advanceDay` restored (the farm read before the reset, then `updateContext(farmId, read.advancedOneDay())`): `advanceDayRacingADayEdit_keepsBoth` failed (year 1: the date edit was overwritten).
- `selectionLock.withLock` replaced by `run` in `deleteFarm` and `selectFarm`: `selectingAFarmWhileItIsDeleted_neverLeavesItSelected` failed (selected id 2, the deleted farm).
- With the fix, `FarmStoreTest`, `FarmStoreFarmsTest` and `FarmContextWriteTest` pass three times in a row with `--rerun`. Every raced store runs on `Dispatchers.IO` or a two-thread executor over a database the test opens itself; none uses `RoomTestDb.io`.

**First farm:** `FarmStoreTest`'s ASV-333 cases (`ensureFirstFarm_onAnEmptyDatabase_makesOneUnnamedFarmAndSelectsIt`, `twoFirstFarmInsertsAtOnce_makeOneFarm`, `ensureFirstFarmAndTheOldFirstLoadAtOnce_leaveOneFarm`) and `FarmRepositoryFirstLoadTest` (5) green on the suspend insert.
