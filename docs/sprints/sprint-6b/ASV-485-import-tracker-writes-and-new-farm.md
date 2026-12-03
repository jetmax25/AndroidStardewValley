# ASV-485: Write the crafting, shipping, note, mastery and kill categories, and create a farm from a save

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-478 (`SaveImportApplier.kt`), S6a-ASV-401 (farm create / select / delete) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/SaveImportMapping+Pipeline.swift:325-356` (`SaveImportTrackerWrites.apply`: crafting learned and crafted, shipped, secret notes, mastery, monster kills; set writes only, never a toggle); `AppShellCoordinator.swift:1528-1531` (`static func createFarm(from:…)`: a farm named after the save, of the save's type or Standard, the diff written to it, then made current; on a throw the added farm is deleted and nothing switches); `StardewValleyGuide/StardewValleyGuide/SwiftData/SaveImportApplier.swift:72-139`; tests `AppShellTests/SaveImportWiringTests.swift`, `AppShellTests/SaveImportExtendedMappingTests.swift` (`testTrackerWritesSetEachDomainAndNeverToggle`), `StardewValleyGuideTests/SaveImportApplierTests.swift` (the cases below), `StardewValleyGuideTests/SaveImportDiffTests.swift`.

## Scope

- `…/saveimport/SaveImportApplier.kt` (after ASV-478): the crafting (`craftingLearned`, `crafting`), shipped, secret note (`secretNote`, never `secretNoteSolved`), mastery and `eradication` kill writes (kills only, never `claimed.*`), as set writes inside the same `applyImport` transaction.
- New `…/saveimport/SaveImportFarmCreator.kt`: `createFarm(header, diff, categories)` through S6a-401's `FarmStore` create / select / delete: a farm named after the save's farm (the app's display rule adds " Farm"), of the save's type or Standard, the diff against the empty farm applied, then made current; on a throw the new farm is deleted and the current farm is unchanged.

## Out of scope

- Farmhands (ASV-480). The screen (479, 486).

**Files:** `…/saveimport/SaveImportApplier.kt`; new `…/saveimport/SaveImportFarmCreator.kt`; `test/…/saveimport/SaveImportApplierTest.kt` (after ASV-478); new `test/…/saveimport/{SaveImportWiringTest,SaveImportDiffTest}.kt`. About 450 lines.

## Acceptance criteria

- [ ] `SaveImportApplierTest` adds the remaining `SaveImportApplierTests` cases by name: `testOnlyShippedSelectedChangesShippedOnlyAndFiresNoCheckOff`, `testAnApplyFiresNoCheckOffHooks`, `testCreateFarmReturnsAKeyThatSwitchToFarmMakesCurrent`, `testAnApplyToAnotherFarmLeavesTheCurrentFarmAlone`, `testAnApplyToTheCurrentFarmPostsOneEditedChange` (on Android: the current farm's flow emits once for the apply). With ASV-478 every one of the 15 cases is ported.
- [ ] `SaveImportWiringTest` ports `SaveImportWiringTests` by name where they are not UI: `testApplyWritesTheCurrentFarmThroughTheRawApplierWithNoCheckOff`, `testCreateFarmAddsTheSavesFarmWritesItThenSwitches`, `testAnUnknownFarmTypeCreatesAStandardFarm`, `testAThrowingApplyDoesNotSwitch`, `testTheFarmStateIsReadFromTheServicesAndTheTablesAreBundled`, `testSaveIdsAreNamedFromTheItemTable`; plus `testTrackerWritesSetEachDomainAndNeverToggle` from `SaveImportExtendedMappingTests`. `testDoneAndCancelLeaveTheScreen` is ASV-486's; `testTheShareSheetEntryOpensTheScreenOnTheFarmTab` is not ported (README decision 2: no "Open with").
- [ ] `SaveImportDiffTest` (fixtures, end to end) ports `SaveImportDiffTests` by name: `testThePCFixtureAgainstAnEmptyFarm`, `testThePCFixturesExtendedCategoriesAgainstAnEmptyFarm`, `testThePCFixtureImportedTwiceIsEmpty`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
