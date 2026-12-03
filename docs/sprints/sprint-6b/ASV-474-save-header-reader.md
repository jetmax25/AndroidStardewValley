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
- `SaveFolderReader.kt`: `read(farm: InputStream, saveGameInfo: InputStream?)` and the folder form over a list of `(displayName, open)` entries, so the screen (ASV-479) can hand it a picked folder's children (listed with the platform `DocumentsContract`; `androidx.documentfile` is not a dependency and none is added): the farm file is the entry named like the folder; `SaveGameInfo` is the preview; anything else is `NotASaveFolder`. Version gate, farm-type table, preview mismatch warning, missing or invalid required field → `NotASaveFolder` (iOS `text` / `int` helpers 104-115).
- Copy the seven fixtures, byte for byte, into `app/src/test/resources/saves/`: `pc16.farm.xml` (8,405 B), `mobile16.farm.xml` (8,858 B), `v15.farm.xml` (6,963 B), `v14.farm.xml` (1,134 B), `meadowlands16.farm.xml` (1,290 B), `pc16.SaveGameInfo.xml` (724 B), `mobile16.SaveGameInfo.xml` (665 B); a `README.md` beside them records the iOS path, commit and blob ids and that the values are invented (README decision 3).

## Out of scope

- The progress sections (ASV-475), the diff (476), the picker and screen (479). The SaveGameInfo-only quick preview UI (iOS uses the preview for a warning only).

**Files:** new `…/saveimport/{SaveXmlReader,SaveHeader,SaveFolderReader}.kt`; new `test/…/saveimport/{SaveHeaderRulesTest,SaveImportHeaderTest}.kt`; new `app/src/test/resources/saves/*` (7 fixtures + `README.md`). About 450 lines.

## Acceptance criteria

- [ ] `SaveHeaderRulesTest` ports every `SaveHeaderRulesTests` case by name: `testOnly15And16VersionsAreAccepted`, `testTheFarmTypeTable`, `testSeasonIndex`, `testAMissingOrInvalidRequiredFieldIsNotASaveFolder`, `testAMissingFileIsNotASaveFolder`, `testTheFolderReaderPicksOnlyTheFileNamedLikeTheFolder`, `testUnbalancedXMLIsMalformed`, `testLocalNameDropsThePrefix`.
- [ ] `SaveImportHeaderTest` (reads `app/src/test/resources/saves/`) ports `SaveImportHeaderTests` by name: `testThePCFixtureParsesToItsWrittenHeader`, `testTheMobileFixtureParsesToTheSameHeaderAsPC`, `testV14IsRejected`, `testV15IsAccepted`, `testAFolderWithoutAFarmFileIsNotASaveFolder`, `testTruncatedXMLIsMalformed`, `testWhichFarm0To6MapToTheSevenFarmTypes`, `testMeadowlandsMapsViaWhichFarm`, `testAnUnknownFarmValueIsNilWithAWarning`, `testThePreviewReadsSaveGameInfo`, `testASaveGameInfoForAnotherFarmerWarns`; `testATenMegabyteFarmFileParsesItsHeaderInUnderFiveSeconds` generates its file in the test, as iOS, and runs under `performanceTest` (name ends `PerformanceTest` if it must move there; record which).
- [ ] The fixtures' sha256 in the resources `README.md` match the files (`shasum -a 256`); `git diff --stat` shows exactly the seven sizes above.
- [ ] No test reads the iOS repo; no new Gradle dependency (`app/build.gradle` unchanged).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The reader takes streams, not paths; the folder form takes named entries. | Android's picker gives `content://` URIs, not files (README decision 2); tests pass `FileInputStream`s of the copied fixtures. |

## Close-out

(Implementer fills.)
