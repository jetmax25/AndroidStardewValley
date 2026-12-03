# ASV-480: Import co-op farmhands: the known players and the farmhand writes

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-485 (`SaveImportApplier.kt`), ASV-477 (`SaveImportMapping.kt`), ASV-484 (`FarmhandImport`), ASV-482 (the co-op fixture), S6a-ASV-405 (the roster service and its player count under S6a-ASV-401's per-farm write lock) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker); Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/SwiftData/SaveImportApplier.swift` (class doc 40-45: each farmhand written in the same save to its own player, the live farmhand with the same `UniqueMultiplayerID` or a new roster row under `PlayerRecord.farmhandID(uniqueMultiplayerID:)` checked by `CoopRoster.checkAdd`, a removed player never re-created, only `ImportCategory.perPlayer` categories, at most 64; `playerCount` recomputed by `CoopPlayerCount.playerCount` 120-126; `applyFarmhands` 145-168; `player(for:farmUUID:roster:)` 169-191; `setFlags` 193-200); `AppShellCoordinator.swift:1489-1497` (the preview reads the host whoever is viewed) and `1503-1527` (`knownCoopPlayers`: live non-host roster rows recording one of the save's ids, read through their own views; removed ids from tombstoned `coopPlayer` rows by their recorded id or a `farmhand-<id>` row id; bounded by `CoopRoster.rowLimit` / `scanLimit`); tests `AppShellTests/SaveImportCoopWiringTests.swift`, `StardewValleyGuideTests/CoopSaveImportTests.swift`.

## Scope

- `…/saveimport/SaveImportMapping.kt` (after ASV-477): `knownCoopPlayers(farmId, ids)` over S6a-404's roster read, with iOS's rule and bounds; `playerState(farmId, playerId)` for each known farmhand.
- `…/saveimport/SaveImportApplier.kt` (after ASV-485): farmhands written **inside the same `applyImport` transaction and per-farm write lock** as the host (ASV-478): find the live farmhand with the UMID, else a new `coopPlayer` row `farmhand-<UMID>` (text = S6a-404's `PlayerRecord` JSON: `isHost` false, the save's name, the UMID) after `checkAdd` against a **fresh roster read inside the lock**; a removed player skipped; per-player categories written under that player's id. Last, still inside the lock, `FarmContext.playerCount` = `CoopPlayerCount.playerCount` (clamped to 8) computed from a **fresh roster read**, through `ImportWrites.updateContext { … }`. S6a-405's roster add recomputes the count under the same lock from its own fresh read, so whichever writer runs second sees both players. Writes go through `ImportWrites`, never S6a-405's service methods (they take the lock themselves).

## Out of scope

- The Players card and its switches (ASV-487). Hand-adding or renaming players (S6a-406). Two-device convergence (`testTwoDevicesImportingTheSameSaveConverge`): there is no sync on Android (D5), so it is not ported (recorded).

**Files:** `…/saveimport/{SaveImportMapping,SaveImportApplier}.kt`; new `test/…/saveimport/{SaveImportCoopWiringTest,CoopSaveImportTest}.kt`. About 500 lines.

## Acceptance criteria

- [ ] `SaveImportCoopWiringTest` ports `SaveImportCoopWiringTests` by name: `testThePreviewReadsTheHostEvenWithAFarmhandActive`, `testKnownPlayersAreTheFarmhandsWithAnIdAndTheRemovedOnes`, `testTheFarmhandsGoThroughTheOneApplyAndCreateFarm`, `testEveryPerPlayerImportCategoryWritesPerPlayerDomains` (every per-player category's domain is `PER_PLAYER` in `ProgressScope` and lands under the farmhand's id).
- [ ] `CoopSaveImportTest` (`RoomTestDb`, ASV-482's co-op save) ports `CoopSaveImportTests` by name: `testImportingTheCoopSaveCreatesTwoFarmhandsWithTheirOwnProgress`, `testReimportMapsFarmhandsToTheSamePlayers`, `testAnImportedCoopFarmCountsItsPlayers`, `testASinglePlayerImportKeepsThePlayerCount`, `testAnImportPastTheGamesLimitReadsEight`, `testAHandAddedTwinOfAnImportedPlayerIsWarnedAbout`, `testAFarmhandAddedByHandIsMatchedByItsRecordedID`, `testARemovedFarmhandIsNotReimported`, `testAFailingSaveKeepsNoFarmhand` (the seam throws after the farmhand rows: no `coopPlayer` row and no farmhand progress remain; recorded how it fails without the transaction), `testACoopImportFiresNoCheckOffForAnyPlayer`, `testThePreviewDiffsTheHostEvenWithAFarmhandActive`, `testTheMainActorReadsAfterTheParseStayQuickOnAFileStore`, `testKnownPlayerStatesAndTheApplyStayQuickAtEightFarmhands`. `testTwoDevicesImportingTheSameSaveConverge` is not ported (no sync, D5).
- [ ] **Race (deterministic):** `aCoopApplyAndARosterAddLeaveEveryPlayerAndTheirCount`: a test gate pauses the apply inside the lock after it wrote `farmhand-111111` and `farmhand-222222` and before it computes the player count; S6a-405's `addPlayer("Sam")` is started on a second real thread (`Dispatchers.IO`) and the gate released. Whatever the order the two then run in, the roster holds the host, both farmhands and Sam exactly once, and `playerCount` equals the final roster size (4), because each writer computes it from a fresh read under the per-farm lock. With the apply not holding the lock (or computing the count from the roster it read before the gate), Sam's add commits in the window and the apply writes a count of 3: the test fails (recorded).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The player count is recomputed by every roster writer from a fresh read under S6a-ASV-401's per-farm write lock. | Plan review of #204 (finding 3): the old race test could fail even with the transaction, because a roster add could compute its count before the apply committed. |
| (Planning) Farmhand writes split from the Players card (ASV-487) for size. | Plan review of #204 (finding 10). |

## Close-out

(Implementer fills.)
