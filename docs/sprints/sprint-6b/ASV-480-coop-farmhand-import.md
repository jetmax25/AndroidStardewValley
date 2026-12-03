# ASV-480: Import co-op farmhands

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-479 (`SaveImportRoutes.kt`, the model and applier), S6a-ASV-405 (co-op players; S6a-ASV-404's roster under it) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker); Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/SwiftData/SaveImportApplier.swift` (class doc 40-45: each farmhand written in the same save to its own player, the live farmhand with the same `UniqueMultiplayerID` or a new roster row under `PlayerRecord.farmhandID(uniqueMultiplayerID:)` checked by `CoopRoster.checkAdd`, a removed player never re-created, only `ImportCategory.perPlayer` categories, at most 64; `playerCount` recomputed by `CoopPlayerCount.playerCount` 120-126; `applyFarmhands` 145-168; `player(for:farmUUID:roster:)` 169-191; `setFlags` 193-200); `AppShellCoordinator.swift:1489-1497` (the preview reads the host whoever is viewed) and `1503-1527` (`knownCoopPlayers`: live non-host roster rows recording one of the save's ids, read through their own views; removed ids from tombstoned `coopPlayer` rows by their recorded id or a `farmhand-<id>` row id; bounded by `CoopRoster.rowLimit` / `scanLimit`); `Packages/SaveImport/Sources/SaveImport/FarmhandImport.swift:9-99` (ASV-476); `SaveImportFeature/SaveImportViewModel.swift:46` (`turnedOffPlayers`), `SaveImportPreview.swift:267-275` ("Players: 2 new, 1 updated"); tests `SaveImportFeatureTests/SaveImportCoopTests.swift`, `AppShellTests/SaveImportCoopWiringTests.swift`, `StardewValleyGuideTests/CoopSaveImportTests.swift`.

## Scope

- `…/saveimport/SaveImportMapping.kt` (ASV-477's): `knownCoopPlayers(farmId, ids)` through S6a-405's roster, iOS's rule and bounds.
- `…/saveimport/SaveImportApplier.kt` (ASV-478's): farmhands written **inside the same transaction** as the host: find the live farmhand with the UMID, else a new `coopPlayer` row `farmhand-<UMID>` (text = S6a-404's `PlayerRecord` JSON: `isHost` false, the save's name, the UMID) after `checkAdd`; a removed player skipped; per-player categories written under that player's id; then `FarmContext.playerCount` by `CoopPlayerCount.playerCount` (clamped to 8). Writes go through the transaction's `ImportWrites` (ASV-478), never S6a-405's service methods (they run their own writes).
- `…/saveimport/SaveImportModel.kt`, `SaveImportPreview.kt`, `ui/saveimport/SaveImportScreen.kt`: the Players card on a co-op save only (each farmhand's name, "New" / the existing player's name / "Removed", a switch on by default, none for a removed one); "Apply" enabled when any farmhand writes; the applied lines add "Players: N new, M updated"; skipped farmhands listed as warnings (blank cabin, no id, repeated id, over the limit); farmhand diffs made off the main thread.

## Out of scope

- Hand-adding or renaming players (S6a-406). The switcher (S6a-407). Two-device convergence (`testTwoDevicesImportingTheSameSaveConverge`): there is no sync on Android (D5), so it is not ported.

**Files:** `…/saveimport/{SaveImportMapping,SaveImportApplier,SaveImportModel,SaveImportPreview}.kt`, `ui/saveimport/{SaveImportScreen,SaveImportRoutes}.kt`; new `test/…/saveimport/{SaveImportCoopTest,SaveImportCoopWiringTest,CoopSaveImportTest}.kt`; `save_import_coop_light` golden. About 400 lines.

## Acceptance criteria

- [ ] `SaveImportCoopTest` ports `SaveImportCoopTests` by name: `testACoopSavePreviewListsThreePlayers`, `testApplyHandsTheFarmhandsLeftOnToTheSameWrite`, `testATurnedOffFarmhandIsNotWritten`, `testAFarmhandAloneMakesThePreviewApplicable`, `testASinglePlayerSaveShowsNoPlayers`, `testFarmhandDiffsAreMadeOffTheMainActor` (off the main thread), `testReadingShowsBeforeAnyStoreRead`, `testASinglePlayerSaveReadsNoCoopPlayers`, `testARemovedPlayerRowSaysSoAndHasNoSwitch`.
- [ ] `SaveImportCoopWiringTest` ports `SaveImportCoopWiringTests`: `testThePreviewReadsTheHostEvenWithAFarmhandActive`, `testKnownPlayersAreTheFarmhandsWithAnIdAndTheRemovedOnes`, `testTheFarmhandsGoThroughTheOneApplyAndCreateFarm`, `testEveryPerPlayerImportCategoryWritesPerPlayerDomains` (every per-player category's domain is `PER_PLAYER` in `ProgressScope` and lands under the farmhand's id).
- [ ] `CoopSaveImportTest` (`RoomTestDb`, the co-op fixture of ASV-475) ports `CoopSaveImportTests` by name: `testImportingTheCoopSaveCreatesTwoFarmhandsWithTheirOwnProgress`, `testReimportMapsFarmhandsToTheSamePlayers`, `testAnImportedCoopFarmCountsItsPlayers`, `testASinglePlayerImportKeepsThePlayerCount`, `testAnImportPastTheGamesLimitReadsEight`, `testAHandAddedTwinOfAnImportedPlayerIsWarnedAbout`, `testAFarmhandAddedByHandIsMatchedByItsRecordedID`, `testARemovedFarmhandIsNotReimported`, `testAFailingSaveKeepsNoFarmhand` (the seam throws after the farmhand rows: no `coopPlayer` row and no farmhand progress remain; recorded how it fails without the transaction), `testACoopImportFiresNoCheckOffForAnyPlayer`, `testThePreviewDiffsTheHostEvenWithAFarmhandActive`, `testTheMainActorReadsAfterTheParseStayQuickOnAFileStore`, `testKnownPlayerStatesAndTheApplyStayQuickAtEightFarmhands`.
- [ ] Race: `aCoopApplyAndARosterAddOnTwoThreadsLeaveOneRowPerPlayer`: an apply creating `farmhand-111111` races S6a-405's add of a hand-added player on two real threads; the roster ends with each player once and `playerCount` matching the roster (fails without the transaction; recorded).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
