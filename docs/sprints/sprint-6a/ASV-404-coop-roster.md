# ASV-404: Store the co-op roster as iOS does: player records, the roster read, the write checks and the player-count rule

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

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
- `…/farm/ProgressScope.kt`, **the `TrackerDomains.COOP_PLAYER` KDoc only** (review of #204, finding 8): today it says "one row per farmhand … The host is never stored: it is derived, and its rows use `playerId = \"\"`". After this ticket a renamed host is stored as a `host-<farmId>` row and read first (iOS `CoopRoster.players`, `CoopPlayers.swift:97-124`); the KDoc says so: the host is derived until renamed, then stored under `host-<farmId>`; its progress rows still use `playerId = ""`. No code line of the file changes.

## Out of scope

- Writes, the viewed-player flow, row deletion (ASV-405). Screens (ASV-406, 407). `farm/ProgressScope.kt` beyond the one KDoc (the table is complete).

**Files:** new `…/farm/{PlayerRecord,CoopRoster,CoopPlayerCount,ActivePlayerPreference}.kt`, `…/farm/ProgressScope.kt` (the `COOP_PLAYER` KDoc only); tests new `test/…/farm/{CoopRosterTest,CoopPlayerCountTest,ActivePlayerPreferenceTest}.kt`. About 400 lines.

## Acceptance criteria

- [x] `CoopRosterTest` ports by name: `testTheHostIDIsDerivedFromTheFarmUUID` (from the farm id), `testAnImportedFarmhandsIDIsDerivedFromItsMultiplayerID`, `testAFarmWithNoRosterRowsHasExactlyItsDerivedHost`, `testStoredHostAndFarmhandsReadHostFirstThenById`, `testARemovedFarmhandIsHiddenAndARemovedHostFallsBackToTheDerivedOne`, `testAFarmhandAloneStillReadsTheDerivedHostFirst`, `testAnUnreadableRowIsSkippedAndMissingKeysTakeDefaults`, `testTheRowTextIsSortedKeyJSONWithoutTheId` (exact text), `testTheReadIsBoundedByTheRowLimit`, `testTombstonesAndUnreadableRowsNeverUseUpTheCap`, `testTheStoredHostRowIsNeverDroppedByTheCap`, `testARowUnderTheHostIDReadsAsTheHost`, `testTheScanIsBoundedEvenWhenEveryRowIsATombstone`, `testTheWriteCheckForbidsASecondHostAndAFarmhandUnderTheHostID`, `testTheWriteCheckRefusesPastTheRowLimit`, `testTheActivePlayerIsDeviceLocalAndFallsBackToTheHost`, `testAnUnclassifiedDomainReadsSharedAndSaysSo`; and, adapted to Android's domain names, `testTheFarmProgressColumnsArePerPlayer` and `testAFarmhandsColumnRowsArePerPlayerUnderTheColumnNames` (iOS's columns `fishNames`, `eventIds`, `villagerEventIds` are Android's `TrackerDomains.FISH`, `COOKED_DISHES`, `VILLAGER_EVENT_IDS`, ASV-008: each `ProgressScope.PER_PLAYER`; `coopPlayer` shared; `friendshipHearts` per-player). `testNoWriteOrDailyResetClearsATombstone` moves to ASV-405, which adds the store's write guard it tests.
- [x] `CoopPlayerCountTest`: `showsStepper`, `playerCount` (above one, back to one, single), `canAdd` at 8.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Host record id `host-<farmId>`; host progress stays under `""`. | README decision 8. |
| The two iOS column tests are ported with Android's domain names, not iOS's (`fishNames` → `fish`). | Android stores the host's columns as tracker domains under ASV-008's names (`ProgressScope.kt` KDoc); the rule tested (per-player) is the same. |
| `CoopRoster.players` / `checkAdd` take the roster rows as a `Map<String, TrackerSlots>` (what `FarmStore.progress(farmId, "coopPlayer")` emits), not a store: pure, so ASV-405 calls them on a fresh read inside its lock. Rows are scanned in sorted id order (iOS's in-memory store's `textIDs` order the scan tests rely on). | Keeps this ticket write-free and lock-free; one Room-backed test (`theRosterReadsFromTheFarmStoresSharedRows`) shows the read over the real store. |
| `CoopRoster.isTombstoneDomain` lives here now (iOS has it in `CoopRoster`), unused until ASV-405's guard. | Saves ASV-405 an edit to this ticket's file. |
| The encoder is hand-written (no Moshi adapter): `"`, `\`, `/` and control characters escaped as Swift's `JSONEncoder` does (`\u00xx` lower-case for the rest below space); non-ASCII written raw. The decoder is a Moshi `JsonReader` that refuses a number where a string is expected and trailing data, as Swift's `JSONDecoder` does. | LANES rule 10 (Moshi does not escape `/`); tests pin the exact text, including `\/`. |
| `ActivePlayerPreference.set(farmId, id)` (the ticket's `set(id?)` with the farm it belongs to); `apply()`, not `commit()`. | The preference is per farm; an in-memory read sees `apply()` at once. |
| The scan-limit warning uses `java.util.logging`, not `android.util.Log`. | Runs in plain JVM tests too; iOS only `NSLog`s. |
| No lock or concurrency test in this ticket. | Nothing here writes or reads-then-writes; the roster writer and its race test are ASV-405's. |

## Close-out

- New `farm/PlayerRecord.kt`, `farm/CoopRoster.kt`, `farm/CoopPlayerCount.kt`, `farm/ActivePlayerPreference.kt`; `farm/ProgressScope.kt` changes only the `TrackerDomains.COOP_PLAYER` KDoc (host derived until renamed, then stored under `host-<farmId>`; its progress rows still `playerId = ""`).
- Tests: `CoopRosterTest` 20 (the 19 iOS names in the criteria, plus `theRosterReadsFromTheFarmStoresSharedRows` over Room), `CoopPlayerCountTest` 6, `ActivePlayerPreferenceTest` 5; all pass. Pinned bytes: `{"isHost":false,"name":"Ben","uniqueMultiplayerID":"42"}` and a `\/`-escaped name.
- `testNoWriteOrDailyResetClearsATombstone` left to ASV-405, as the criteria say.
- Validate command: see the PR body for its final lines.
