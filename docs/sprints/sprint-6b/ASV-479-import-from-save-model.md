# ASV-479: Port the Import from Save model and its preview words

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-477 (mapping, current state; ASV-474 items rule under it) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImportFeature/Sources/SaveImportFeature/SaveImportFeature.swift:14-60` (dependencies: the current farm's name for "Apply to …" and the bar's second line, `currentFarm`, `emptyFarm`, `mapping`, `knownPlayers`, `applyToCurrent`, `createFarm`); `SaveImportViewModel.swift` (phases 24-33: `intro`, `reading`, `failed(title, message)`, `preview`, `upToDate`, `applied(title, lines)`; `isPickerPresented` 41; texts 59-76: "Already up to date", "Choose Save Folder", "Create New Farm from Save", "Apply to “<farm>”"; `choose()` 114-123 and its picker seam; `handlePickerResult` 126-187: the read off the main thread, a generation counter so a newer pick replaces an older read; "Couldn't open that" 142; error titles and messages 230-254: "Unsupported game version", "Not a save", "Damaged save", "Couldn't read the save"; "Nothing was imported" 258; "Imported into “<farm>”" 263); `SaveImportPreview.swift` (fact rows, one toggle row per changed category with "Show N changes (X)" / "Hide changes (X)", information rows for walnuts and achievements, warnings, "Not tracked by the app yet"); `SaveImportHelp.swift` (the help text: "Where are my saves?", every platform's folder, the consoles line); tests `SaveImportViewModelTests.swift`, `SaveImportExtendedPreviewTests.swift`.

## Scope

- New `…/saveimport/SaveImportModel.kt`: the phases and texts above. `choose()` asks the screen to open the picker (an `openPicker` event; ASV-486 owns the two Android pickers); `handlePicked(items)` (a picked folder or picked files, as ASV-474's items rule takes them) reads off the main thread (`Dispatchers.IO`) behind `reading`, and a generation counter drops a stale read; a picker failure or an empty pick writes nothing. The preview diffs against the current farm (ASV-477 `currentState`, the host whoever is viewed) and keeps the empty-farm diff for "Create New Farm from Save"; `upToDate` when the diff is empty; per-category on/off; apply and create are **injected suspend functions** (`applyToCurrent`, `createFarm`, as iOS's dependencies), so this ticket does not wait for the applier; a failed apply → "Nothing was imported"; Cancel and Done end the screen. A page model owned by the screen's `rememberCoroutineScope` (one screen, no group).
- New `…/saveimport/SaveImportPreview.kt`: the row words and the help text (iOS strings verbatim, the help's Android paragraph included as iOS writes it: alpha fence, no copy edits).

## Out of scope

- The screen, help sheet, pickers and route (ASV-486). Farmhands and the Players card (ASV-480, ASV-487). "Open with" (not ported, README decision 2).

**Files:** new `…/saveimport/{SaveImportModel,SaveImportPreview}.kt`; new `test/…/saveimport/SaveImportModelTest.kt`. About 500 lines.

## Acceptance criteria

- [ ] `SaveImportModelTest` ports `SaveImportViewModelTests` by name: `testTheReadRunsOffTheMainThreadBehindAReadingState`, `testANewerPickReplacesAReadInFlight`, `testAPickedSaveShowsTheHeaderAndOneRowPerChangedCategory`, `testTheApplyButtonNamesTheCurrentFarm`, `testParserWarningsAreListed`, `testUnmappedEntriesReadAsNotTrackedYet`, `testTurningMuseumOffAppliesEveryOtherCategory`, `testAFailedApplyShowsThatNothingWasImported`, `testCreateNewFarmDiffsAgainstAnEmptyFarm`, `testCancelWritesNothingAndLeaves`, `testASaveTheFarmMatchesIsAlreadyUpToDate`, `testApplyingThenPickingTheSameSaveIsAlreadyUpToDate`, `testA14SaveSaysUnsupportedGameVersion`, `testEveryReadErrorHasItsOwnMessage`, `testAPickerFailureAndAnEmptyPickWriteNothing`, `testTheHelpSheetListsEveryPlatformAndTheConsoleLimit`, `testChooseOpensThePickerWithoutTheSeam` (`choose()` emits `openPicker`), `testChooseWithTheSeamFeedsTheSameResultPath` (a test seam returning items goes through `handlePicked`, the path the pickers use). `testTheFactoryReadsSharedURLsAtOnce` is not ported (the share-sheet entry, README decision 2; recorded). The newer-pick test holds the first read on a latch, starts the second, releases the first, and fails without the generation check (recorded).
- [ ] Same test ports `SaveImportExtendedPreviewTests` by name: `testTheFiveAppliedCategoriesEachHaveARow`, `testWalnutsAndAchievementsAreInformationalRowsOnly`, `testInformationalRowsDoNotMakeASaveChangeAnything`, `testRemixedBundlesReadAsNotImportedYet`, `testMissingNewSectionsAreNamed`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Model and words split from the screen (ASV-486) for size; apply and create are injected, as iOS's dependencies, so this ticket runs beside the applier tickets. | Plan review of #204 (finding 10): about 1,600 lines in one ticket. |

## Close-out

(Implementer fills.)
