# ASV-486: Build the Import from Save screen, its help sheet and both pickers

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-492 (the model, read and apply sides; ASV-479's words and ASV-491 under it), ASV-485 (applier and `createFarm` to wire in), ASV-498 (the save reader hardened before the import ships; added in the review of #267), S6a-ASV-400 (`ui/saveimport/SaveImportRoutes.kt`, the hub row) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImportFeature/Sources/SaveImportFeature/SaveImportViews.swift` (`SaveImportView` 21-200: `.fileImporter(isPresented:, allowedContentTypes: [.folder, .xml, .data], allowsMultipleSelection: true)` at 29, the help sheet 33-34, the "Warnings" card 162; `SaveImportCategoryView` 202-250; `SaveImportHelpView` 256-); `SaveImportReader.swift:55-65` (one folder, or a farm file and at most one `SaveGameInfo`); `SaveImportFeature.swift:76` (title "Import from Save"); `AppShellCoordinator.swift:255` (hub row), `1397-1411` (screen), `1446-1478` (`saveImportDeps`: Done / Cancel pop, create → `farmDidSwitch`); tests `SaveImportScreenTests.swift`, `AppShellTests/SaveImportWiringTests.swift` (`testDoneAndCancelLeaveTheScreen`).

## Scope

- `ui/saveimport/SaveImportRoutes.kt` (S6a-400's placeholder): `tab/<tab>/saveImport` renders the screen on every tab (S6a README decision 3), wiring the model's injected `applyToCurrent` / `createFarm` to ASV-478 / ASV-485.
- New `ui/saveimport/SaveImportPickers.kt`: **both iOS picks** (D5 "`.xml` save + `SaveGameInfo`"; D1 parity with `SaveImportViews.swift:29`): **Choose Save Folder** opens `ActivityResultContracts.OpenDocumentTree` (the folder's children listed with `DocumentsContract.buildChildDocumentsUriUsingTree`), and the same intro offers **Choose files** with `ActivityResultContracts.OpenMultipleDocuments` and MIME `*/*` (the farm file has no extension), each picked document named by `OpenableColumns.DISPLAY_NAME`. Both hand items to the model's `handlePicked`, so ASV-474's items rule decides (one folder, or one farm file plus at most one `SaveGameInfo`, else "Not a save"). Streams are opened through `ContentResolver.openInputStream`; nothing is copied.
- New `ui/saveimport/SaveImportScreen.kt` and `SaveImportHelpSheet.kt`: bar "Import from Save" with the farm line; the intro with the two pick buttons and "Where are my saves?"; reading, preview (cards, toggles, warnings, buttons), up-to-date, failed and applied states; Cancel and Done pop. After "Create New Farm from Save" the new farm is current; S6a-402's pop-other-tabs-on-farm-switch handles the rest (no shell edit here).

## Out of scope

- The Players card (ASV-487). "Open with" / share-sheet entry (not ported, README decision 2). Perfection milestone re-baseline (S8).

**Files:** `ui/saveimport/SaveImportRoutes.kt`; new `ui/saveimport/{SaveImportScreen,SaveImportHelpSheet,SaveImportPickers}.kt`; new `test/…/ui/saveimport/{SaveImportScreenTest,SaveImportScreenshotTest}.kt`; `save_import_*` goldens. About 450 lines.

## Acceptance criteria

- [ ] `SaveImportScreenTest` (Robolectric, `RoomTestDb`) ports `SaveImportScreenTests` by name: `testTheRenderedPreviewComposesEveryPartAndItsControlsAct`, `testTheRenderedInformationalRowsAreTextWithoutAToggle`, `testTheRenderedIntroOffersTheFolderAndTheHelp` (both pick buttons and the help), `testTheRenderedReadingUpToDateAndUnsupportedStates`, `testTheHelpSheetDrawsEveryPlatformAndTheConsoleLine`; and `testDoneAndCancelLeaveTheScreen` from `SaveImportWiringTests`.
- [ ] `bothPicksReachTheReader`: a faked `OpenDocumentTree` result (a tree of `pc16` + `SaveGameInfo`) and a faked `OpenMultipleDocuments` result (`pc16.farm.xml` + `SaveGameInfo`) both reach the preview of the same save; two farm files picked as files show "Not a save".
- [ ] The Farm hub row "Import from Save" pushes `tab/Farm/saveImport` (`ShellNavigator.currentRoute()`); "Create New Farm from Save" makes the new farm current.
- [ ] Goldens `save_import_intro_light`, `save_import_preview_light` (pc16 against an empty farm), `save_import_failed_light`, exact on Linux.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Two pick buttons (folder, files) where iOS has one picker that takes either. | Android has no single system picker that returns a folder or files; offering both keeps iOS's two accepted shapes (`SaveImportReader.swift:55-65`). Plan review of #204 (finding 4). |
| (Planning) No copy to a temporary folder (iOS's `SaveImportReader.copy`, 43-53). | iOS copies only because of security-scoped URLs; `ContentResolver` streams the documents. |

## Close-out

(Implementer fills.)
