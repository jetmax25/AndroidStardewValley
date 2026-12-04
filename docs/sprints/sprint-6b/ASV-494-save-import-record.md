# ASV-494: Type the save-import record: its domain, ids and time format

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/SaveImportRecord.swift:6-35` (domain `saveImport`; entity ids `uniqueMultiplayerId` and `lastImportedAt` at 17-18, the latter ISO-8601 via `ISO8601DateFormatter`; nothing in iOS app code reads it, README decision 6); tests `Packages/FarmStorage/Tests/FarmStorageTests/SaveImportRecordTests.swift`.

## Scope

- New `…/saveimport/SaveImportRecord.kt`: the domain (`saveImport`, shared, already in `ProgressScope`'s table), the two entity ids, the time format (ISO-8601 to the second, UTC, as `ISO8601DateFormatter`), and readers over `FarmStore` (`uniqueMultiplayerId(farmId)`, `lastImportedAt(farmId)`). ASV-478 writes the two rows inside the import's transaction.

## Out of scope

- Writing it on an apply (ASV-478, `testAnApplyRecordsTheMultiplayerIdAndImportTime`).

**Files:** new `…/saveimport/SaveImportRecord.kt`; new `test/…/saveimport/SaveImportRecordTest.kt`. About 120 lines.

## Acceptance criteria

- [x] `SaveImportRecordTest`: `testTheDomainAndIdsKeepTheirRawValues` (`saveImport`, `uniqueMultiplayerId`, `lastImportedAt`; `ProgressScope.of("saveImport") == SHARED`), `testTheRecordReadsBackPerFarm`.
- [x] Validate command green (`SaveImportRecordTest` 3/3, `lintDebug`, 4 GB heap).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from the applier (ASV-478) so that ticket's budget holds; it has no dependency and can run on day one. | Plan review of #204 (round 2, finding 3). |
| (Implementer) `SaveImportRecord` is a class over `FarmStore` (readers `uniqueMultiplayerId(farmId)`, `lastImportedAt(farmId)`) with the domain, ids and `timestamp` / `parseTimestamp` in its companion. | The ticket names the readers by farm id; ASV-478 writes the rows itself through the import transaction. |
| (Implementer) The two rows are plain text, not JSON, so `IosJson.quote` is not used: the stored bytes are the id string and `ISO8601DateFormatter`'s text. | iOS stores both with `setText` directly (`SaveImportRecord.swift`). |
| (Implementer) The time is `uuuu-MM-dd'T'HH:mm:ssXXX` in UTC, fractions dropped; reading accepts `Z` or `±hh:mm` and refuses fractional seconds. | `ISO8601DateFormatter`'s default `.withInternetDateTime`. |
| (Implementer) Added Android-only `testTheTimestampMatchesIso8601DateFormatter` beside the two ported tests. | Pins the second precision and the refusals the port must keep. |

## Close-out

Done. New `…/saveimport/SaveImportRecord.kt` (`SaveImportRecord`: `DOMAIN`, `UNIQUE_MULTIPLAYER_ID`, `LAST_IMPORTED_AT`, `timestamp`, `parseTimestamp`, readers over `FarmStore`) and `test/…/saveimport/SaveImportRecordTest.kt` (iOS `testTheDomainAndIdsKeepTheirRawValues`, `testTheRecordReadsBackPerFarm` by name, plus `testTheTimestampMatchesIso8601DateFormatter`). The stored text `2023-11-14T22:13:20Z` (and `-571`) is pinned by reading the raw row. `ProgressScope.kt` already listed `saveImport` as shared; not edited. No lock or read-modify-write, so no race test.
