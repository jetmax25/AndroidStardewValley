# ASV-492: Port the Import from Save model's applying side: apply, create a farm, cancel and done

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-491 (`SaveImportModel.kt`, `SaveImportModelTest.kt`, the test bed) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImportFeature/Sources/SaveImportFeature/SaveImportViewModel.swift` (`applyToCurrentFarm` 251-265: the selected categories through the injected `applyToCurrent`, "Imported into “<farm>”" 263, "Nothing was imported" 258 with "Your farm couldn't be saved. Try again."; `createNewFarm` 267-283: the empty-farm diff through `createFarm`, "Created “<farmName>”" or "The new farm couldn't be saved…"; `cancel` 285-288, `done` 290-293); tests `Packages/SaveImportFeature/Tests/SaveImportFeatureTests/SaveImportViewModelTests.swift` (the applying cases), `SaveImportExtendedPreviewTests.swift` (all five cases).

## Scope

- `…/saveimport/SaveImportModel.kt` (after ASV-491), the applying half: apply with the categories turned on (`applyToCurrent`, injected), create from the empty-farm diff (`createFarm`, injected), the `applied(title, lines)` phase with iOS's words, a failed apply or create → "Nothing was imported" with iOS's message, Cancel and Done end the screen with nothing written. The injected functions are wired to ASV-478/485's applier and `createFarm` by the screen ticket (ASV-486).

## Out of scope

- The Players card and farmhand switches (ASV-487). The real applier (ASV-478, 485).

**Files:** `…/saveimport/SaveImportModel.kt`, `test/…/saveimport/SaveImportModelTest.kt` (both after ASV-491). About 370 lines.

## Acceptance criteria

- [ ] `SaveImportModelTest` ports these `SaveImportViewModelTests` cases by name: `testTurningMuseumOffAppliesEveryOtherCategory`, `testAFailedApplyShowsThatNothingWasImported`, `testCreateNewFarmDiffsAgainstAnEmptyFarm`, `testCancelWritesNothingAndLeaves`, `testApplyingThenPickingTheSameSaveIsAlreadyUpToDate`.
- [ ] Same test ports every `SaveImportExtendedPreviewTests` case by name, through the model as iOS does (over ASV-491's test bed): `testTheFiveAppliedCategoriesEachHaveARow`, `testWalnutsAndAchievementsAreInformationalRowsOnly`, `testInformationalRowsDoNotMakeASaveChangeAnything`, `testRemixedBundlesReadAsNotImportedYet`, `testMissingNewSectionsAreNamed` (moved here from ASV-491).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from the reading half (ASV-491). About 320 iOS lines: the view model's applying functions about 45, five cases about 100, their bed setup, and the five `SaveImportExtendedPreviewTests` cases (118, moved from ASV-491). | Plan review of #204 (round 2 and round 3, finding 3). |

## Close-out

(Implementer fills.)
