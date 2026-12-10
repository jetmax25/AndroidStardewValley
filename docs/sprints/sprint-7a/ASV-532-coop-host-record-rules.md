# ASV-532: Port iOS's host-record rules, tell the old screens about new and deleted farms, and use one season name (BACKLOG 13.1.6, 13.1.1, 13.1.5)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.1.6, 13.1.1, 13.1.5 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Co-op players (fixes on a ticked row); 13.1.1 is — (backlog: the old screens, D11).
**iOS reference (at `034ccf35`):**
- `StardewValleyGuide/StardewValleyGuide/SwiftData/SDCoopPlayerService.swift:94-101` (`renamePlayer`: `guard record.isHost == false || id == PlayerRecord.hostID(farmUUID:) else { throw CoopRoster.WriteError.secondHost }`, `:96-99`), `:144-150` (`setActivePlayer`: any `isHost` record is stored as no preference, the host).
- `StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:174-189` (`farmhandID()`: `.active` resolves the viewed id against the roster and reads the host's rows for **any** record whose `isHost` is true, `:180-187`; `.pinned` maps only an empty id or the derived `host-<uuid>` to the host, `:178-179`).
- `Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift:97-124` (`CoopRoster.players`: the stored derived-host row, else the first other live `isHost` row, else the derived host), `:149-164` (`checkAdd`: `.secondHost` for an `isHost` record off the derived id, `:154`), `:388-394` (`ActivePlayerPreference.activePlayerId`: the stored id when on the roster, else the roster's first `isHost` record's id), `:254-262` (`unnamedHostName` "Host" and `displayName`). The package's reference service `InMemoryCoopPlayerService.renamePlayer` (`:346-350`) does **not** refuse a second host; the app's `SDCoopPlayerService` (above) does, and is what the player runs.
- `StardewValleyGuide/StardewValleyGuide/SwiftData/SaveImportApplier.swift:171-191` (`player(for:farmUUID:roster:)`: an import adds farmhands only, `isHost: false` at `:184`; never a host record).
- Tests: `Packages/FarmStorage/Tests/FarmStorageTests/CoopRosterTests.swift` (20 cases, `:32` to `:239`) and `StardewValleyGuide/StardewValleyGuideTests/CoopProgressStorageTests.swift:290` (`testTheWritePathForbidsASecondHostAndAFarmhandUnderTheHostID`) are already ported by ASV-405 (`test/…/farm/CoopRosterTest.kt:55-270`, `test/…/farm/CoopProgressStorageTest.kt:198`), names kept. iOS has no test of the rename refusal or of the `.active` host mapping (recorded below).

## Scope

- **13.1.6, the viewed player (iOS `SDTrackerProgressService.swift:184-186`).** `…/farm/PlayerRecord.kt:67-68` `progressPlayerId(viewedId, farmId)` maps only `host-<farmId>` to `ProgressScope.HOST`. `…/farm/CoopPlayers.kt:220-221` `resolve` passes it `preference.activePlayerId(farmId, roster)`, which falls back to the roster's first `isHost` record (`…/farm/ActivePlayerPreference.kt:14-18`), so a host row stored off the derived id reads and writes as a farmhand whose rows are its own id. Add `PlayerRecord.progressPlayerId(record: PlayerRecord, farmId: Long)` (`ProgressScope.HOST` for any `isHost` record, else `record.id`), and make `resolve` look the viewed id up in the roster it already holds and use the record form. `…/ui/shell/CoopScreens.kt:119` (the switcher's current chip, `players.firstOrNull { PlayerRecord.progressPlayerId(it.id, id) == viewed }`) uses the record form too. The **pinned** per-player readers keep the id form, as iOS's `.pinned` does (`:178-179`): `CoopPlayers.anyPlayerHasCompleted` (`CoopPlayers.kt:190`), `…/checklists/ChecklistPlayer.kt:82`, `…/perfection/PerfectionCalculator.kt:226` and `…/saveimport/SaveImportFarmState.kt:76` are not edited. The KDoc of `progressPlayerId` (`PlayerRecord.kt:62-66`) says which iOS rule each form ports.
- **13.1.6, rename (iOS `SDCoopPlayerService.swift:96-99`).** `CoopPlayers.renamePlayer` (`CoopPlayers.kt:146-153`) renames any live record. Refuse a record whose `isHost` is true and whose id is not `PlayerRecord.hostId(farmId)` with `CoopWriteException(CoopRoster.WriteError.SECOND_HOST)`, decided from the rows read inside `rosterWrite`'s lock (`:198-210`), writing nothing.
- **13.1.6, the tombstone return value.** `FarmStore.toggleCompletedIf` (`…/farm/FarmStore.kt:207-227`) sets `result = !slots.completed` inside its change, and `writeNow`'s guard (`:249-256`, the `before.completed` clause at `:255`) then keeps a roster tombstone completed: on a tombstoned roster row the call returns `false` while the row stays `true`. Return the flag as written (`writeNow` handing back the guarded slots, or the guard applied before `result` is taken). Its one caller today, `…/villagers/HeartEventProgress.kt:48` (a non-roster domain), sees no change.
- **13.1.6, the sprint-6b exit-demo observation** ("Farm Settings names the coop16 host 'Host'", `docs/sprints/sprint-6b/README.md:82`): **not the same rule, and parity.** iOS's import writes only farmhands' roster rows (`SaveImportApplier.swift:171-191`) and never a host record, so iOS's Farm Settings also shows the unnamed host as "Host" (`CoopPlayers.swift:254-262`). Adopting the host-record rules above changes nothing the player sees there: an import writes no host row on either platform. Recorded; no change.
- **13.1.1** `…/repositories/FarmRepository.kt`: `refresh()` (`:344-363`) reads only farms the legacy adapter tracks (`checklists.version(row.id) < 0` skips the rest) and `apply()` (`:366-392`) skips a read farm not in the cache (`if (index < 0) continue`, `:371`); nothing drops a cached farm the database no longer holds. `FarmStore.createFarm` (`FarmStore.kt:79-87`) and `deleteFarm` (`:108-117`) write the farm table, which already reaches `refresh` through `changes` (`stardewDatabase.tableChanges()`, `…/dagger/RepositoryModule.kt:44`). On a refresh: a farm row the cache lacks is loaded into the adapter (`checklists.load`, as `load()` does, `:295-327`) and appended; a cached farm whose row is gone is removed, and when it was the selected farm the selection follows `SELECTED_FARM_ID` as `FarmStore.deleteFarm` left it (emitted once on `getSelectedFarmChanges`); a later old-screen tick on the removed farm writes nothing. The class KDoc's thread rules (`:23-42`) hold: the cache changes only in `apply`, on `mainScheduler`. `FarmStore` is not edited for this row (the notification already exists).
- **13.1.5** `…/ui/farm/FarmSettingsScreen.kt:640-641` `FarmSettingsStrings.season` copies `Season.displayName` (`…/farm/FarmContext.kt:10-11`); the season menu (`:271`) uses `it.displayName` and the copy is deleted.

## Out of scope

- The import writing a host record or the host's save name (iOS does not; above).
- Any change to the pinned readers' id rule (iOS's `.pinned`).
- The roster's escaper (13.1.9, ASV-542) and the import / Add Player race (14.1.4, ASV-549, after this ticket).
- Farm Settings screen tests: `FarmSettingsScreenTest` is ASV-531's and `FarmsListModelTest` is ASV-530's in this stage; this ticket edits neither.

**Files:** `…/farm/PlayerRecord.kt`, `…/farm/CoopPlayers.kt`, `…/farm/FarmStore.kt`, `…/ui/shell/CoopScreens.kt` (one line), `…/repositories/FarmRepository.kt`, `…/ui/farm/FarmSettingsScreen.kt` (two lines); tests `test/…/farm/{CoopPlayersTest,ActivePlayerPreferenceTest,FarmStoreTest}.kt`, `test/…/repositories/FarmRepositoryRefreshTest.kt`. No golden changes. About 330 lines.

## Acceptance criteria

- [ ] `ActivePlayerPreferenceTest.anyHostRecordMapsToTheHostsProgressRows`: `progressPlayerId(record, farmId)` is `""` for `PlayerRecord("host-x", isHost = true)` and for the derived host, and the record's id for a farmhand; the id form still maps only `host-<farmId>` (`theHostsRecordIdReadsAndWritesTheHostsProgressRows` green, unchanged).
- [ ] `CoopPlayersTest.aHostRowOffTheDerivedId_isViewedAsTheHost`: a farm whose only host row is `host-x` (`isHost = true`, written with `store.setText`, since `checkAdd` refuses it) plus farmhand Ben: `viewedPlayerId(farmId)` is `""` and `viewedPlayer(farmId).first()` is `""`; fails on the old `resolve` (recorded).
- [ ] `CoopPlayersTest.renamingASecondHostRow_isRefusedAndWritesNothing`: with the derived host row stored and a second `isHost` row `host-x`, `renamePlayer(farmId, "host-x", "Mira")` throws `SECOND_HOST` and the row's text is unchanged; renaming the derived host still succeeds (`renamingKeepsTheIdAndTrimsTheName` green, unchanged). Fails without the guard (recorded).
- [ ] `FarmStoreTest.toggleCompletedIf_onATombstone_returnsTheFlagAsStored`: on a tombstoned `coopPlayer` row with `allow = { true }` the call returns `true` and the row stays completed; on a plain domain it still returns the new flag. Fails on the old return (recorded).
- [ ] `FarmRepositoryRefreshTest.aFarmCreatedThroughFarmStore_appearsInTheOldScreensFarms` and `FarmRepositoryRefreshTest.aFarmDeletedThroughFarmStore_leavesTheOldScreens_andTheSelectionFollows`: after `FarmStore.createFarm` / `FarmStore.deleteFarm` (of the selected farm), `getFarms()` lists the new farm / no longer lists the deleted one, `getSelectedFarmChanges` emits the farm `SELECTED_FARM_ID` names, and `updateSelectedFarm` with the removed farm writes no `tracker_progress` row under its id. Each fails on the old `apply` (recorded). The ten existing `FarmRepositoryRefreshTest` cases green, unchanged.
- [ ] `grep -n "replaceFirstChar" app/src/main/java/com/pickledgames/stardewvalleyguide/ui/farm/FarmSettingsScreen.kt` finds nothing; the `FarmSettingsScreenshotTest` goldens are unchanged.
- [ ] The iOS cases named in the header stay green and unrenamed in `CoopRosterTest` and `CoopProgressStorageTest`.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 90 iOS lines: `SDCoopPlayerService.swift:94-101, 144-150`, `SDTrackerProgressService.swift:174-189`, `CoopPlayers.swift:97-124, 149-164, 388-394`; no iOS test lines (already ported). | Budget (PROCESS practice since sprint 6). |
| Only the viewed-player path maps any `isHost` record to the host; pinned per-player views keep the derived-id rule. | iOS splits them so (`SDTrackerProgressService.swift:178-179` vs `:184-186`, D1). Also keeps the Island lane's `PerfectionCalculator.kt` out of this ticket. |
| The rename refusal follows `SDCoopPlayerService`, not the package's `InMemoryCoopPlayerService` (`CoopPlayers.swift:346-350`), which renames any record. | The app service is what iOS players run (D1); the in-memory one is a test double. |
| New Kotlin cases for the rename refusal and the viewed-host mapping, not ports. | iOS has no test of either (searched `secondHost` and `isHost: true` in every iOS test file). |
| The sprint-6b "Host" observation stays as it is. | Same on iOS (an import never writes a host record, `SaveImportApplier.swift:184`); importing the host's name would be a product change, not parity. |
| 13.1.1 is fixed in `FarmRepository`'s refresh, not by `FarmStore` calling the old repository. | The farm-table change already reaches the refresh (`RepositoryModule.kt:44`); a new-shell to old-screen call would couple `FarmStore` to Rx code that S9 deletes (D11). |
| No test in `FarmSettingsScreenTest` or `FarmsListModelTest`. | ASV-531 and ASV-530 own them in this stage (one owner per file). |
| `FarmStore.kt` and `CoopPlayers.kt` are edited again by ASV-549 (14.1.3, 14.1.4), which depends on this ticket. `CoopRoster.kt` is not edited here. | One owner per file per stage; ASV-542 (13.1.9) owns `CoopRoster.kt`. |

## Close-out

(Implementer fills.)
