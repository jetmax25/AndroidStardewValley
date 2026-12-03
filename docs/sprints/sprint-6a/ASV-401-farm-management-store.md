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
- Every write runs on `io`; the read-modify-write of `deleteFarm` (is it current? which is first?) decides inside one `@Transaction` DAO call or under a process-wide farms `Mutex`, from a fresh read (LANES rule 2).

## Out of scope

- Screens (ASV-402, ASV-403). Co-op (ASV-404/405). `FarmContext.kt`: unchanged (its weekday exists in `FarmWeekday.kt`; the year range 1…99,999 is Farm Settings' stepper range, `FarmSettingsViewModel.swift:14-16`, ASV-403).

**Files:** `…/farm/FarmStore.kt`, `…/database/FarmDao.kt`; tests `test/…/farm/FarmStoreTest.kt`, new `test/…/farm/FarmStoreFarmsTest.kt`, `test/…/repositories/FarmRepositoryFirstLoadTest.kt` (only if the DAO signature forces its anonymous `FarmDao`). About 350 lines.

## Acceptance criteria

- [ ] `FarmStoreFarmsTest` (`RoomTestDb`): `createAddsAFarmAndDoesNotSwitch`; `updateChangesNameAndTypeOnly` (date kept); `thePrimaryFarmCannotBeDeleted`; `deletingAFarmDeletesItsTrackerRows`; `deletingTheCurrentFarmMakesTheFirstCurrent`; `deletingAnotherFarmKeepsTheCurrent`; `selectingTheCurrentFarmWritesNothing`; `farmsKeepIndependentDates` (iOS `testFarmsKeepIndependentDates`).
- [ ] `twoConcurrentDeletesOfTheCurrentFarmLeaveOneCurrent` (two threads, `Dispatchers.IO`): fails without the transaction / lock (record how).
- [ ] `FarmStoreTest` and `FarmRepositoryFirstLoadTest` green; the first-farm test still makes exactly one farm on a farmless database.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Primary = lowest farm id. | README decision 7; Android has no `isPrimary` column and no schema change is wanted. |

## Close-out

(Implementer fills.)
