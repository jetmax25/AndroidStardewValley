# ASV-478: Apply an import in one transaction

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-493 (`currentState`, for the re-diff tests), ASV-494 (the record's ids and format), S6a-ASV-401 (`FarmDao.updateContextAtomically`, the farm row's one write path), S6a-ASV-405 (`FarmStore.kt` order; the tombstone guard in `FarmStore`'s write) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/SwiftData/SaveImportApplier.swift` (class doc 24-47: all or nothing, sets never toggles, no check-off hook, `ccRemix`/`ccRemixed` never written, friendship in the order spouse → hearts → dating so a new spouse's 14 hearts are within the cap, a roommate never set dating; `apply(_:categories:to:…)` 72-139: one save, `context.rollback()` on a throw at 134; context fields 101-110; the `saveImport` record 128-129; `applyFriendship` 203-216); the staged store's writes keep the roster tombstone (`StardewValleyGuide/StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:237, 241`, the same `TrackerProgress.swift:222-229` rule S6a-ASV-405 ports into `FarmStore`'s write); `Packages/FarmStorage/Sources/FarmStorage/SaveImportRecord.swift:6-35` (domain `saveImport`; entity ids `uniqueMultiplayerId` and `lastImportedAt`, the latter ISO-8601 via `ISO8601DateFormatter`); tests `StardewValleyGuide/StardewValleyGuideTests/SaveImportApplierTests.swift`, `Packages/FarmStorage/Tests/FarmStorageTests/SaveImportRecordTests.swift`.

## Scope

- `…/farm/FarmStore.kt` (after S6a-405): `suspend fun applyImport(farmId, block: ImportWrites.() -> Unit)` runs `block` on `io` inside **one `TrackerProgressDao.inTransaction`** (`database/TrackerProgressDao.kt` about 98-99; rows through `writeSlots` about 54-78). `ImportWrites` exposes `setCompleted`, `setValue`, `setText` and `updateContext { ctx -> … }`:
  - `updateContext` calls S6a-ASV-401's `FarmDao.updateContextAtomically` **inside** the open transaction, so it joins it as a nested transaction and its `ctx` is read fresh on the transaction's connection, never the context the preview showed. Room has one writer connection, so while the import's transaction is open every other farm-row write (a Farm Settings step, Next day, the co-op player count, all `updateContextAtomically`) and every other tracker write (`writeSlots`) waits for it: each lands wholly before or wholly after the import. There is no separate lock (S6a-ASV-401's Decisions: a Room `@Transaction`, not a `Mutex`).
  - The three row writers go through the same guarded write as `FarmStore`'s private `write` (the `writeSlots` change lambda that keeps a `coopPlayer` tombstone, S6a-ASV-405), so an import can never clear a removed player's tombstone, as iOS's staged store keeps it (`SDTrackerProgressService.swift:237, 241`).
  - A test-only seam lets a test make one write throw, and a test gate can pause the block at a named point.
  - `saveimport/` never touches the DAOs itself.
- New `…/saveimport/SaveImportApplier.kt`: `apply(diff, categories, farmId, uniqueMultiplayerId)` writes every selected category through `applyImport`: the context fields (date, type, route, remixed; never a `joja` or `ccRemixed` row, README decision 7), then the Community Center, museum, fish and cooking rows of ASV-477's keys as set writes, then friendship in iOS's order (spouse → hearts → dating), then the `saveImport` record (ASV-494's ids and ISO-8601 format, written through `ImportWrites.setText`). Never a toggle, so no check-off path runs. The crafting, shipped, secret note, mastery and kill writes are ASV-485's (they extend `apply` after this ticket).
- The import writes the host's rows (`ProgressScope.HOST`) whoever is viewed (iOS `currentSaveImportState`, `AppShellCoordinator.swift:1489-1497`).

## Out of scope

- The `saveImport` record's type, readers and its own tests (ASV-494). The tracker-category writes, `createFarm` and the wiring tests (ASV-485). Farmhands and roster rows (ASV-480). The model and screen (479, 491, 492, 486). Perfection milestone re-baseline (S8). No feature progress file changes: the applier writes rows directly.

**Files:** new `…/saveimport/SaveImportApplier.kt`; `…/farm/FarmStore.kt` (`applyImport`, `ImportWrites`); new `test/…/saveimport/SaveImportApplierTest.kt`. About 600 lines (see Decisions).

## Acceptance criteria

- [ ] `SaveImportApplierTest` (`RoomTestDb`) ports these `SaveImportApplierTests` cases by name: `testOnlyTheMuseumCategoryChangesOnlyMuseumRecords`, `testAThrowingSaveLeavesEveryTouchedModelUnchanged`, `testFifteenHundredPointsSetsSixHearts`, `testAMarriedStatusSetsTheSpouseBeforeFourteenHearts`, `testAnEngagedRoommateIsNeverSetDating`, `testAnEngagedKrobusSaveReimportsAsUpToDate`, `testApplyingTheSameSnapshotTwiceThenDiffingIsEmpty`, `testARemixedSaveWritesNoRemixTrackerRows`, `testALostBookDoneInTheAppSurvivesAnImport`, `testAnApplyRecordsTheMultiplayerIdAndImportTime`.
- [ ] **All or nothing:** `aThrowOnTheLastWriteLeavesTheFarmAsItWas`: the seam throws on the last write of the block, after the context, fish and friendship rows were written; every row and the context read back unchanged. The close-out records that with the block run outside `inTransaction` the test fails.
- [ ] **Row race:** `anApplyAndAScreenTickOnTwoThreadsEndInASerialOrder`: a gate pauses the apply inside its transaction after it set fish `(O)128` caught; `FishingModel`'s toggle of the same fish is started on another thread (`Dispatchers.IO`) and the gate released; the end state is one a serial order gives (the toggle ran after the apply committed), and the apply's other rows are all present. Recorded how it fails with the block run outside `inTransaction` (the toggle lands between two of the apply's writes).
- [ ] **Context race (deterministic):** `aSettingsStepDuringAnImportKeepsBoth`: a test gate pauses the apply right after it has read the context it will write (in the real code that read is inside the transaction, through `updateContextAtomically`). A Farm Settings day step (`FarmStore.updateContext(farmId) { it.copy(day = it.day + 1) }`) is started on a second real thread; the test waits up to 2 s for the step to finish, then releases the gate. Real code: the step cannot finish while the import's transaction is open (Room's single writer), so it runs after the commit; the end state is the import's date with the step applied to it. Mutation that must fail: the import writes the context from a read taken **before** `inTransaction` opens, with the gate between that read and the transaction: the step finishes in the gap and the import's write overwrites its day. Recorded.
- [ ] **Tombstone:** `anImportNeverClearsARemovedPlayersTombstone`: a `coopPlayer` row tombstoned by S6a-405's `removePlayer`, then an apply whose block `setCompleted(false)` / `setText` on that row through `ImportWrites`: the row stays tombstoned. Fails when `ImportWrites` writes with a plain `writeSlots` change (recorded).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The whole apply is one `inTransaction`; its context write joins it through `FarmDao.updateContextAtomically`, read fresh inside. Room's single writer serialises it against every other farm-row and tracker write; no `Mutex`. | Plan review of #204 (round 2, finding 1): S6a-ASV-401 makes the farm row's write a Room `@Transaction`, not a lock. |
| (Planning) `ImportWrites` use the tombstone-guarded write. | Plan review of #204 (round 2): iOS's staged store keeps the tombstone (`SDTrackerProgressService.swift:237, 241`). |
| (Planning) The import writes kill counts as rows inside its transaction, not through `EradicationProgress`'s process-wide lock (S6a-ASV-445). A kill step that read before the import and writes after it can still overwrite the import's count; the next import restores it (save is truth). | One transaction for the whole apply; sprint-6b README decision 11. |
| (Planning) About 600 lines, over the 500 budget, kept as one ticket: `applyImport`, the core applier and its three race tests are one seam (the race tests need the applier's writes; the applier needs the transaction). The record (ASV-494) and the tracker categories (ASV-485) were split off. iOS it ports: the applier without farmhands about 190 lines, `SaveImportApplierTests` helpers 129 and nine cases about 160. | Plan review of #204 (round 2, finding 3): split or re-budget explicitly. |

## Close-out

(Implementer fills.)
