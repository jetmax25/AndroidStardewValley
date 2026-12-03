# ASV-478: Apply an import in one transaction, and record it

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-477, S6a-ASV-401 (farm create / select / delete), S6a-ASV-405 (`FarmStore.kt` order) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/SwiftData/SaveImportApplier.swift` (class doc 24-47: all or nothing, sets never toggles, no check-off hook, `ccRemix`/`ccRemixed` never written, friendship in the order spouse → hearts → dating so a new spouse's 14 hearts are within the cap, a roommate never set dating; `apply(_:categories:to:…)` 72-139: one save, `context.rollback()` on a throw at 134; context fields 101-110; the `saveImport` record 128-129; `applyFriendship` 203-216); `Packages/AppShell/Sources/AppShell/SaveImportMapping+Pipeline.swift:325-356` (`SaveImportTrackerWrites.apply`: crafting, shipped, secret notes, mastery, monster kills, set writes only); `Packages/FarmStorage/Sources/FarmStorage/SaveImportRecord.swift:6-35` (domain `saveImport`; entity ids `uniqueMultiplayerId` and `lastImportedAt`, the latter ISO-8601 via `ISO8601DateFormatter`); `AppShellCoordinator.swift:1528-1531` (`static func createFarm(from:…)`: a farm named after the save, of the save's type or Standard, the diff written to it, then made current; on a throw the added farm is deleted and nothing switches); tests `StardewValleyGuideTests/SaveImportApplierTests.swift`, `AppShellTests/SaveImportWiringTests.swift`, `AppShellTests/SaveImportExtendedMappingTests.swift` (`testTrackerWritesSetEachDomainAndNeverToggle`), `FarmStorageTests/SaveImportRecordTests.swift`.

## Scope

- New `…/saveimport/SaveImportApplier.kt`: `apply(diff, categories, farmId, uniqueMultiplayerId)` writes every selected category **in one Room transaction** (`TrackerProgressDao.inTransaction`, `database/TrackerProgressDao.kt:98-99`, with `writeSlots` 54-78 per row and `FarmDao.updateContext` for the context, same database): the context fields (date, type, route, remixed; never a `joja` or `ccRemixed` row, README decision 7), then the keyed rows of ASV-477 as set writes (completed true/false, the int for kills, the text for spouse / dating), friendship in iOS's order, then the record. A throw anywhere rolls back every write. Never a toggle, so no check-off path runs.
- New `…/saveimport/SaveImportRecord.kt`: domain `saveImport` (shared, already in `ProgressScope`'s table), ids `uniqueMultiplayerId` and `lastImportedAt` (ISO-8601 to the second, UTC, as `ISO8601DateFormatter`), the two readers; written on every apply.
- `farm/FarmStore.kt` (after S6a-405): `suspend fun applyImport(farmId, block: ImportWrites.() -> Unit)` running `block` on `io` inside the one transaction (an `ImportWrites` receiver exposing `setCompleted`, `setValue`, `setText`, `updateContext` for that farm), so `saveimport/` never touches the DAOs itself. A test-only seam lets a test make one write throw.
- `createFarm(header, diff, categories)`: through S6a-401's `FarmStore` create / select / delete: a farm named after the save's farm (the app's display rule adds " Farm"), of the save's type or Standard, the diff (against the empty farm) applied, then made current; on a throw the new farm is deleted and the current farm is unchanged.
- The import writes the host's rows (`ProgressScope.HOST`) whoever is viewed (iOS `currentSaveImportState`, `AppShellCoordinator.swift:1489-1497`).

## Out of scope

- Farmhands and roster rows (ASV-480; it extends this applier inside the same transaction). The screen (479). Perfection milestone re-baseline (S8). No feature progress file changes: the applier writes rows directly, so `PerfectionTrackers.kt`, `SecretNotesProgress.kt` and `SkillsProgress.kt` stay untouched (LANES allows them; this ticket does not need them).

**Files:** new `…/saveimport/{SaveImportApplier,SaveImportRecord}.kt`; `…/farm/FarmStore.kt` (`applyImport`); new `test/…/saveimport/{SaveImportApplierTest,SaveImportWiringTest,SaveImportRecordTest,SaveImportDiffTest}.kt`. About 500 lines.

## Acceptance criteria

- [ ] `SaveImportApplierTest` (`RoomTestDb`) ports `SaveImportApplierTests` by name: `testOnlyTheMuseumCategoryChangesOnlyMuseumRecords`, `testAThrowingSaveLeavesEveryTouchedModelUnchanged`, `testFifteenHundredPointsSetsSixHearts`, `testAMarriedStatusSetsTheSpouseBeforeFourteenHearts`, `testAnEngagedRoommateIsNeverSetDating`, `testAnEngagedKrobusSaveReimportsAsUpToDate`, `testApplyingTheSameSnapshotTwiceThenDiffingIsEmpty`, `testOnlyShippedSelectedChangesShippedOnlyAndFiresNoCheckOff`, `testARemixedSaveWritesNoRemixTrackerRows`, `testAnApplyFiresNoCheckOffHooks`, `testAnApplyRecordsTheMultiplayerIdAndImportTime`, `testCreateFarmReturnsAKeyThatSwitchToFarmMakesCurrent`, `testALostBookDoneInTheAppSurvivesAnImport`, `testAnApplyToAnotherFarmLeavesTheCurrentFarmAlone`, `testAnApplyToTheCurrentFarmPostsOneEditedChange` (on Android: the current farm's flow emits once for the apply).
- [ ] **All or nothing:** `aThrowOnTheLastWriteLeavesTheFarmAsItWas` makes the seam throw on the record write (the last), after context, fish and friendship rows were written in the block; every row and the context read back unchanged. Recorded in the close-out: with the transaction removed (writes outside `inTransaction`) the test fails.
- [ ] **Race:** `anApplyAndAScreenTickOnTwoThreadsEndInASerialOrder`: on two real threads (`Dispatchers.IO`), an apply that sets fish `(O)128` caught races `FishingModel`'s toggle of the same fish 200 times; every run ends in a state one of the two serial orders gives, and the apply's other rows are all present or all absent. Recorded how it fails with the transaction removed.
- [ ] `SaveImportWiringTest` ports `SaveImportWiringTests` by name where they are not UI: `testApplyWritesTheCurrentFarmThroughTheRawApplierWithNoCheckOff`, `testCreateFarmAddsTheSavesFarmWritesItThenSwitches`, `testAnUnknownFarmTypeCreatesAStandardFarm`, `testAThrowingApplyDoesNotSwitch`, `testTheFarmStateIsReadFromTheServicesAndTheTablesAreBundled`, `testSaveIdsAreNamedFromTheItemTable` (the share-sheet and Done/Cancel cases are ASV-479's or not ported, README decision 2); plus `testTrackerWritesSetEachDomainAndNeverToggle` from `SaveImportExtendedMappingTests`.
- [ ] `SaveImportRecordTest`: `testTheDomainAndIdsKeepTheirRawValues` (`saveImport`, `uniqueMultiplayerId`, `lastImportedAt`; `ProgressScope.of("saveImport") == SHARED`), `testTheRecordReadsBackPerFarm`.
- [ ] `SaveImportDiffTest` (fixtures, end to end) ports `SaveImportDiffTests` by name: `testThePCFixtureAgainstAnEmptyFarm`, `testThePCFixturesExtendedCategoriesAgainstAnEmptyFarm`, `testThePCFixtureImportedTwiceIsEmpty`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The race test uses the fish toggle, a single-row `writeSlots` transaction. A kill-goal **step** (`EradicationProgress.step`, a read then a write under a per-instance `Mutex`, `monsters/EradicationProgress.kt:29, 62`) is not one transaction, so an import landing between its read and write is overwritten by the step; that is a pre-existing per-instance lock (LANES rule 2) outside this ticket's files: recorded as a follow-up, not fixed here. | One owner per file; the import itself is atomic. |

## Close-out

(Implementer fills.)
