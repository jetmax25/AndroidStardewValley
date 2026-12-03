# ASV-480: Import co-op farmhands: the known players and the farmhand writes

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-485 (`SaveImportApplier.kt`), ASV-493 (`SaveImportFarmState.kt`), ASV-484 (`FarmhandImport`), ASV-482 (the co-op fixture), S6a-ASV-405 (the roster service; its player count written through S6a-ASV-401's `updateContextAtomically`), ASV-495 (`ImportWrites.rows`) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker); Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/SwiftData/SaveImportApplier.swift` (class doc 40-45: each farmhand written in the same save to its own player, the live farmhand with the same `UniqueMultiplayerID` or a new roster row under `PlayerRecord.farmhandID(uniqueMultiplayerID:)` checked by `CoopRoster.checkAdd`, a removed player never re-created, only `ImportCategory.perPlayer` categories, at most 64; `playerCount` recomputed by `CoopPlayerCount.playerCount` 120-126; `applyFarmhands` 145-168; `player(for:farmUUID:roster:)` 169-191; `setFlags` 193-200); `AppShellCoordinator.swift:1489-1497` (the preview reads the host whoever is viewed) and `1503-1527` (`knownCoopPlayers`: live non-host roster rows recording one of the save's ids, read through their own views; removed ids from tombstoned `coopPlayer` rows by their recorded id or a `farmhand-<id>` row id; bounded by `CoopRoster.rowLimit` / `scanLimit`); tests `AppShellTests/SaveImportCoopWiringTests.swift`, `StardewValleyGuideTests/CoopSaveImportTests.swift`.

## Scope

- `…/saveimport/SaveImportFarmState.kt` (after ASV-493): `knownCoopPlayers(farmId, ids)` over S6a-404's roster read, with iOS's rule and bounds; `playerState(farmId, playerId)` (ASV-493's) read for each known farmhand.
- `…/saveimport/SaveImportApplier.kt` (after ASV-485): farmhands written **inside the same `applyImport` transaction** as the host (ASV-495's seam, ASV-478's applier): every roster read here is ASV-495's blocking `ImportWrites.rows("coopPlayer")` (S6a-405's `rowsOfDomainNow` on the transaction's connection), decoded by S6a-404's roster read; never `CoopPlayers.players` (a Flow). Through it: find the live farmhand with the UMID, else a new `coopPlayer` row `farmhand-<UMID>` (text = S6a-404's `PlayerRecord` JSON: `isHost` false, the save's name, the UMID) after `checkAdd` against that read; a removed player skipped; per-player categories written under that player's id. Last, still inside the transaction, `FarmContext.playerCount` = `CoopPlayerCount.playerCount` (clamped to 8) from a fresh `ImportWrites.rows("coopPlayer")` read (which includes the farmhand rows just written), written through `ImportWrites.updateContext { … }` (S6a-401's `updateContextAtomically`, joined as a nested transaction). Room has one writer: S6a-405's roster add, which writes its row and recomputes the count from its own fresh read in its own transaction, waits for the import to commit (or the import waits for it), so whichever runs second counts both. Writes go through `ImportWrites` (the tombstone-guarded write, ASV-495), never S6a-405's service methods.

## Out of scope

- The Players card and its switches (ASV-487). Hand-adding or renaming players (S6a-406). Two-device convergence (`testTwoDevicesImportingTheSameSaveConverge`): there is no sync on Android (D5), so it is not ported (recorded).

**Files:** `…/saveimport/{SaveImportFarmState,SaveImportApplier}.kt`; new `test/…/saveimport/{SaveImportCoopWiringTest,CoopSaveImportTest}.kt`. About 600 lines (see Decisions).

## Acceptance criteria

- [ ] `SaveImportCoopWiringTest` ports `SaveImportCoopWiringTests` by name: `testThePreviewReadsTheHostEvenWithAFarmhandActive`, `testKnownPlayersAreTheFarmhandsWithAnIdAndTheRemovedOnes`, `testTheFarmhandsGoThroughTheOneApplyAndCreateFarm`, `testEveryPerPlayerImportCategoryWritesPerPlayerDomains` (every per-player category's domain is `PER_PLAYER` in `ProgressScope` and lands under the farmhand's id).
- [ ] `CoopSaveImportTest` (`RoomTestDb`, ASV-482's co-op save) ports `CoopSaveImportTests` by name: `testImportingTheCoopSaveCreatesTwoFarmhandsWithTheirOwnProgress`, `testReimportMapsFarmhandsToTheSamePlayers`, `testAnImportedCoopFarmCountsItsPlayers`, `testASinglePlayerImportKeepsThePlayerCount`, `testAnImportPastTheGamesLimitReadsEight`, `testAHandAddedTwinOfAnImportedPlayerIsWarnedAbout`, `testAFarmhandAddedByHandIsMatchedByItsRecordedID`, `testARemovedFarmhandIsNotReimported`, `testAFailingSaveKeepsNoFarmhand` (the seam throws after the farmhand rows: no `coopPlayer` row and no farmhand progress remain; recorded how it fails without the transaction), `testACoopImportFiresNoCheckOffForAnyPlayer`, `testThePreviewDiffsTheHostEvenWithAFarmhandActive`, `testTheMainActorReadsAfterTheParseStayQuickOnAFileStore`, `testKnownPlayerStatesAndTheApplyStayQuickAtEightFarmhands`. `testTwoDevicesImportingTheSameSaveConverge` is not ported (no sync, D5).
- [ ] **Race (deterministic):** `aCoopApplyAndARosterAddLeaveEveryPlayerAndTheirCount`. Precondition: a **re-import** — the co-op save was imported once, so the host, `farmhand-111111` and `farmhand-222222` are already on the roster and `playerCount` is 3. A test gate pauses the apply right after it has read the roster for the player count (in the real code that read is inside the transaction). S6a-405's `addPlayer("Sam")` is started on a second real thread through a `CoopPlayers` over the test's own database on `Dispatchers.IO`, never on `RoomTestDb.io` (one thread, `test/…/testing/RoomTestDb.kt` about 48-71, which would queue the add behind the gated apply whatever the code does); the test waits up to 2 s for it to finish, then releases the gate. Real code: Sam's add cannot commit while the import's transaction is open, so it runs after the commit and recomputes the count: the roster holds the host, both farmhands and Sam once each and `playerCount` is 4. Mutation that must fail: the apply computes the count from a roster read taken **before** its transaction opens, with the gate between that read and the transaction: Sam's add completes in the gap (its fresh read counts host, both farmhands and Sam: it writes 4), then the apply writes its stale count, 3 (host and the two farmhands, read before Sam). Recorded.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The race is pinned on a re-import (both farmhands already on the roster), so the stale and fresh counts are 3 and 4. | Round 3 (non-blocking): on a first import the farmhand rows do not exist in the gap. |
| (Planning) The farmhand rows and the player count are written inside the import's one transaction, from reads inside it; S6a-405's roster add recomputes the count in its own transaction. Room's single writer orders the two, so the later one counts both. No lock. | Plan review of #204 (round 2, finding 1): S6a-ASV-401 is a Room `@Transaction`, not a lock. |
| (Planning) `knownCoopPlayers` lives beside `currentState` / `playerState` in `SaveImportFarmState.kt` (ASV-493), not in the mapping. | It reads the farm, as the current state does; the mapping file stays table-only (ASV-477). |
| (Planning) Farmhand writes split from the Players card (ASV-487) for size. | Plan review of #204 (finding 10). |
| (Planning) About 600 lines, kept as one ticket: the farmhand applier (about 60 iOS lines), `knownCoopPlayers` (25), `SaveImportCoopWiringTests` (108), `CoopSaveImportTests` helpers (135) and 13 cases (218), about 546 iOS lines, plus the race test. `knownCoopPlayers` and its wiring tests are what the farmhand writes call, so a split would leave one half untestable on its own. | Plan review of #204 (round 3, finding 3): record or split. |

## Close-out

(Implementer fills.)
