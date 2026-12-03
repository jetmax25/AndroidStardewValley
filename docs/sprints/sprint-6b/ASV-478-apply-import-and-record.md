# ASV-478: Apply an import in one transaction

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-493 (`currentState`, for the re-diff tests), ASV-494 (the record's ids and format), ASV-495 (`FarmStore.applyImport`, `ImportWrites`: the transaction and the guarded writes) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/SwiftData/SaveImportApplier.swift` (class doc 24-47: all or nothing, sets never toggles, no check-off hook, `ccRemix`/`ccRemixed` never written, friendship in the order spouse → hearts → dating so a new spouse's 14 hearts are within the cap, a roommate never set dating; `apply(_:categories:to:…)` 72-139: one save, `context.rollback()` on a throw at 134; context fields 101-110; the `saveImport` record 128-129; `applyFriendship` 203-216); the staged store's writes keep the roster tombstone (`StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:237, 241`, the same `TrackerProgress.swift:222-229` rule S6a-ASV-405 ports into `FarmStore`'s write); `Packages/FarmStorage/Sources/FarmStorage/SaveImportRecord.swift:6-35` (domain `saveImport`; entity ids `uniqueMultiplayerId` and `lastImportedAt`, the latter ISO-8601 via `ISO8601DateFormatter`); tests `StardewValleyGuide/StardewValleyGuideTests/SaveImportApplierTests.swift`, `Packages/FarmStorage/Tests/FarmStorageTests/SaveImportRecordTests.swift`.

## Scope

- Every write goes through ASV-495's `FarmStore.applyImport(farmId) { … }`: one `TrackerProgressDao.inTransaction`, the context through `ImportWrites.updateContext` (S6a-ASV-401's `updateContextAtomically` joined as a nested transaction, `ctx` read fresh inside), rows through the tombstone-guarded writers. This ticket adds no transaction, lock or DAO code of its own.
- New `…/saveimport/SaveImportApplier.kt`: `apply(diff, categories, farmId, uniqueMultiplayerId)` writes every selected category through `applyImport`: the context fields (date, type, route, remixed; never a `joja` or `ccRemixed` row, README decision 7), then the Community Center, museum, fish and cooking rows of ASV-477's keys as set writes, then friendship in iOS's order (spouse → hearts → dating), then the `saveImport` record (ASV-494's ids and ISO-8601 format, written through `ImportWrites.setText`). Never a toggle, so no check-off path runs. The crafting, shipped, secret note, mastery and kill writes are ASV-485's (they extend `apply` after this ticket).
- The import writes the host's rows (`ProgressScope.HOST`) whoever is viewed (iOS `currentSaveImportState`, `AppShellCoordinator.swift:1489-1497`).

## Out of scope

- `FarmStore.applyImport`, `ImportWrites` and the transaction, race and tombstone tests (ASV-495). The `saveImport` record's type, readers and its own tests (ASV-494). The tracker-category writes, `createFarm` and the wiring tests (ASV-485). Farmhands and roster rows (ASV-480). The model and screen (479, 491, 492, 486). Perfection milestone re-baseline (S8). No feature progress file changes: the applier writes rows directly.

**Files:** new `…/saveimport/SaveImportApplier.kt`; new `test/…/saveimport/SaveImportApplierTest.kt`. About 500 lines (see Decisions).

## Acceptance criteria

- [ ] `SaveImportApplierTest` (`RoomTestDb`) ports these `SaveImportApplierTests` cases by name: `testOnlyTheMuseumCategoryChangesOnlyMuseumRecords`, `testAThrowingSaveLeavesEveryTouchedModelUnchanged`, `testFifteenHundredPointsSetsSixHearts`, `testAMarriedStatusSetsTheSpouseBeforeFourteenHearts`, `testAnEngagedRoommateIsNeverSetDating`, `testAnEngagedKrobusSaveReimportsAsUpToDate`, `testApplyingTheSameSnapshotTwiceThenDiffingIsEmpty`, `testARemixedSaveWritesNoRemixTrackerRows`, `testALostBookDoneInTheAppSurvivesAnImport`, `testAnApplyRecordsTheMultiplayerIdAndImportTime`.
- [ ] `testAThrowingSaveLeavesEveryTouchedModelUnchanged` drives the real applier through ASV-495's throw seam: a throw on the record write (the apply's last) leaves every category and the context unchanged.
- [ ] Validate command green.
- [ ] Every race test in this ticket runs its writers on two real threads: `Dispatchers.IO`, or a `FarmStore` / database the test builds itself; never on `RoomTestDb.io`, which is one thread (`RoomTestDb.kt` about lines 48–71) and would queue the second writer behind the first, hiding the race (sprint-6a LANES rule 2).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The transaction, the guarded writes and their four race and guard tests are ASV-495; this ticket is the applier over them. | Plan review of #204 (round 3, finding 3). |
| (Planning) The import writes kill counts as rows inside its transaction, not through `EradicationProgress`'s process-wide lock (S6a-ASV-445). A kill step that read before the import and writes after it can still overwrite the import's count; the next import restores it (save is truth). | One transaction for the whole apply; sprint-6b README decision 11. |
| (Planning) About 500 lines: the applier without farmhands (about 197 iOS lines), `SaveImportApplierTests` helpers (128) and the ten cases above (about 173). | Plan review of #204 (round 3, finding 3): `applyImport` and its seam tests moved to ASV-495. |

## Close-out

(Implementer fills.)
