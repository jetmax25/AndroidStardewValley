# ASV-490: Read a picked folder or picked files as iOS does, and pin the header on the fixtures

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-474 (`SaveFolderReader.kt`, the fixtures) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImportFeature/Sources/SaveImportFeature/SaveImportReader.swift:55-65` (`read(_ items:)`: exactly one folder and nothing else → the folder form; no folder, exactly one file not named `SaveGameInfo` and at most one named `SaveGameInfo` → the files form; anything else → `notASaveFolder`); `SaveImportViews.swift:29` (`.fileImporter(allowedContentTypes: [.folder, .xml, .data], allowsMultipleSelection: true)`: an item is a folder or a file); tests `StardewValleyGuide/StardewValleyGuideTests/SaveImportHeaderTests.swift` (232 lines), `Packages/SaveImportFeature/Tests/SaveImportFeatureTests/SaveImportReaderTests.swift` (121 lines).

## Scope

- New `…/saveimport/SaveImportItems.kt`: `SaveImportItem` (a folder with its named children, or a named file, each opened lazily as an `InputStream`) and `read(items)`, iOS's items rule above. In this ticket it returns the resolved farm stream and optional `SaveGameInfo` stream (or throws `NotASaveFolder`); ASV-488 makes it return the `SaveSnapshot`, as iOS's `read` does. Every stream it opens is closed, also on a throw (Android's counterpart of iOS's security-scope bookkeeping). The screen (ASV-486) builds the items from the two Android pickers (README decision 2).
- `SaveFolderReader.kt` (ASV-474's): only the hook the items rule calls, if ASV-474's folder form does not already take named entries (record which).

## Out of scope

- The snapshot (ASV-488 wires it in). The pickers and their `DocumentsContract` listing (ASV-486).

**Files:** new `…/saveimport/SaveImportItems.kt`; `…/saveimport/SaveFolderReader.kt` (only if the hook is needed; after ASV-474); new `test/…/saveimport/{SaveImportHeaderTest,SaveImportReaderTest}.kt`. About 450 lines.

## Acceptance criteria

- [x] `SaveImportHeaderTest` (reads `app/src/test/resources/saves/`) ports `SaveImportHeaderTests` by name: `testThePCFixtureParsesToItsWrittenHeader`, `testTheMobileFixtureParsesToTheSameHeaderAsPC`, `testV14IsRejected`, `testV15IsAccepted`, `testAFolderWithoutAFarmFileIsNotASaveFolder`, `testTruncatedXMLIsMalformed`, `testWhichFarm0To6MapToTheSevenFarmTypes`, `testMeadowlandsMapsViaWhichFarm`, `testAnUnknownFarmValueIsNilWithAWarning`, `testThePreviewReadsSaveGameInfo`, `testASaveGameInfoForAnotherFarmerWarns`; `testATenMegabyteFarmFileParsesItsHeaderInUnderFiveSeconds` generates its file in the test, as iOS, and runs under `performanceTest` if it must move (a class name ending `PerformanceTest`; record which).
- [x] `SaveImportReaderTest` ports `SaveImportReaderTests` by name over in-memory items: `testTheFarmFileAndSaveGameInfoPickedAsFiles`, `testA14SaveIsUnsupportedNotACrash`, `testAnythingButOneFolderOrAFarmFileIsNotASave` (two folders, a folder and a file, two farm files, two `SaveGameInfo`s, nothing); `testAFolderIsReadFromACopyAndEveryScopeIsClosed` and `testAThrowStillStopsEveryStartedScope` become `everyOpenedStreamIsClosed` and `aThrowStillClosesEveryOpenedStream` (Android streams the documents, so there is no copy and no security scope: recorded).
- [x] No test reads the iOS repo. Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from ASV-474 (reader, header, fixtures). About 370 iOS lines: `read` 17, `SaveImportHeaderTests` 232, `SaveImportReaderTests` 121. | Plan review of #204 (round 2, finding 3): ASV-474 ported about 770. |
| (Planning) The items rule returns the streams here and the snapshot after ASV-488. | The snapshot does not exist yet; one entry point once it does. |
| `SaveFolderReader.kt` is **not edited**: the items rule calls ASV-474's `internal files(folderName, entries)` (iOS `files(in:)`) for the folder form, which returns the farm and `SaveGameInfo` entries unopened. | ASV-474 added the hook for this ticket (its Decisions table); no second hook is needed. |
| `SaveImportItem` is a sealed class: `Folder(name, children: List<SaveFolderEntry>)` and `File(name, open)`. The rule is `SaveImportReader.read(items) { farm, saveGameInfo -> … }`, which lends both streams to a block and closes them when it returns or throws; `SaveImportReader.header(items)` reads the header through it. A refused pick opens nothing; an opener that returns null or throws `IOException` / `SecurityException` is `NotASaveFolder` (as ASV-474's openers), and a stream opened before it is still closed. | Returning two open streams would hand closing to every caller; lending them keeps "every stream it opens is closed, also on a throw" inside the reader. ASV-488 swaps the block for the snapshot, as iOS's `read` returns it. The object is named `SaveImportReader` after iOS's enum; the file is `SaveImportItems.kt` per the ticket's Files. |
| `testATenMegabyteFarmFileParsesItsHeaderInUnderFiveSeconds` is in **`SaveImportHeaderPerformanceTest`** (a third test file), not `SaveImportHeaderTest`. It generates its 10.5 MB file in the test, as iOS does; the 5 s limit is iOS's. | ASV-109's rule: a wall-clock limit runs alone in `./gradlew performanceTest` (CI runs it after the unit tests). The AC allows the move and asks it recorded. Locally 0.15 s. |
| `testAFolderIsReadFromACopyAndEveryScopeIsClosed` → `everyOpenedStreamIsClosed`, `testAThrowStillStopsEveryStartedScope` → `aThrowStillClosesEveryOpenedStream`. iOS's "the copy is deleted" and "a scope never granted is not stopped" become "a `_old` backup is never opened" and "an opener that gives no stream leaves nothing to close, and the `SaveGameInfo` is not opened after the farm file failed". | Android streams the documents: no copy, no security scope (AC). |
| `testAnythingButOneFolderOrAFarmFileIsNotASave` checks iOS's two cases plus two folders, two `SaveGameInfo`s, only a `SaveGameInfo` and nothing, and that a refused pick opened no stream. | The AC's list; "only a `SaveGameInfo`" is the files form's farm-count rule. |
| The shared fixture helper `SaveFixtures` (resource loader and the pc16 header) is an `internal object` in `SaveImportHeaderTest.kt`, used by the performance test too. | One copy of iOS's `pcHeader`; loads `/saves/<name>.xml` from the test classpath, never the iOS repo. |

## Close-out

Done. New files:

- `…/saveimport/SaveImportItems.kt`: `SaveImportItem` (`Folder`, `File`), `SaveImportReader.read(items, block)` (iOS's items rule; every opened stream closed), `header(items)`, `internal resolve(items)`.
- `test/…/saveimport/SaveImportHeaderTest.kt`: the 11 fixture cases by name, plus the `SaveFixtures` helper; 11/11 green.
- `test/…/saveimport/SaveImportHeaderPerformanceTest.kt`: the 10 MB case, under `performanceTest`; 1/1 green (0.15 s).
- `test/…/saveimport/SaveImportReaderTest.kt`: the three iOS cases by name and the two renamed stream cases over in-memory items; 5/5 green. With the `SaveGameInfo` stream left unclosed, 3 of 5 fail.

`SaveFolderReader.kt`, `SaveSnapshot.kt`, `SaveProgressValues.kt` and `app/build.gradle` unchanged. `testDebugUnitTest --tests '*.saveimport.*'` (43/43), `performanceTest --tests '*SaveImportHeaderPerformanceTest'` and `lintDebug` green locally (no lint finding in the new files); the full validate command (`assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug performanceTest` and the four Python checks) exit 0 locally.
