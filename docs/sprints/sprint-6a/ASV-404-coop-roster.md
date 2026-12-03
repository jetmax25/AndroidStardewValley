# ASV-404: Store the co-op roster as iOS does: player records, the roster read, the write checks and the player-count rule

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Co-op players, per-player/shared progress
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift:7-15` (domain `coopPlayer`; text = sorted-key JSON `{"isHost":…,"name":…,"uniqueMultiplayerID":…}`; a completion flag = removed, a tombstone), `:19-53` (`PlayerRecord`, `hostID` `host-<farm UUID>`, `farmhandID` `farmhand-<UMID>`, `host(farmUUID:)`), `:57-90` (`CoopRoster`: `rowLimit` 64, `scanLimit` 4,096, `encode` / `decode`), `:97-124` (`players`: the stored host or the derived one first, then other hosts and farmhands by id; tombstoned and unreadable rows skipped before the cap), `:127-164` (`WriteError`, `checkAdd`), `:250-265` (`newFarmhandID` `player-<UUID>`, `displayName` "Host" / "Player", `isHandAdded`), `:271-291` (`CoopPlayerCount`: `gameLimit` 8, `showsStepper`, `playerCount`, `canAdd`), `:375-408` (`ActivePlayerPreference`: key `coop.activePlayerId.<farm>`, the stored id when on the roster, else the host); tests `FarmStorageTests/CoopRosterTests.swift`.

## Scope

New, pure or over `FarmStore` reads (no screen):

- `…/farm/PlayerRecord.kt`: `PlayerRecord(id, name, isHost, uniqueMultiplayerId?)`; `hostId(farmId) = "host-$farmId"` (README decision 8), `farmhandId(umid)`, `newFarmhandId()` = `"player-" + UUID` upper case (LANES rule 10); `displayName` ("Host" / "Player" when blank); `isHandAdded`.
- `…/farm/CoopRoster.kt`: `encode` (iOS keys, sorted, nil left out — the exact text is pinned by a test) / `decode` (missing keys default; unreadable → null); `players(farmId, rows)` over the `coopPlayer` rows of one farm (`FarmStore.progress(farmId, "coopPlayer")`, shared, `playerId = ""`): the iOS order and bounds; `checkAdd(record, farmId, rows)` → `WriteError?` (empty id, farmhand under the host id, second host, duplicate, removed id, full).
- `…/farm/CoopPlayerCount.kt`: the four rules verbatim.
- `…/farm/ActivePlayerPreference.kt`: over `SharedPreferences`, key `coop.activePlayerId.<farmId>`; `activePlayerId(farmId, roster)`, `storedPlayerId`, `set(id?)` (null = host).
- `progressPlayerId(viewedId, farmId)`: the host's record id maps to `ProgressScope.HOST` (`""`), every other id to itself — the one place that bridges iOS's host id and Android's `""` (README decision 8).
- Constants in the feature file (`COOP_PLAYER` already in `TrackerDomains`); a test asserts `ProgressScope.of("coopPlayer") == SHARED`.

## Out of scope

- Writes, the viewed-player flow, row deletion (ASV-405). Screens (ASV-406, 407). `farm/ProgressScope.kt` (unchanged: the table is complete).

**Files:** new `…/farm/{PlayerRecord,CoopRoster,CoopPlayerCount,ActivePlayerPreference}.kt`; tests new `test/…/farm/{CoopRosterTest,CoopPlayerCountTest,ActivePlayerPreferenceTest}.kt`. About 400 lines.

## Acceptance criteria

- [ ] `CoopRosterTest` ports by name: `testTheHostIDIsDerivedFromTheFarmUUID` (from the farm id), `testAnImportedFarmhandsIDIsDerivedFromItsMultiplayerID`, `testAFarmWithNoRosterRowsHasExactlyItsDerivedHost`, `testStoredHostAndFarmhandsReadHostFirstThenById`, `testARemovedFarmhandIsHiddenAndARemovedHostFallsBackToTheDerivedOne`, `testAFarmhandAloneStillReadsTheDerivedHostFirst`, `testAnUnreadableRowIsSkippedAndMissingKeysTakeDefaults`, `testTheRowTextIsSortedKeyJSONWithoutTheId` (exact text), `testTheReadIsBoundedByTheRowLimit`, `testTombstonesAndUnreadableRowsNeverUseUpTheCap`, `testTheStoredHostRowIsNeverDroppedByTheCap`, `testARowUnderTheHostIDReadsAsTheHost`, `testTheScanIsBoundedEvenWhenEveryRowIsATombstone`, `testTheWriteCheckForbidsASecondHostAndAFarmhandUnderTheHostID`, `testTheWriteCheckRefusesPastTheRowLimit`, `testNoWriteOrDailyResetClearsATombstone` (through `FarmStore.advanceDay`), `testTheActivePlayerIsDeviceLocalAndFallsBackToTheHost`, `testAnUnclassifiedDomainReadsSharedAndSaysSo`.
- [ ] `CoopPlayerCountTest`: `showsStepper`, `playerCount` (above one, back to one, single), `canAdd` at 8.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Host record id `host-<farmId>`; host progress stays under `""`. | README decision 8. |

## Close-out

(Implementer fills.)
