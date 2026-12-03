# ASV-494: Type the save-import record: its domain, ids and time format

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/FarmStorage/Sources/FarmStorage/SaveImportRecord.swift:6-35` (domain `saveImport`; entity ids `uniqueMultiplayerId` and `lastImportedAt` at 17-18, the latter ISO-8601 via `ISO8601DateFormatter`; nothing in iOS app code reads it, README decision 6); tests `Packages/FarmStorage/Tests/FarmStorageTests/SaveImportRecordTests.swift`.

## Scope

- New `…/saveimport/SaveImportRecord.kt`: the domain (`saveImport`, shared, already in `ProgressScope`'s table), the two entity ids, the time format (ISO-8601 to the second, UTC, as `ISO8601DateFormatter`), and readers over `FarmStore` (`uniqueMultiplayerId(farmId)`, `lastImportedAt(farmId)`). ASV-478 writes the two rows inside the import's transaction.

## Out of scope

- Writing it on an apply (ASV-478, `testAnApplyRecordsTheMultiplayerIdAndImportTime`).

**Files:** new `…/saveimport/SaveImportRecord.kt`; new `test/…/saveimport/SaveImportRecordTest.kt`. About 120 lines.

## Acceptance criteria

- [ ] `SaveImportRecordTest`: `testTheDomainAndIdsKeepTheirRawValues` (`saveImport`, `uniqueMultiplayerId`, `lastImportedAt`; `ProgressScope.of("saveImport") == SHARED`), `testTheRecordReadsBackPerFarm`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from the applier (ASV-478) so that ticket's budget holds; it has no dependency and can run on day one. | Plan review of #204 (round 2, finding 3). |

## Close-out

(Implementer fills.)
