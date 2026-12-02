# ASV-333: Create the first farm when the new shell opens on a farmless database

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-300 (`ShellActivityTest.kt`, file order) |

**Backlog:** `docs/sprints/BACKLOG.md` 9.1.6 and 10.1.7 (Friendship and Heart Events empty with no farm), both deleted from the backlog by the sprint-5 plan.
**Parity row:** `docs/parity/MATRIX.md` → Farm model, per-farm trackers, migration (ticked; a new-shell gap found by the S4 exit demo)
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/AppLaunchCoordinator.swift:87` (launch calls `ensureDefaultFarm()`), `StardewValleyGuide/StardewValleyGuide/SwiftData/SDFarmService.swift:164-178` (`ensureDefaultFarm`: when there is no farm, insert "Unnamed", standard type, primary, and make it current).

## Scope

The old app makes its first farm in `repositories/FarmRepository.kt` `load()` (read at `:292`, insert at `:297`, outside any transaction, serialized only by `loadLock` in `getFarms()`, `:267-274`), so a second writer can race it and make two "Unnamed" farms. One shared, transactional insert-if-empty serves both apps:

- `database/FarmDao.kt`: `@Transaction suspend fun insertFirstFarmIfEmpty(farm: Farm): Long?` (count, then insert only when 0; returns the id or null). A DAO method only: no entity, schema or migration change (`StardewDatabase.kt` untouched).
- `repositories/FarmRepository.kt` (`:292-297`), unchanged for the old app (D11): keep the read at `:292` (it also loads the saved farms); the first-farm branch calls the DAO method (through `runBlocking`, as the load is Rx) instead of its own insert; on a new id keep `insert()`'s bookkeeping (`checklists.track`, `farms.add`, `select`, `:253-258, 297-299`); on null (the debug shell's write won the race) read the farms again and use the stored one, so the first caller never gets an empty list.
- `farm/FarmStore.kt`: `ensureFirstFarm()` calls it with the same default the old app uses ("Unnamed", `FarmType.Standard`) and selects the farm when one was made.
- `app/src/debug/…/ui/shell/ShellActivity.kt`: call it before the shell's first farm read (`:53-57`).

## Out of scope

- Farm creation UI (S6). The shell's farm name for pushed screens (ASV-346, after this on `ShellActivity.kt`).

## Acceptance criteria

- [x] `FarmStoreTest`: an empty database gets exactly one farm "Unnamed", selected; a database with farms is unchanged; `ensureFirstFarm` and `FarmRepository`'s first load run at once (two threads, a latch) leave exactly one farm, and the same test makes two farms when the old read-then-insert is restored (record how).
- [x] `ShellActivityTest` (one added case, after ASV-300's edit): a fresh database opens the shell and the Community Center list shows its bundles with the bar "Unnamed Farm" (BACKLOG 9.1.6's demo state).
- [x] `FarmRepositoryFirstLoadTest` (its anonymous `FarmDao` at `:52-72` implements the new method): its four existing cases green and unchanged (the D11 guard for every fresh install), plus one case where the DAO returns null and the load returns the stored farm.
- [x] Validate command green; `python3 tools/build_v4_id_map.py --check` unchanged (no migration change).

## Decisions taken by agents

| Decision | Why |
|---|---|
| One `@Transaction` DAO method shared by both apps, not a `FarmStore`-only transaction. | `FarmStore` has no database handle for `withTransaction`, and the old load's read and insert sit outside any transaction (plan review of #154, finding 7). |
| The count is a new `protected abstract suspend fun countFarms()` (`SELECT COUNT(*) FROM Farm`), not a read through `getAllFarms()`. | The first try read through the Rx `getAllFarms().blockingGet()`: Room 2.8 runs an Rx `Single` on another thread, which waited forever for the transaction holding the connection (a deadlock, seen in a thread dump). A suspend query runs on the transaction's own connection. |
| `FarmRepositoryRefreshTest.kt` gets one line (`override suspend fun countFarms() = error("unused")`) in its anonymous `FarmDao`. File outside the Files line. | The new abstract query must be implemented by every hand-written `FarmDao`; that test never calls it. |
| A second race test, `twoFirstFarmInsertsAtOnce_makeOneFarm`, beside the ticket's. | The binding notes ask for a test that fails without the lock. The ticket's test orders the shell's write between the old load's read and its insert, so it guards the old read-then-insert, not the transaction; this one holds both `COUNT(*)` reads (a direct Room query callback) and fails without `@Transaction`. |
| The shell calls `ensureFirstFarm()` in `lifecycleScope.launch` before `setContent`, not blocking `onCreate`. | The shell's farm reads are Flows over the `Farm` table, so they show the farm when it lands; no main-thread database work. |
| `ShellActivityTest` picks the farmless setup with a test annotation (`@FarmlessDatabase`) read by the existing setup rule. | The setup rule stores two farms before the activity starts; the one new case needs an empty database without changing the other cases. |
| The new `ShellActivityTest` case waits for any "… Bundle, 0 of …" plank, not "Spring Crops Bundle". | The list opens on "The Missing Bundle" and lays out lazily, so Spring Crops is offscreen in the test window. |

## Close-out

Files: `…/database/FarmDao.kt` (`insertFirstFarmIfEmpty`, `countFarms`), `…/repositories/FarmRepository.kt` (`load()` first-farm branch, `insert()` split into `tracked()`), `…/farm/FarmStore.kt` (`ensureFirstFarm`, `FIRST_FARM_NAME`), `app/src/debug/…/ui/shell/ShellActivity.kt`; tests `test/…/farm/FarmStoreTest.kt` (+4), `test/…/repositories/FarmRepositoryFirstLoadTest.kt` (+1, override added to the anonymous DAO), `app/src/testDebug/…/ui/shell/ShellActivityTest.kt` (+1), and one line in `test/…/repositories/FarmRepositoryRefreshTest.kt` (see Decisions). No entity, schema or migration change; `StardewDatabase.kt` untouched.

Evidence:
- `FarmStoreTest` 10/10: `ensureFirstFarm_onAnEmptyDatabase_makesOneUnnamedFarmAndSelectsIt`, `ensureFirstFarm_withFarms_changesNothing`, `ensureFirstFarmAndTheOldFirstLoadAtOnce_leaveOneFarm`, `twoFirstFarmInsertsAtOnce_makeOneFarm`.
- How the old read-then-insert was restored: in `FarmRepository.load()`, `val id = runBlocking { farmDao.insertFirstFarmIfEmpty(default) }` was replaced by `val id: Long? = farmDao.insertFarm(default)`, and `@Transaction` was removed from `FarmDao.insertFirstFarmIfEmpty`. With both, `ensureFirstFarmAndTheOldFirstLoadAtOnce_leaveOneFarm` failed (`FarmStoreTest.kt:206`, two farms) and `twoFirstFarmInsertsAtOnce_makeOneFarm` failed (`:242`, two ids). Both files were then restored.
- `FarmRepositoryFirstLoadTest` 5/5: the four existing cases unchanged, plus `aFarmMadeAfterTheFirstReadIsListed`.
- `ShellActivityTest` 18/18, including `aFreshDatabase_getsItsFirstFarm_andCommunityCenterListsItsBundles` (bar "Community Center, Unnamed Farm", bundle planks drawn, one "Unnamed" row, selected).
- Validate command and `python3 tools/build_v4_id_map.py --check` ("v4 id map and seed databases up to date"): see the PR body.
