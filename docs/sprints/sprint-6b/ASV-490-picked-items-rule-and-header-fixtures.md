# ASV-490: Read a picked folder or picked files as iOS does, and pin the header on the fixtures

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-474 (`SaveFolderReader.kt`, the fixtures) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImportFeature/Sources/SaveImportFeature/SaveImportReader.swift:55-65` (`read(_ items:)`: exactly one folder and nothing else → the folder form; no folder, exactly one file not named `SaveGameInfo` and at most one named `SaveGameInfo` → the files form; anything else → `notASaveFolder`); `SaveImportViews.swift:29` (`.fileImporter(allowedContentTypes: [.folder, .xml, .data], allowsMultipleSelection: true)`: an item is a folder or a file); tests `StardewValleyGuide/StardewValleyGuideTests/SaveImportHeaderTests.swift` (232 lines), `Packages/SaveImportFeature/Tests/SaveImportFeatureTests/SaveImportReaderTests.swift` (121 lines).

## Scope

- New `…/saveimport/SaveImportItems.kt`: `SaveImportItem` (a folder with its named children, or a named file, each opened lazily as an `InputStream`) and `read(items)`, iOS's items rule above. In this ticket it returns the resolved farm stream and optional `SaveGameInfo` stream (or throws `NotASaveFolder`); ASV-488 makes it return the `SaveSnapshot`, as iOS's `read` does. Every stream it opens is closed, also on a throw (Android's counterpart of iOS's security-scope bookkeeping). The screen (ASV-486) builds the items from the two Android pickers (README decision 2).
- `SaveFolderReader.kt` (ASV-474's): only the hook the items rule calls, if ASV-474's folder form does not already take named entries (record which).

## Out of scope

- The snapshot (ASV-488 wires it in). The pickers and their `DocumentsContract` listing (ASV-486).

**Files:** new `…/saveimport/SaveImportItems.kt`; `…/saveimport/SaveFolderReader.kt` (only if the hook is needed; after ASV-474); new `test/…/saveimport/{SaveImportHeaderTest,SaveImportReaderTest}.kt`. About 450 lines.

## Acceptance criteria

- [ ] `SaveImportHeaderTest` (reads `app/src/test/resources/saves/`) ports `SaveImportHeaderTests` by name: `testThePCFixtureParsesToItsWrittenHeader`, `testTheMobileFixtureParsesToTheSameHeaderAsPC`, `testV14IsRejected`, `testV15IsAccepted`, `testAFolderWithoutAFarmFileIsNotASaveFolder`, `testTruncatedXMLIsMalformed`, `testWhichFarm0To6MapToTheSevenFarmTypes`, `testMeadowlandsMapsViaWhichFarm`, `testAnUnknownFarmValueIsNilWithAWarning`, `testThePreviewReadsSaveGameInfo`, `testASaveGameInfoForAnotherFarmerWarns`; `testATenMegabyteFarmFileParsesItsHeaderInUnderFiveSeconds` generates its file in the test, as iOS, and runs under `performanceTest` if it must move (a class name ending `PerformanceTest`; record which).
- [ ] `SaveImportReaderTest` ports `SaveImportReaderTests` by name over in-memory items: `testTheFarmFileAndSaveGameInfoPickedAsFiles`, `testA14SaveIsUnsupportedNotACrash`, `testAnythingButOneFolderOrAFarmFileIsNotASave` (two folders, a folder and a file, two farm files, two `SaveGameInfo`s, nothing); `testAFolderIsReadFromACopyAndEveryScopeIsClosed` and `testAThrowStillStopsEveryStartedScope` become `everyOpenedStreamIsClosed` and `aThrowStillClosesEveryOpenedStream` (Android streams the documents, so there is no copy and no security scope: recorded).
- [ ] No test reads the iOS repo. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from ASV-474 (reader, header, fixtures). About 370 iOS lines: `read` 17, `SaveImportHeaderTests` 232, `SaveImportReaderTests` 121. | Plan review of #204 (round 2, finding 3): ASV-474 ported about 770. |
| (Planning) The items rule returns the streams here and the snapshot after ASV-488. | The snapshot does not exist yet; one entry point once it does. |

## Close-out

(Implementer fills.)
