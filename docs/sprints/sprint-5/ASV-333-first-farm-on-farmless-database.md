# ASV-333: Create the first farm when the new shell opens on a farmless database

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-300 (`ShellActivityTest.kt`, file order) |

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

- [ ] `FarmStoreTest`: an empty database gets exactly one farm "Unnamed", selected; a database with farms is unchanged; `ensureFirstFarm` and `FarmRepository`'s first load run at once (two threads, a latch) leave exactly one farm, and the same test makes two farms when the old read-then-insert is restored (record how).
- [ ] `ShellActivityTest` (one added case, after ASV-300's edit): a fresh database opens the shell and the Community Center list shows its bundles with the bar "Unnamed Farm" (BACKLOG 9.1.6's demo state).
- [ ] `FarmRepositoryFirstLoadTest` (its anonymous `FarmDao` at `:52-72` implements the new method): its four existing cases green and unchanged (the D11 guard for every fresh install), plus one case where the DAO returns null and the load returns the stored farm.
- [ ] Validate command green; `python3 tools/build_v4_id_map.py --check` unchanged (no migration change).

## Decisions taken by agents

| Decision | Why |
|---|---|
| One `@Transaction` DAO method shared by both apps, not a `FarmStore`-only transaction. | `FarmStore` has no database handle for `withTransaction`, and the old load's read and insert sit outside any transaction (plan review of #154, finding 7). |

## Close-out

(Implementer fills.) Files: `…/database/FarmDao.kt`, `…/repositories/FarmRepository.kt`, `…/farm/FarmStore.kt`, `app/src/debug/…/ui/shell/ShellActivity.kt`; tests `test/…/farm/FarmStoreTest.kt`, `test/…/repositories/FarmRepositoryFirstLoadTest.kt`, `app/src/testDebug/…/ui/shell/ShellActivityTest.kt`. About 250 lines.
