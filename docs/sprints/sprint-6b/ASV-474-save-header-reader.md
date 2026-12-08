# ASV-474: Read a save's header: the XML reader, the version gate and the farm type

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/SaveXMLReader.swift:9-71` (one SAX pass, elements matched by full path, `localName` drops a `xsi:` / `p3:` prefix at 39-42, a parse error gives `malformedXML(line)`); `SaveFolderReader.swift:9-150` (header paths `readFarmFile` 96-126: `gameVersion`, `player/name|farmName|money|totalMoneyEarned|UniqueMultiplayerID`, `dayOfMonth`, `currentSeason`, `year`, `whichFarm`; `isSupported(version:)` 129-131, "1.5" / "1.6" and their dotted versions only; `resolveFarmType(whichFarm:)` 135, 0–6 by table and `meadowlandsFarmId = "MeadowlandsFarm"` 13, anything else nil plus a warning; the folder form `files(in:)` 38-48, the farm file named like its folder; `preview(saveGameInfo:)` 69-86, root `<Farmer>` `name`, `farmName`, `money`, `dayOfMonthForSaveGame`, `seasonForSaveGame` as an index, `yearForSaveGame`, used only for the `saveGameInfoMismatch` warning); `SaveHeader.swift:5-90` (`SaveSeason`, `SaveFarmType`, `SaveHeader`, `SavePreview`, `SaveParseError` 72-79: `notASaveFolder`, `unsupportedVersion(found:)`, `malformedXML(line:)`; `SaveParseWarning` 81-); fixtures `StardewValleyGuide/StardewValleyGuideTests/Fixtures/Saves/` (7 files); tests `Packages/SaveImport/Tests/SaveImportTests/SaveHeaderRulesTests.swift`, `StardewValleyGuide/StardewValleyGuideTests/SaveImportHeaderTests.swift`.

## Scope

New package `…/saveimport/`:

- `SaveXmlReader.kt`: one streaming pass over an `InputStream` with the JDK/Android SAX parser (`javax.xml.parsers.SAXParserFactory`, namespace-unaware, local names; README decision 4), keeping the element stack as local names; the wanted header paths are captured as text; an optional event sink (`didStart(stack, attributes)`, `characters`, `didEnd(stack)`) is the seam ASV-488's collector rides on, so the header and the progress come from **one** read. A `SAXParseException` becomes `SaveParseError.MalformedXml(line)`.
- `SaveHeader.kt`: `SaveSeason` (raw `spring`…`winter`, index 0–3), `SaveFarmType` (the seven `whichFarm` types plus Meadowlands), `SaveHeader`, `SavePreview`, `SaveParseError` (`NotASaveFolder`, `UnsupportedVersion(found: String?)`, `MalformedXml(line)`), `SaveParseWarning` (unrecognised farm type, SaveGameInfo mismatch), as iOS.
- `SaveFolderReader.kt`: `read(farm: InputStream, saveGameInfo: InputStream?)` and the folder form over a list of `(displayName, open)` entries (a picked folder's children, listed by ASV-486 with the platform `DocumentsContract`; `androidx.documentfile` is not a dependency and none is added): the farm file is the entry named like the folder; `SaveGameInfo` is the preview.
- Version gate, farm-type table, preview mismatch warning, missing or invalid required field → `NotASaveFolder` (iOS `text` / `int` helpers 104-115).
- Copy the seven fixtures, byte for byte, into `app/src/test/resources/saves/`: `pc16.farm.xml` (8,405 B), `mobile16.farm.xml` (8,858 B), `v15.farm.xml` (6,963 B), `v14.farm.xml` (1,134 B), `meadowlands16.farm.xml` (1,290 B), `pc16.SaveGameInfo.xml` (724 B), `mobile16.SaveGameInfo.xml` (665 B); a `README.md` beside them records the iOS path, commit and blob ids and that the values are invented (README decision 3).

## Out of scope

- The picked-items rule and the fixture header tests (ASV-490). The progress sections (ASV-475, 488), the diff (476), the pickers and screen (ASV-486). The SaveGameInfo-only quick preview UI (iOS uses the preview for a warning only).

**Files:** new `…/saveimport/{SaveXmlReader,SaveHeader,SaveFolderReader}.kt`; new `test/…/saveimport/SaveHeaderRulesTest.kt`; new `app/src/test/resources/saves/*` (7 fixtures + `README.md`). About 450 lines.

## Acceptance criteria

- [x] `SaveHeaderRulesTest` ports every `SaveHeaderRulesTests` case by name: `testOnly15And16VersionsAreAccepted`, `testTheFarmTypeTable`, `testSeasonIndex`, `testAMissingOrInvalidRequiredFieldIsNotASaveFolder`, `testAMissingFileIsNotASaveFolder`, `testTheFolderReaderPicksOnlyTheFileNamedLikeTheFolder`, `testUnbalancedXMLIsMalformed`, `testLocalNameDropsThePrefix`.
- [x] Each fixture's size in bytes (`wc -c app/src/test/resources/saves/*`) equals the list above, and its sha256 (`shasum -a 256`) equals the one recorded in the resources `README.md`.
- [x] No test reads the iOS repo; no new Gradle dependency (`app/build.gradle` unchanged).
- [x] Validate command green (CI `build` on the PR runs the full validate command; it passed on every pushed head).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) The reader takes streams, not paths; the folder form takes named entries. | Android's pickers give `content://` URIs, not files (README decision 2: both iOS picks are ported); tests pass `FileInputStream`s of the copied fixtures. |
| The stream form also has an opener overload, `read(openFarm, openSaveGameInfo)`, which opens, reads and closes; an opener that returns null or throws `IOException` / `SecurityException` is `NotASaveFolder`. The folder form takes `SaveFolderEntry(displayName, isDirectory, open)` and calls it. | iOS's unreadable-file rule (`SaveXMLReader.read` guard) and `testAMissingFileIsNotASaveFolder` need a file that fails to open; `ContentResolver.openInputStream` can return null. ASV-490's items rule reuses `internal files(folderName, entries)` (iOS `files(in:)`), which returns the farm and `SaveGameInfo` entries unopened, so it needs no hook in this file. Not mapped, named in the KDoc for ASV-491: a provider's runtime exception from `openInputStream` and an `IOException` from `close()`. A mid-read `IOException` is `NotASaveFolder` (Android only: iOS reads a local copy). |
| `money` and `totalMoneyEarned` are `Long`; day, year and season index are `Int` (a value outside `Int` is `NotASaveFolder`). | Swift's `Int` is 64-bit; money can pass 2^31 on a long save, a day or year cannot. |
| `SaveParseWarning.MissingSection(section)` is declared here though only ASV-488 emits it. | iOS declares it in `SaveHeader.swift`; ASV-488's Files line does not include `SaveHeader.kt`. |
| The sink gets the reader's live stack (valid during the call) and attribute names as written (`xsi:type`); it is the `SaveXmlEventSink` interface, `characters(text)` for iOS `foundCharacters`. | One pass over multi-megabyte files with no per-element copy; iOS's `attributeDict` keys are qualified names too. |
| **Differs from iOS:** a document type declaration is refused as `MalformedXml(line)` before any byte reaches the parser (`SaveXmlReader.checkProlog`: the first 64 KiB may hold only a BOM, whitespace, `<?…?>` and comments before the root; anything else, or a longer prolog, fails closed). iOS accepts a DOCTYPE. Tests: `aDocumentTypeDeclarationIsMalformed` (internal entity, `SYSTEM` entity, BOM-less UTF-16LE and UTF-16BE declared `utf-16`, so only the DOCTYPE rule refuses it), `aBomCommentsAndDeclarationBeforeTheRootStillRead`, `aPrologLongerThanTheCheckIsMalformed`. | Review of #254 (blocking 1): Android 10–12 (minSdk 29) parse with libexpat older than 2.4.0, which has no entity-expansion limit (CVE-2013-0340), so a "billion laughs" save gives an `OutOfMemoryError` or a hang; Android rejects `disallow-doctype-decl`, and a throwing `startDTD` does not stop Expat mid-chunk. Game saves (.NET `XmlSerializer`) never carry a DOCTYPE. |
| The prolog check reads comments as XML does: the search for the end starts after `<!--` (after `<?` for a processing instruction), and a `--` not followed by `>` is `MalformedXml`. Whitespace is XML's `S` only (`#x20 | #x9 | #xD | #xA`). A root `<` at the last checked byte fails closed (its name is unseen). | Review of #254, round 2 (blocking): `<!-->` and `<!--->` were taken as whole comments while Expat and Xerces read on to the next `-->`, hiding a DOCTYPE behind them. |
| **The prolog is ASCII only.** Every character from the start up to the root's first name character must be printable ASCII or XML whitespace; the root's name starts with an ASCII letter, `_` or `:`; the XML declaration's `encoding`, if any, is UTF-8 or UTF-16; a comment or PI left open is refused; and when the input ends inside the 64 KiB check, the parser gets only the bytes read (a stream is never read past its first EOF). Tests: `aNonAsciiPrologIsMalformed`, `anEncodingOtherThanUtf8Or16IsMalformed`, `anUnclosedCommentOrProcessingInstructionIsMalformed`, `aStreamIsNotReadPastItsFirstEof`, `aBomLessUtf16SaveReads`. Each fails with its rule removed. | Review of #254, round 3 (blocking): AOSP Expat 2.2.6 / 2.2.9 / 2.3.0 on Android 10–12 has **CVE-2022-25235** (fixed in Expat 2.4.5): it reads malformed UTF-8 such as `E4 3F 3E` in a PI target as one name character, so a PI the check had closed runs on and a DOCTYPE behind it is parsed (300,000,000 characters expanded, as measured by the reviewer). The JVM refuses that UTF-8 itself, so the tests call `checkProlog` directly. Control characters cover a JDK-only ISO-2022-JP escape. Saves are ASCII before the root. |
| A wanted path is joined only while the element stack is no deeper than the deepest wanted path. | Review round 3: joining every path made deep nesting quadratic. `deepNestingReadsInLinearTime` reads 200,000 levels under a 20 s timeout. |
| A sink must not throw (KDoc); a `SaveParseError` it throws anyway is unwrapped from the JDK's `SAXException` (`aSaveParseErrorFromTheSinkIsRethrownAsIs`). `SaveParseError` has no stack trace or suppressed list, since `NotASaveFolder` is one shared instance. | Review of #254 (non-blocking 2, 3). |
| External entities and DTDs are never fetched: the three SAX features are turned off where the parser knows them, and `resolveEntity` returns empty input. | iOS `shouldResolveExternalEntities = false`; Android's parser knows few features, so the resolver is the floor. |
| (Planning) The picked-items rule and the fixture header and reader tests moved to ASV-490. This ticket ports about 400 iOS lines (`SaveXMLReader` 69, `SaveHeader` 89, `SaveFolderReader` without `snapshot` about 126, `SaveHeaderRulesTests` 115) plus the fixture copy. | Plan review of #204 (round 2, finding 3): about 770 iOS lines in one ticket. |

## Close-out

Done. New files:

- `…/saveimport/SaveXmlReader.kt`: `SaveXmlReader.read(input, wanted, sink)`, `localName`, the `SaveXmlEventSink` seam.
- `…/saveimport/SaveHeader.kt`: `SaveSeason`, `SaveFarmType`, `SaveHeader`, `SavePreview`, `SaveParseError`, `SaveParseWarning`.
- `…/saveimport/SaveFolderReader.kt`: the folder form (`read(folderName, entries)`), the files form (`read(farm, saveGameInfo)` over streams and `read(openFarm, openSaveGameInfo)` over openers), `preview`, `isSupported`, `resolveFarmType`, and `internal readFarmFile(input, sink)` for ASV-488.
- `test/…/saveimport/SaveHeaderRulesTest.kt`: the 8 iOS cases by name, plus 16 Android-only cases from the four review rounds of #254 (DOCTYPE refusal including `<!-->` / `<!--->` openers, prolog, UTF-16 with a BOM, the root at the 64 KiB edge, a multibyte value split across the replay seam over short reads, a non-ASCII or control prolog, other encodings, a stream read past EOF, BOM-less UTF-16, stream form and mismatch, null opener, `Long` money, sink error), 24/24 green.
- `app/src/test/resources/saves/`: the 7 fixtures, byte for byte (sizes and git blob ids equal iOS's at `034ccf35`), and `README.md` with path, commits, blob ids and sha256. Values are invented (farmer "Mira", farm "Willow"), shipped as is by iOS.

No dependency added; `app/build.gradle` unchanged.
