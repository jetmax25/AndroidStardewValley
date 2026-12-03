# ASV-474: Read a save's header: the XML reader, the version gate and the farm type

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/SaveXMLReader.swift:9-71` (one SAX pass, elements matched by full path, `localName` drops a `xsi:` / `p3:` prefix at 39-42, a parse error gives `malformedXML(line)`); `SaveFolderReader.swift:9-150` (header paths `readFarmFile` 96-126: `gameVersion`, `player/name|farmName|money|totalMoneyEarned|UniqueMultiplayerID`, `dayOfMonth`, `currentSeason`, `year`, `whichFarm`; `isSupported(version:)` 129-131, "1.5" / "1.6" and their dotted versions only; `resolveFarmType(whichFarm:)` 135, 0–6 by table and `meadowlandsFarmId = "MeadowlandsFarm"` 13, anything else nil plus a warning; the folder form `files(in:)` 38-48, the farm file named like its folder; `preview(saveGameInfo:)` 69-86, root `<Farmer>` `name`, `farmName`, `money`, `dayOfMonthForSaveGame`, `seasonForSaveGame` as an index, `yearForSaveGame`, used only for the `saveGameInfoMismatch` warning); `SaveHeader.swift:5-90` (`SaveSeason`, `SaveFarmType`, `SaveHeader`, `SavePreview`, `SaveParseError` 72-79: `notASaveFolder`, `unsupportedVersion(found:)`, `malformedXML(line:)`; `SaveParseWarning` 81-); fixtures `StardewValleyGuide/StardewValleyGuideTests/Fixtures/Saves/` (7 files); tests `Packages/SaveImport/Tests/SaveImportTests/SaveHeaderRulesTests.swift`, `StardewValleyGuide/StardewValleyGuideTests/SaveImportHeaderTests.swift`.

## Scope

New package `…/saveimport/`:

- `SaveXmlReader.kt`: one streaming pass over an `InputStream` with the JDK/Android SAX parser (`javax.xml.parsers.SAXParserFactory`, namespace-unaware, local names; README decision 4), keeping the element stack as local names; the wanted header paths are captured as text; an optional event sink (`didStart(stack, attributes)`, `characters`, `didEnd(stack)`) is the seam ASV-475's collector rides on, so the header and the progress come from **one** read. A `SAXParseException` becomes `SaveParseError.MalformedXml(line)`.
- `SaveHeader.kt`: `SaveSeason` (raw `spring`…`winter`, index 0–3), `SaveFarmType` (the seven `whichFarm` types plus Meadowlands), `SaveHeader`, `SavePreview`, `SaveParseError` (`NotASaveFolder`, `UnsupportedVersion(found: String?)`, `MalformedXml(line)`), `SaveParseWarning` (unrecognised farm type, SaveGameInfo mismatch), as iOS.
- `SaveFolderReader.kt`: `read(farm: InputStream, saveGameInfo: InputStream?)` and the folder form over a list of `(displayName, open)` entries (a picked folder's children, listed by ASV-486 with the platform `DocumentsContract`; `androidx.documentfile` is not a dependency and none is added): the farm file is the entry named like the folder; `SaveGameInfo` is the preview.
- **The picked-items rule** (`SaveImportItems.read(items)`, in `SaveFolderReader.kt`), iOS `SaveImportReader.read` (`SaveImportReader.swift:55-65`): the screen offers both iOS picks (`SaveImportViews.swift:29`: `.fileImporter(allowedContentTypes: [.folder, .xml, .data], allowsMultipleSelection: true)`; D5's "`.xml` save + `SaveGameInfo`"), so an item is either a folder or a file. Exactly one folder and nothing else → the folder form; no folder, exactly one file not named `SaveGameInfo` and at most one named `SaveGameInfo` → the files form; anything else → `NotASaveFolder`. Every stream the reader opens is closed, also on a throw (Android's counterpart of iOS's security-scope bookkeeping). Version gate, farm-type table, preview mismatch warning, missing or invalid required field → `NotASaveFolder` (iOS `text` / `int` helpers 104-115).
- Copy the seven fixtures, byte for byte, into `app/src/test/resources/saves/`: `pc16.farm.xml` (8,405 B), `mobile16.farm.xml` (8,858 B), `v15.farm.xml` (6,963 B), `v14.farm.xml` (1,134 B), `meadowlands16.farm.xml` (1,290 B), `pc16.SaveGameInfo.xml` (724 B), `mobile16.SaveGameInfo.xml` (665 B); a `README.md` beside them records the iOS path, commit and blob ids and that the values are invented (README decision 3).

## Out of scope

- The progress sections (ASV-475), the diff (476), the pickers and screen (ASV-486). The SaveGameInfo-only quick preview UI (iOS uses the preview for a warning only).

**Files:** new `…/saveimport/{SaveXmlReader,SaveHeader,SaveFolderReader}.kt`; new `test/…/saveimport/{SaveHeaderRulesTest,SaveImportHeaderTest,SaveImportReaderTest}.kt`; new `app/src/test/resources/saves/*` (7 fixtures + `README.md`). About 500 lines.

## Acceptance criteria

- [ ] `SaveHeaderRulesTest` ports every `SaveHeaderRulesTests` case by name: `testOnly15And16VersionsAreAccepted`, `testTheFarmTypeTable`, `testSeasonIndex`, `testAMissingOrInvalidRequiredFieldIsNotASaveFolder`, `testAMissingFileIsNotASaveFolder`, `testTheFolderReaderPicksOnlyTheFileNamedLikeTheFolder`, `testUnbalancedXMLIsMalformed`, `testLocalNameDropsThePrefix`.
- [ ] `SaveImportHeaderTest` (reads `app/src/test/resources/saves/`) ports `SaveImportHeaderTests` by name: `testThePCFixtureParsesToItsWrittenHeader`, `testTheMobileFixtureParsesToTheSameHeaderAsPC`, `testV14IsRejected`, `testV15IsAccepted`, `testAFolderWithoutAFarmFileIsNotASaveFolder`, `testTruncatedXMLIsMalformed`, `testWhichFarm0To6MapToTheSevenFarmTypes`, `testMeadowlandsMapsViaWhichFarm`, `testAnUnknownFarmValueIsNilWithAWarning`, `testThePreviewReadsSaveGameInfo`, `testASaveGameInfoForAnotherFarmerWarns`; `testATenMegabyteFarmFileParsesItsHeaderInUnderFiveSeconds` generates its file in the test, as iOS, and runs under `performanceTest` (name ends `PerformanceTest` if it must move there; record which).
- [ ] `SaveImportReaderTest` ports `SaveImportReaderTests` (`Packages/SaveImportFeature/Tests/SaveImportFeatureTests/SaveImportReaderTests.swift`) by name over in-memory items: `testTheFarmFileAndSaveGameInfoPickedAsFiles`, `testA14SaveIsUnsupportedNotACrash`, `testAnythingButOneFolderOrAFarmFileIsNotASave` (two folders, a folder and a file, two farm files, two `SaveGameInfo`s, nothing); `testAFolderIsReadFromACopyAndEveryScopeIsClosed` and `testAThrowStillStopsEveryStartedScope` become `everyOpenedStreamIsClosed` and `aThrowStillClosesEveryOpenedStream` (Android streams the documents, so there is no copy and no security scope: recorded).
- [ ] Each fixture's size in bytes (`wc -c app/src/test/resources/saves/*`) equals the list above, and its sha256 (`shasum -a 256`) equals the one recorded in the resources `README.md`.
- [ ] No test reads the iOS repo; no new Gradle dependency (`app/build.gradle` unchanged).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The reader takes streams, not paths; the folder form takes named entries; the items rule accepts a folder or files, as iOS. | Android's pickers give `content://` URIs, not files (README decision 2: both iOS picks are ported); tests pass `FileInputStream`s of the copied fixtures. |

## Close-out

(Implementer fills.)
