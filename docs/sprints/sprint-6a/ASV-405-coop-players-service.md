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
  - After each roster write, the farm's `playerCount` follows `CoopPlayerCount.playerCount(players, before, current)` (iOS applies it in Farm Settings, `FarmSettingsViewModel.swift:129-136`; here in the service so a save import gets it too — recorded).
  - `viewedPlayer(): StateFlow<String>` for the current farm: the preference when the id is on the roster, else the host, mapped through `progressPlayerId` (host → `""`); keyed on `currentFarm().map { it?.id }.distinctUntilChanged()` and the roster, `distinctUntilChanged` (LANES rule 3).
  - `anyPlayerHasCompleted(farmId, domain, id)`: a single-player farm reads the viewed store; otherwise any roster player's row (bounded by `rowLimit + 1`).
  - No write fires a check-off (no completion flag on any progress domain is written).
- `…/database/TrackerProgressDao.kt`: `deletePlayerRows(farmId, playerId)` (never `""`); `…/farm/FarmStore.kt`: `deletePlayerRows` (refuses the host).
- `…/ui/shell/ShellEnvironment.kt`: `coop: CoopPlayers?` and `viewedPlayer: StateFlow<String> = MutableStateFlow(ProgressScope.HOST)` defaults, so the test hosts building `ShellEnvironment(guideData, store, feedback)` stay unchanged; `app/src/debug/…/ui/shell/ShellActivity.kt` builds them.

## Out of scope

- The Co-op section (ASV-406), the chip and badge (ASV-407), any screen reading the viewed player (ASV-411–413).

**Files:** new `…/farm/CoopPlayers.kt`; `…/database/TrackerProgressDao.kt`, `…/farm/FarmStore.kt`, `…/ui/shell/ShellEnvironment.kt`, `app/src/debug/…/ui/shell/ShellActivity.kt`; tests new `test/…/farm/CoopPlayersTest.kt`, `test/…/farm/CoopProgressStorageTest.kt`. About 500 lines.

## Acceptance criteria

- [ ] `CoopProgressStorageTest` (`RoomTestDb`) ports by name the seven `CoopProgressStorageTests` cases above.
- [ ] `CoopPlayersTest`: `testRemovingTheViewedPlayerReadsTheHostAtOnce`, `testAddingTheViewedPlayerHereIsReadAtOnce`; renaming keeps the id; the host cannot be removed; `playerCount` follows a third player and a remove back to one; the viewed player of farm A is not farm B's; `anyPlayerHasCompleted` true when only a farmhand did it.
- [ ] `twoConcurrentAddsPastTheLimitAddOnlyUpToIt` and `aRemoveRacingARenameLeavesTheTombstone`: two threads (`Dispatchers.IO`), one per call; both fail with the lock removed (record how).
- [ ] Validate command green; `ShellActivityTest` unchanged and green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The player-count rule runs inside the service after each roster write. | One place for a hand add and an import (iOS applies it on Farm Settings' reload only; README decision 9's fresher-data stance). |

## Close-out

(Implementer fills.)
