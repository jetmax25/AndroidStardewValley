# ASV-401: Create, edit, delete and switch farms in `FarmStore`, and make the first-farm insert a real suspend transaction (BACKLOG 11.1.6)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] `FarmStoreFarmsTest` (`RoomTestDb`): `createAddsAFarmAndDoesNotSwitch`; `updateChangesNameAndTypeOnly` (date kept); `thePrimaryFarmCannotBeDeleted`; `deletingAFarmDeletesItsTrackerRows`; `deletingTheCurrentFarmMakesTheFirstCurrent`; `deletingAnotherFarmKeepsTheCurrent`; `selectingTheCurrentFarmWritesNothing`; `farmsKeepIndependentDates` (iOS `testFarmsKeepIndependentDates`).
- [ ] `FarmContextWriteTest` (its own in-memory database with a query callback, as `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan` (about lines 166–210): the callback holds each `farmById` read until both writers have read, so without the transaction both read day 1; two threads from a two-thread executor): `twoDayStepsOnTwoThreads_landTwoDaysLater` (each `updateContext(farmId) { it.copy(day = it.day + 1) }` from day 1 → day 3) and `aDayStepRacingAPlayerCountWrite_keepsBoth` (one thread steps the day, the other sets `playerCount = 3`: both values are stored). Each fails deterministically when the lambda is applied to a context read outside the transaction (both threads read before either writes; record which value was lost).
- [ ] `FarmStoreTest`: `advanceDay` still clears the daily domains and moves one day; `advanceDayRacingADayEdit_keepsBoth` (two threads, the same query-callback gate) fails on the old read-then-write.
- [ ] `twoConcurrentDeletesOfTheCurrentFarmLeaveOneCurrent` (two threads, `Dispatchers.IO`): fails without the transaction / lock (record how).
- [ ] `FarmStoreTest` and `FarmRepositoryFirstLoadTest` green; the first-farm test still makes exactly one farm on a farmless database.
- [ ] Validate command green.
- [ ] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The farm-context write is a Room `@Transaction` in `FarmDao` (a read and a write of the one row), not a `Mutex` in `FarmStore`. | Room serialises transactions on its single writer connection, so every `FarmStore` instance (the shell's, a test's, the old app's process) is covered; a `Mutex` would cover only callers in this process that go through `FarmStore`. The old screens never write the farm context: `FarmRepository.updateFarm` (`FarmRepository.kt` about lines 194–200) writes only the name and type through `FarmDao.updateFarm` → `updateNameAndType` (`FarmDao.kt` about lines 60–67), so they cannot race the context write. |
| Primary = lowest farm id. | README decision 7; Android has no `isPrimary` column and no schema change is wanted. |

## Close-out

(Implementer fills.)
