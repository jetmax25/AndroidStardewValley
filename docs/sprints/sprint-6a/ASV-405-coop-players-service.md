# ASV-405: Add, rename, remove and view co-op players, and give the shell the viewed player

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-404 (and ASV-401 for `FarmStore.kt` order) |

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift:224-243` (`CoopPlayerService`: `players`, `activePlayer`, `addPlayer(named:)`, `renamePlayer`, `removePlayer` → rows deleted, `setActivePlayer`; `.activePlayerDidChange`), `:296-371` (`InMemoryCoopPlayerService`, the reference behaviour: names trimmed; rename keeps the record; remove refuses the host, tombstones the row, clears the preference if it named the player, posts when the viewed player was removed; `setActivePlayer` stores nil for the host, posts only on a change); `AppShellCoop.swift:182-192` (`anyPlayerHasCompleted`), `:196-202` (`switchPlayer`: a refused id changes nothing; never a check-off); tests `StardewValleyGuideTests/CoopProgressStorageTests.swift` (`testOnePlayersHeartsAndFishAreNotAnothersButAMuseumDonationIs`, `testASinglePlayerFarmReadsAndWritesTodaysRows`, `testRemovingAPlayerDeletesExactlyTheirRows`, `testTheWritePathForbidsASecondHostAndAFarmhandUnderTheHostID`, `testNoResetOrClearBringsARemovedPlayerBack`, `testADayAdvanceClearsEveryPlayersDailyFlags`, `testAnUnknownActivePlayerReadsAsTheHost`), `CoopSwitcherStorageTests.swift` (`testRemovingTheViewedPlayerReadsTheHostAtOnce`, `testAddingTheViewedPlayerHereIsReadAtOnce`).

**The only S6a edit of `database/TrackerProgressDao.kt` and `ui/shell/ShellEnvironment.kt`; first of `ShellActivity.kt`** (ASV-409 follows).

## Scope

- New `…/farm/CoopPlayers.kt`:
  - `players(farmId): Flow<List<PlayerRecord>>` (ASV-404's read over the `coopPlayer` rows).
  - `addPlayer(farmId, name)`, `addPlayer(farmId, record)` (save import, 6b), `renamePlayer(farmId, id, name)`, `removePlayer(farmId, id): Int` (rows deleted), `setViewedPlayer(farmId, id)`.
  - Every roster write is a read-modify-write (`checkAdd` over the current rows, then the text write): it runs under a **process-wide `Mutex` per farm** and decides from a **fresh read inside it** (LANES rule 2). `removePlayer` tombstones the row and deletes that player's rows of every domain in one transaction.
  - After each roster write, the farm's `playerCount` follows `CoopPlayerCount.playerCount(players, before, current)` (iOS applies it in Farm Settings, `FarmSettingsViewModel.swift:129-136`; here in the service so a save import gets it too — recorded). The count is written through ASV-401's atomic `FarmStore.updateContext(farmId) { ctx -> ctx.copy(playerCount = rule(players, ctx.playerCount)) }`, the roster read and the rule applied inside the lambda's fresh `ctx`, never a count computed before the write (review of #204, finding 3). The lambda is not `suspend` and runs inside Room's transaction (ASV-401's `updateContextAtomically`), so the roster read in it is a **blocking** DAO query added to `TrackerProgressDao.kt` (e.g. `@Query("SELECT * FROM tracker_progress WHERE farmId = :farmId AND domain = 'coopPlayer'") fun rowsOfDomainNow(farmId, domain): List<TrackerProgressEntry>`, non-suspend, on the transaction's connection), never a Flow or a suspend read.
  - `viewedPlayer(): StateFlow<String>` for the current farm: the preference when the id is on the roster, else the host, mapped through `progressPlayerId` (host → `""`); keyed on `currentFarm().map { it?.id }.distinctUntilChanged()` and the roster, `distinctUntilChanged` (LANES rule 3).
  - `anyPlayerHasCompleted(farmId, domain, id)`: a single-player farm reads the viewed store; otherwise any roster player's row (bounded by `rowLimit + 1`).
  - No write fires a check-off (no completion flag on any progress domain is written).
- `…/database/TrackerProgressDao.kt`: `deletePlayerRows(farmId, playerId)` (never `""`) and the blocking roster read above; `…/farm/FarmStore.kt`: `deletePlayerRows` (refuses the host).
- **The tombstone is one-way in the store's write path** (iOS `TrackerProgress.swift:222-229`, SVG-541 gate N3: `if wasRemoved && CoopRoster.isTombstoneDomain(domain) { entry.completed = true }`): `FarmStore`'s private `write` keeps `completed = true` on a `coopPlayer` row that was completed, whatever `change` returns (inside `TrackerProgressDao.writeSlots`' transaction, so the check reads the stored row). `DayAdvance` already skips `coopPlayer`.
- `…/ui/shell/ShellEnvironment.kt`: `coop: CoopPlayers?` and `viewedPlayer: StateFlow<String> = MutableStateFlow(ProgressScope.HOST)` defaults, so the test hosts building `ShellEnvironment(guideData, store, feedback)` stay unchanged; `app/src/debug/…/ui/shell/ShellActivity.kt` builds them.

## Out of scope

- The Co-op section (ASV-406), the chip and badge (ASV-407), any screen reading the viewed player (ASV-411–413).

**Files:** new `…/farm/CoopPlayers.kt`; `…/database/TrackerProgressDao.kt`, `…/farm/FarmStore.kt`, `…/ui/shell/ShellEnvironment.kt`, `app/src/debug/…/ui/shell/ShellActivity.kt`; tests new `test/…/farm/CoopPlayersTest.kt`, `test/…/farm/CoopProgressStorageTest.kt`. About 500 lines.

## Acceptance criteria

- [ ] `CoopProgressStorageTest` (`RoomTestDb`) ports by name the seven `CoopProgressStorageTests` cases above.
- [ ] `CoopPlayersTest`: `testRemovingTheViewedPlayerReadsTheHostAtOnce`, `testAddingTheViewedPlayerHereIsReadAtOnce`; renaming keeps the id; the host cannot be removed; `playerCount` follows a third player and a remove back to one; the viewed player of farm A is not farm B's; `anyPlayerHasCompleted` true when only a farmhand did it.
- [ ] `CoopPlayersTest.aRosterAddRacingAFarmSettingsDayStep_keepsBoth` (its own in-memory database with a query callback holding each farm-row read until both writers have read, as `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`, about lines 166–210; two threads from a two-thread executor): the day step and the new `playerCount` are both stored; fails deterministically when the service writes a whole context it read before the roster write (record how).
- [ ] `CoopPlayersTest.testNoWriteOrDailyResetClearsATombstone` (moved from ASV-404, iOS `CoopRosterTests.swift:180-191`): after a removal, `setCompleted(false)`, `toggleCompleted`, `setText(null)` and `advanceDay` each leave the `coopPlayer` row completed and the roster reads the host alone; fails without the guard.
- [ ] `twoConcurrentAddsPastTheLimitAddOnlyUpToIt` and `aRemoveRacingARenameLeavesTheTombstone`: two threads, one per call, gated by the same query-callback pattern (each roster read held until both calls have read); both fail deterministically with the lock removed (record how).
- [ ] Validate command green; `ShellActivityTest` unchanged and green.
- [ ] Every race test in this ticket runs its writers on two real threads: each `FarmStore` it races is built with `io = Dispatchers.IO` (or over a database the test opens itself), never with `io = RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71): a store built on it queues the second write behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| The player-count rule runs inside the service after each roster write. | One place for a hand add and an import (iOS applies it on Farm Settings' reload only; README decision 9's fresher-data stance). |

## Close-out

(Implementer fills.)
