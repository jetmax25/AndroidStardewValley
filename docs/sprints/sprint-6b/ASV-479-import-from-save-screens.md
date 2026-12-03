# ASV-479: Build Import from Save

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-478, S6a-ASV-400 (`ui/saveimport/SaveImportRoutes.kt`, the hub row) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImportFeature/Sources/SaveImportFeature/SaveImportFeature.swift:76` (title "Import from Save"; dependencies 14-60: current farm name for "Apply to …" and the bar's second line, `currentFarm`, `emptyFarm`, `mapping`, `knownPlayers`, `applyToCurrent`, `createFarm`); `SaveImportViewModel.swift` (phases 24-33: `intro`, `reading`, `failed(title, message)`, `preview`, `upToDate`, `applied(title, lines)`; texts 59-76: "Already up to date", "Choose Save Folder", "Create New Farm from Save", "Apply to “<farm>”"; the read off the main thread with a generation counter so a newer pick replaces an older read 123-187; "Couldn't open that" 142; error titles and messages 230-254: "Unsupported game version", "Not a save", "Damaged save", "Couldn't read the save"; "Nothing was imported" 258; "Imported into “<farm>”" 263); `SaveImportPreview.swift` (fact rows, one toggle row per changed category with "Show N changes (X)" / "Hide changes (X)", information rows for walnuts and achievements, warnings, "Not tracked by the app yet", "Players: …" 267-275); `SaveImportViews.swift` (`SaveImportView` 21-200, "Warnings" card 162, `SaveImportCategoryView` 202-250, help `SaveImportHelpView` 256-); `SaveImportHelp.swift` ("Where are my saves?" 6, every platform's folder and the consoles line); `AppShellCoordinator.swift:255` (hub row), `1397-1411` (screen), `1446-1478` (`saveImportDeps`: Done / Cancel pop, create → `farmDidSwitch`); tests `SaveImportViewModelTests.swift`, `SaveImportScreenTests.swift`, `SaveImportExtendedPreviewTests.swift`, `SaveImportReaderTests.swift`.

## Scope

- `ui/saveimport/SaveImportRoutes.kt` (S6a-400's placeholder): `tab/Farm/saveImport` renders the screen; registered on every tab as every S6 route (S6a README decision 3).
- New `saveimport/SaveImportModel.kt`: the phases and texts above; `choose(uris)` reads off the main thread (`Dispatchers.IO`) behind `reading`, a generation counter drops a stale read; a picker failure or an empty pick writes nothing; the preview diffs against the current farm (ASV-477 `currentState`) and keeps the empty-farm diff for "Create New Farm from Save"; `upToDate` when the diff is empty; per-category on/off; apply → ASV-478; a failed apply → "Nothing was imported"; Cancel and Done pop. The model is the screen's own (`rememberCoroutineScope`-owned page model, A14 note: one screen, no group).
- New `saveimport/SaveImportPreview.kt`: the row words (iOS strings verbatim; the help sheet's Android paragraph included as iOS writes it: alpha fence, no copy edits).
- New `ui/saveimport/SaveImportScreen.kt` and `SaveImportHelpSheet.kt`: bar "Import from Save" with the farm line; **Choose Save Folder** opens `ActivityResultContracts.OpenDocumentTree` (sprint-6b README decision 2); the picked tree's children are listed with `DocumentsContract` and handed to ASV-474's folder reader (farm file named like the folder, `SaveGameInfo` beside it); "Where are my saves?" opens the help sheet; preview cards, toggles, warnings, buttons; reading / up-to-date / failed / applied states.
- After "Create New Farm from Save" the new farm is current; S6a-402's pop-other-tabs-on-farm-switch handles the rest (no shell edit here).

## Out of scope

- Farmhands and the Players card (ASV-480). "Open with" / share-sheet entry (not ported, README decision 2). Perfection milestone re-baseline (S8).

**Files:** `ui/saveimport/SaveImportRoutes.kt`; new `ui/saveimport/{SaveImportScreen,SaveImportHelpSheet}.kt`, `…/saveimport/{SaveImportModel,SaveImportPreview}.kt`; new `test/…/saveimport/SaveImportModelTest.kt`, `test/…/ui/saveimport/{SaveImportScreenTest,SaveImportScreenshotTest}.kt`, `save_import_*` goldens. About 600 lines.

## Acceptance criteria

- [ ] `SaveImportModelTest` ports `SaveImportViewModelTests` by name: `testTheReadRunsOffTheMainThreadBehindAReadingState`, `testANewerPickReplacesAReadInFlight`, `testAPickedSaveShowsTheHeaderAndOneRowPerChangedCategory`, `testTheApplyButtonNamesTheCurrentFarm`, `testParserWarningsAreListed`, `testUnmappedEntriesReadAsNotTrackedYet`, `testTurningMuseumOffAppliesEveryOtherCategory`, `testAFailedApplyShowsThatNothingWasImported`, `testCreateNewFarmDiffsAgainstAnEmptyFarm`, `testCancelWritesNothingAndLeaves`, `testASaveTheFarmMatchesIsAlreadyUpToDate`, `testApplyingThenPickingTheSameSaveIsAlreadyUpToDate`, `testA14SaveSaysUnsupportedGameVersion`, `testEveryReadErrorHasItsOwnMessage`, `testAPickerFailureAndAnEmptyPickWriteNothing`, `testTheHelpSheetListsEveryPlatformAndTheConsoleLimit`; and `SaveImportExtendedPreviewTests` by name: `testTheFiveAppliedCategoriesEachHaveARow`, `testWalnutsAndAchievementsAreInformationalRowsOnly`, `testInformationalRowsDoNotMakeASaveChangeAnything`, `testRemixedBundlesReadAsNotImportedYet`, `testMissingNewSectionsAreNamed`. The newer-pick test runs the two reads on two threads (a latch holds the first) and fails without the generation check (recorded).
- [ ] `SaveImportScreenTest` (Robolectric, `RoomTestDb`) ports `SaveImportScreenTests`: `testTheRenderedPreviewComposesEveryPartAndItsControlsAct`, `testTheRenderedInformationalRowsAreTextWithoutAToggle`, `testTheRenderedIntroOffersTheFolderAndTheHelp`, `testTheRenderedReadingUpToDateAndUnsupportedStates`, `testTheHelpSheetDrawsEveryPlatformAndTheConsoleLine`; the reader cases of `SaveImportReaderTests` that apply to a folder (`testAnythingButOneFolderOrAFarmFileIsNotASave`, `testA14SaveIsUnsupportedNotACrash`) run against a fake tree listing; the Farm hub row "Import from Save" pushes `tab/Farm/saveImport` (`ShellNavigator.currentRoute()`); Done pops back to the hub; "Create New Farm from Save" makes the new farm current.
- [ ] Goldens `save_import_intro_light`, `save_import_preview_light` (pc16 against an empty farm), `save_import_failed_light` exact on Linux.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Tree picker only; the copy-to-temp step of iOS's reader (`SaveImportReader.swift:21-60`) is not needed: `ContentResolver` streams the documents. | README decision 2; iOS copies only because of security-scoped URLs. |

## Close-out

(Implementer fills.)
