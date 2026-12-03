# ASV-478: Apply an import in one transaction under the farm's write lock, and record it

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-477, S6a-ASV-401 (`FarmStore.updateContext(farmId) { … }` and its per-farm write lock), S6a-ASV-405 (`FarmStore.kt` order) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/SwiftData/SaveImportApplier.swift` (class doc 24-47: all or nothing, sets never toggles, no check-off hook, `ccRemix`/`ccRemixed` never written, friendship in the order spouse → hearts → dating so a new spouse's 14 hearts are within the cap, a roommate never set dating; `apply(_:categories:to:…)` 72-139: one save, `context.rollback()` on a throw at 134; context fields 101-110; the `saveImport` record 128-129; `applyFriendship` 203-216); `Packages/FarmStorage/Sources/FarmStorage/SaveImportRecord.swift:6-35` (domain `saveImport`; entity ids `uniqueMultiplayerId` and `lastImportedAt`, the latter ISO-8601 via `ISO8601DateFormatter`); tests `StardewValleyGuideTests/SaveImportApplierTests.swift`, `FarmStorageTests/SaveImportRecordTests.swift`.

## Scope

- `…/farm/FarmStore.kt` (after S6a-405): `suspend fun applyImport(farmId, block: ImportWrites.() -> Unit)`. It takes **S6a-ASV-401's process-wide per-farm write lock** (the one `updateContext(farmId) { ctx -> … }`, Next day and the co-op player count use), then runs `block` on `io` inside one `TrackerProgressDao.inTransaction` (`database/TrackerProgressDao.kt:98-99`; rows through `writeSlots` 54-78). `ImportWrites` exposes `setCompleted`, `setValue`, `setText` and `updateContext { ctx -> … }`, whose `ctx` is a **fresh read inside the lock and transaction**, never the context the preview showed. So a Farm Settings step, Next day or a roster add either lands wholly before or wholly after an import. A test-only seam lets a test make one write throw. `saveimport/` never touches the DAOs itself.
- New `…/saveimport/SaveImportApplier.kt`: `apply(diff, categories, farmId, uniqueMultiplayerId)` writes every selected category through `applyImport`: the context fields (date, type, route, remixed; never a `joja` or `ccRemixed` row, README decision 7), then the Community Center, museum, fish and cooking rows of ASV-477's keys as set writes, then friendship in iOS's order (spouse → hearts → dating), then the record. Never a toggle, so no check-off path runs. The crafting, shipped, secret note, mastery and kill writes are ASV-485's (they extend `apply` after this ticket).
- New `…/saveimport/SaveImportRecord.kt`: domain `saveImport` (shared, already in `ProgressScope`'s table), ids `uniqueMultiplayerId` and `lastImportedAt` (ISO-8601 to the second, UTC, as `ISO8601DateFormatter`), the two readers; written on every apply.
- The import writes the host's rows (`ProgressScope.HOST`) whoever is viewed (iOS `currentSaveImportState`, `AppShellCoordinator.swift:1489-1497`).

## Out of scope

- The tracker-category writes, `createFarm` and the wiring tests (ASV-485). Farmhands and roster rows (ASV-480). The screen (479, 486). Perfection milestone re-baseline (S8). No feature progress file changes: the applier writes rows directly.

**Files:** new `…/saveimport/{SaveImportApplier,SaveImportRecord}.kt`; `…/farm/FarmStore.kt` (`applyImport`); new `test/…/saveimport/{SaveImportApplierTest,SaveImportRecordTest}.kt`. About 480 lines.

## Acceptance criteria

- [ ] `SaveImportApplierTest` (`RoomTestDb`) ports these `SaveImportApplierTests` cases by name: `testOnlyTheMuseumCategoryChangesOnlyMuseumRecords`, `testAThrowingSaveLeavesEveryTouchedModelUnchanged`, `testFifteenHundredPointsSetsSixHearts`, `testAMarriedStatusSetsTheSpouseBeforeFourteenHearts`, `testAnEngagedRoommateIsNeverSetDating`, `testAnEngagedKrobusSaveReimportsAsUpToDate`, `testApplyingTheSameSnapshotTwiceThenDiffingIsEmpty`, `testARemixedSaveWritesNoRemixTrackerRows`, `testAnApplyRecordsTheMultiplayerIdAndImportTime`, `testALostBookDoneInTheAppSurvivesAnImport`.
- [ ] **All or nothing:** `aThrowOnTheLastWriteLeavesTheFarmAsItWas`: the seam throws on the record write (the last), after the context, fish and friendship rows were written in the block; every row and the context read back unchanged. The close-out records that with the transaction removed (writes outside `inTransaction`) the test fails.
- [ ] **Row race:** `anApplyAndAScreenTickOnTwoThreadsEndInASerialOrder`: on two real threads (`Dispatchers.IO`), an apply that sets fish `(O)128` caught races `FishingModel`'s toggle of the same fish 200 times; every run ends in a state one of the two serial orders gives, and the apply's other rows are all present or all absent. Recorded how it fails with the transaction removed.
- [ ] **Context race (deterministic):** `aSettingsStepDuringAnImportKeepsBoth`: a test gate pauses the apply inside `applyImport` after its context read; a Farm Settings day step (`FarmStore.updateContext(farmId) { it.copy(day = it.day + 1) }`) is started on another thread and the gate released; the end state is the import's date then the step applied to it (the step waited for the lock). With `applyImport` not taking the per-farm lock, the step lands inside the import and one write is lost: the test fails (recorded).
- [ ] `SaveImportRecordTest`: `testTheDomainAndIdsKeepTheirRawValues` (`saveImport`, `uniqueMultiplayerId`, `lastImportedAt`; `ProgressScope.of("saveImport") == SHARED`), `testTheRecordReadsBackPerFarm`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The whole apply holds S6a-ASV-401's per-farm write lock and reads the context fresh inside it. | Plan review of #204 (finding 3): Farm Settings, Next day, the co-op player count and the import all rewrite the farm row; one lock, one fresh read. |
| (Planning) The import writes kill counts as rows inside its transaction, not through `EradicationProgress` (whose lock S6a-ASV-445 makes process-wide). A kill step racing an import can still overwrite the import's count; the next import restores it (save is truth). | One transaction for the whole apply; sprint-6b README decision 11. |
| (Planning) Split from ASV-485 (tracker writes, `createFarm`, wiring) for size. | Plan review of #204 (finding 10): about 1,050 lines in one ticket. |

## Close-out

(Implementer fills.)
