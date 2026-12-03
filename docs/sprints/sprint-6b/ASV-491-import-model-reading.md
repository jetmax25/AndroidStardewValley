# ASV-491: Port the Import from Save model's reading side: pick, read, preview or up to date, and the errors

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-479 (`SaveImportPreview.kt`), ASV-493 (`currentState`, the host whoever is viewed) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImportFeature/Sources/SaveImportFeature/SaveImportFeature.swift:14-60` (dependencies: the current farm's name for "Apply to …" and the bar's second line, `currentFarm`, `emptyFarm`, `mapping`, `knownPlayers`, `applyToCurrent`, `createFarm`); `SaveImportViewModel.swift` (phases 24-33: `intro`, `reading`, `failed(title, message)`, `preview`, `upToDate`, `applied(title, lines)`; texts 59-76: "Already up to date", "Choose Save Folder", "Create New Farm from Save", "Apply to “<farm>”"; per-category on/off and expand 82-112; `choose()` 114-123 and its picker seam; `handlePickerResult` 126-187: the read off the main thread, a generation counter so a newer pick replaces an older read, "Couldn't open that" 142; `parseOffMain` / `diffOffMain` 189-209; `show` 211-226; `message(for:)` 228-249: "Unsupported game version", "Not a save", "Damaged save", "Couldn't read the save"); tests `Packages/SaveImportFeature/Tests/SaveImportFeatureTests/SaveImportViewModelTests.swift` (the reading cases), `SaveImportExtendedPreviewTests.swift` (all five, through the model), the test bed `SaveImportTestBed.swift`.

## Scope

- New `…/saveimport/SaveImportModel.kt`, the reading half: the phases and texts above; per-category on/off and expand state; `choose()` asks the screen to open a picker (an `openPicker` event; ASV-486 owns the two Android pickers); `handlePicked(items)` calls ASV-488's `SaveImportItems.read(items)` off the main thread (`Dispatchers.IO`) behind `reading`, and a generation counter drops a stale read; a picker failure or an empty pick writes nothing. The preview diffs against the current farm (ASV-493 `currentState`, the host whoever is viewed) and keeps the empty-farm diff for "Create New Farm from Save"; `upToDate` when the diff is empty; the preview rows come from ASV-479's `SaveImportPreview.make`. Apply and create are injected suspend functions (`applyToCurrent`, `createFarm`, iOS's dependencies) declared here and used by ASV-492. A page model owned by the screen's `rememberCoroutineScope` (one screen, no group).
- New `test/…/saveimport/SaveImportTestBed.kt`: iOS's test bed (fake dependencies over the fixtures), shared with ASV-492 and ASV-487.

## Out of scope

- Apply, create, cancel, done and the applied texts (ASV-492). Farmhands and the Players card (ASV-487). The screen and pickers (ASV-486). "Open with" (not ported, README decision 2).

**Files:** new `…/saveimport/SaveImportModel.kt`; new `test/…/saveimport/{SaveImportModelTest,SaveImportTestBed}.kt`. About 550 lines (see Decisions).

## Acceptance criteria

- [ ] `SaveImportModelTest` ports these `SaveImportViewModelTests` cases by name: `testTheReadRunsOffTheMainThreadBehindAReadingState`, `testANewerPickReplacesAReadInFlight` (holds the first read on a latch, starts the second, releases the first; fails without the generation check, recorded), `testAPickedSaveShowsTheHeaderAndOneRowPerChangedCategory`, `testTheApplyButtonNamesTheCurrentFarm`, `testParserWarningsAreListed`, `testUnmappedEntriesReadAsNotTrackedYet`, `testASaveTheFarmMatchesIsAlreadyUpToDate`, `testA14SaveSaysUnsupportedGameVersion`, `testEveryReadErrorHasItsOwnMessage`, `testAPickerFailureAndAnEmptyPickWriteNothing`, `testTheHelpSheetListsEveryPlatformAndTheConsoleLimit`, `testChooseOpensThePickerWithoutTheSeam` (`choose()` emits `openPicker`), `testChooseWithTheSeamFeedsTheSameResultPath` (a test seam returning items goes through `handlePicked`, the path the pickers use).
- [ ] Same test ports every `SaveImportExtendedPreviewTests` case by name, through the model as iOS does: `testTheFiveAppliedCategoriesEachHaveARow`, `testWalnutsAndAchievementsAreInformationalRowsOnly`, `testInformationalRowsDoNotMakeASaveChangeAnything`, `testRemixedBundlesReadAsNotImportedYet`, `testMissingNewSectionsAreNamed`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The model is split into reading (this ticket) and applying (ASV-492); the words are ASV-479's. About 550 lines, a little over budget: the reading half of the view model about 190, thirteen view-model cases about 170, the five extended-preview cases 118 and the test bed about 100 iOS lines; the test bed and the extended-preview cases go through the reading path and do not split further. | Plan review of #204 (round 2, finding 3): split or re-budget explicitly. |
| (Planning) Not ported: `testTheFactoryReadsSharedURLsAtOnce` (the share-sheet entry, README decision 2); `SaveImportFeatureLocalizationTests` and `SaveImport`'s `SaveImportLocalizationTests` (string catalogs: D9, sprint 9); `SaveImportInfoPlistTests` (the "Open with" document types, not ported). | Recorded so every iOS save-import test has a home or a reason. |

## Close-out

(Implementer fills.)
