# ASV-548: Bound a picked save's size and items, bound Expat's large-token re-parse, and share the 10 MB generator (BACKLOG 14.1.1, 14.1.2, 14.1.10)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 14.1.1, 14.1.2, 14.1.10 (deleted from the backlog by the sprint-7 plan).
**Parity row:** `docs/parity/MATRIX.md` → Save import (fixes on a ticked row)
**iOS reference (at `034ccf35`):** `Packages/SaveImport/Sources/SaveImport/SaveXMLReader.swift` (69 lines; Foundation's `XMLParser`, no size or item bound; searched `fileSize`, `tooLarge`, `byteCount` in `Packages/SaveImport` and `Packages/SaveImportFeature`: none). Both bounds are **Android only** (as ASV-498's name and attribute bounds, `…/saveimport/SaveXmlReader.kt:19-28, 73-76`): Android's heap is a fraction of an iPhone's address space, and Android parses with its own Expat. No iOS test is ported.

## Scope

- **14.1.1, a size ceiling.** `…/saveimport/SaveXmlReader.kt` bounds names, attributes and processing-instruction targets (`:24-25`, `:74`, `:107`, `:131`, `:136`, `:160-162`) and `…/saveimport/SaveProgressCollector.kt` bounds an item leaf's depth (`MAX_ITEM_LEAF_DEPTH`, `:294`), but nothing bounds the bytes read: the reviews of #267 and #286 measured heap growing about 5 to 21 times per byte of save. Count the farm file's bytes as the parser reads them (a counting `InputStream` around what `SaveXmlReader.read` hands the parser, after the prolog check) and refuse past `SaveXmlReader.MAX_FARM_BYTES` with a new `SaveParseError.TooLarge` (`…/saveimport/SaveHeader.kt:78-89`). Set the ceiling from a measurement on the 10 MB fixture (`SaveFixtures.tenMegabyteFarm`, below): the peak heap of one read of it on the JVM (`Runtime` used memory sampled, or the allocation the reviews used), recorded in the KDoc with the factor and the ceiling chosen (about 100 MB unless the measurement argues otherwise; the largest real save the reviews saw is under 30 MB).
- **14.1.1, an item ceiling.** The collector keeps every item and list entry a rule reads (`SaveProgressCollector.kt:220-228`, `owner.items` / `owner.list`); count them per read and refuse past `SaveProgressCollector.MAX_KEPT_ENTRIES` with `SaveParseError.TooLarge` (a sink must not throw any other exception, `SaveXmlReader.kt:44-48`: the reader already unwraps a `SaveParseError`). The value is set from the count the 10 MB fixture and `coop16` keep (recorded), with a wide margin.
- **14.1.1, out-of-memory.** `SaveImportModel`'s read (`…/saveimport/SaveImportModel.kt:401-420`) catches `Exception` only; an `OutOfMemoryError` thrown by the read is caught there too and shown as `SaveParseError.TooLarge`'s message (the read's own allocations are dropped with it). `message(error)` (`:601-621`) gains the `TooLarge` case: title "Save too large", text "This save is too large for the app to read." (Android-only copy, English; D9's translations come in S9).
- **14.1.2** Android's Expat before 2.6.0 re-parses a large unfinished token on every buffer fill (CVE-2023-52425, quadratic in the token's length). The prolog guard (`SaveXmlReader.kt:67-71`, `checkProlog`) covers only the prolog. Record in the threat-model KDoc (`:67-76`) the Android releases whose `external/expat` is older than 2.6.0 (read from AOSP's Gitiles, `https://android.googlesource.com/platform/external/expat/+/refs/tags/android-<N>.0.0_r1/METADATA`, its `version` field, or `README.version` on tags older than `METADATA`; one tag per Android release from `minSdk` up, each URL cited in the KDoc), and bound the token: the same counting stream refuses (`MalformedXml` at the current line) a markup token longer than `SaveXmlReader.MAX_TOKEN_UNITS`, a length no game save comes near (its longest tag, measured on the committed fixtures, recorded). Text between tags is not a single Expat token past a buffer fill and is not bounded; the test below times one multi-megabyte text node to show it.
- **14.1.2, the token scanner.** A `>` alone does not end a token: it can sit inside a quoted attribute value or a comment, and a CDATA section ends only at `]]>`. The counting stream runs a small state machine over **code units in the encoding `checkProlog` detected** (`charsetOf`, `SaveXmlReader.kt:408-416`: UTF-16BE or UTF-16LE by the BOM or the BOM-less `<?` autodetect, else UTF-8; UTF-16 farms are read today, `SaveHeaderRulesTest.kt:291, 352`) and counts the current token's length, in code units, in every state but `TEXT`:
  - `TEXT` → `<` starts a token: `<!--` enters `COMMENT`, `<![CDATA[` enters `CDATA`, `<?` enters `PI`, `<!` (a doctype or declaration) and any other `<` enter `TAG`.
  - `TAG`: `"` enters `TAG_DQ`, `'` enters `TAG_SQ`, `>` ends the token (back to `TEXT`).
  - `TAG_DQ` until the matching `"`, `TAG_SQ` until the matching `'` (each back to `TAG`; a `>` inside is counted, not an end).
  - `COMMENT` until `-->`; `CDATA` until `]]>`; `PI` until `?>` (each back to `TEXT`).
  - A doctype's internal subset (`[` … `]`) is refused already by the prolog guard (`checkProlog`), so `TAG` needs no bracket state.
  - Past `MAX_TOKEN_UNITS` code units in any counting state, the stream throws `MalformedXml` at the current line. The ceiling counts code units, so a UTF-16 token of N units is 2N bytes; it is set from the fixtures' longest tag in units, the same for both encodings.
  - Delimiters are matched as whole code units. In UTF-16 a delimiter is one 16-bit unit (`0x003E`), read in the detected byte order: U+3E22 is the bytes `22 3E` in UTF-16LE, a byte scanner would see a `"` and a `>` there, the unit scanner sees one unit that matches neither. In UTF-8 the delimiters are ASCII and every byte of a multi-byte sequence is 0x80 or above, so no such byte matches one; this holds for UTF-8 only.
- **14.1.10** `test/…/saveimport/SaveSnapshotPerformanceTest.kt:27-50` and `test/…/saveimport/SaveImportHeaderPerformanceTest.kt:27-51` each build iOS's 10 MB filler file by hand: move the builder to `SaveFixtures.tenMegabyteFarm(directory: File): File` (`test/…/saveimport/SaveFixtures.kt`) and call it from both. `test/…/saveimport/SaveImportHeaderTest.kt:26` keeps its own `folderName = "Mira_413298771"` beside `SaveFixtures.FOLDER_NAME` (`SaveFixtures.kt:12`): use the shared one.

## Out of scope

- Device timing of Expat on an emulator: DECISIONS A4 keeps the emulator to exit demos; A21 was a one-off. This ticket bounds the token by construction and records the affected releases; a device run needs its own exception (BACKLOG, if wanted).
- The number parsing and mapping rules (ASV-549). The import's write path (ASV-549).

**Files:** `…/saveimport/SaveXmlReader.kt`, `…/saveimport/SaveProgressCollector.kt`, `…/saveimport/SaveHeader.kt`, `…/saveimport/SaveImportModel.kt`; tests `test/…/saveimport/{SaveFixtures,SaveSnapshotPerformanceTest,SaveImportHeaderPerformanceTest,SaveImportHeaderTest,SaveImportReaderTest}.kt`, new `test/…/saveimport/SaveReaderLimitsTest.kt`. No golden changes. About 410 lines (the scanner states, the UTF-16 unit reader and their cases add about 80).

## Acceptance criteria

- [ ] `SaveReaderLimitsTest.aFarmFilePastTheByteCeiling_isRefusedAsTooLarge`: a stream of `MAX_FARM_BYTES + 1` bytes of a well-formed save shape (generated, never kept in memory whole) is refused with `SaveParseError.TooLarge`; the 10 MB fixture reads.
- [ ] `SaveReaderLimitsTest.moreKeptEntriesThanTheCeiling_isRefusedAsTooLarge`: a generated save whose kept entries pass `MAX_KEPT_ENTRIES` by one is refused; one at the ceiling reads.
- [ ] `SaveReaderLimitsTest.aMarkupTokenPastTheCeiling_isRefusedAsMalformed` (a 4 MB attribute value; a 4 MB comment; a 4 MB CDATA section; a 4 MB processing instruction) is refused as `MalformedXml` within 2 s wall time, and `SaveReaderLimitsTest.aMultiMegabyteTextNode_readsInLinearTime` (a 4 MB text node outside any path a rule reads) reads; each fails with the bound removed (recorded).
- [ ] `SaveReaderLimitsTest.aLongAttributeFullOfGreaterThans_isStillOneToken`: a double-quoted attribute value of `MAX_TOKEN_UNITS + 1` bytes made of `a>a>…`, and the same in single quotes, are each refused; a value of the same shape under the ceiling reads.
- [ ] `SaveReaderLimitsTest.aLongCommentFullOfGreaterThans_isStillOneToken`: a comment of `MAX_TOKEN_UNITS + 1` bytes made of `->->…` (every `>` not preceded by `--`) is refused; a CDATA section holding `]>]>…` past the ceiling is refused; each under the ceiling reads.
- [ ] `SaveReaderLimitsTest.aUtf16AttributeOfLookalikeUnits_isStillOneToken`: a UTF-16LE farm (BOM `FF FE`) and a UTF-16BE farm (BOM `FE FF`), each with a double-quoted attribute of `MAX_TOKEN_UNITS + 1` units alternating U+3E22 and U+3E3E (bytes that read as `"` and `>` to a byte scanner in one byte order or the other), are each refused as `MalformedXml`; the same under the ceiling reads; each fails with a byte scanner (recorded).
- [ ] `SaveReaderLimitsTest.anOutOfMemoryRead_showsTheTooLargeMessage` drives `SaveImportModel` with a `read` that throws `OutOfMemoryError` and asserts the failure reads "Save too large"; fails on the old `catch (Exception)` (recorded).
- [ ] `SaveSnapshotPerformanceTest.testATenMegabyteFarmFileSnapshotsInUnderFiveSeconds` and `SaveImportHeaderPerformanceTest.testATenMegabyteFarmFileParsesItsHeaderInUnderFiveSeconds` build their file through `SaveFixtures.tenMegabyteFarm` and pass in `./gradlew performanceTest`; `grep -n "Decoy" app/src/test/java/com/pickledgames/stardewvalleyguide/saveimport/*PerformanceTest.kt` finds nothing. `SaveImportHeaderTest` has no `folderName` of its own.
- [ ] The KDoc records the byte and entry measurements, the two ceilings, `MAX_TOKEN_UNITS` with the fixtures' longest tag, and the Android releases with Expat older than 2.6.0 with their AOSP tags.
- [ ] Every existing `saveimport` test green, unchanged except the three files named in 14.1.10.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports 0 iOS lines (Android-only bounds; iOS has none). | Same shape as ASV-498's Android-only bounds (D1 holds for what iOS reads; these refuse only files iOS's own memory would also struggle with). |
| The ceilings are set far above any real save (about 100 MB; the measured entry count with a wide margin). | A real save iOS reads must still read (D1); the ceilings stop crafted or corrupt files, not players. |
| "Save too large" is new English copy, Android only. | iOS has no such state; an `OutOfMemoryError` crash is worse than a message. Alpha fence: wording is not asked (S9 polishes and translates, D9). |
| Expat is bounded by a markup-token ceiling in the stream, not timed on a device. | DECISIONS A4 (no emulator outside exit demos); the bound makes the quadratic case impossible whatever the release. |
| (Gate review) The token scanner tracks quotes, comments, CDATA and processing instructions. | A `>`-only scan is bypassed by a `>` inside a quoted value or a comment, and CDATA ends only at `]]>`. |
| (Delta review) The scanner reads UTF-16 farms as 16-bit units, not refused. | UTF-16 farms are read today (`SaveHeaderRulesTest.kt:291, 352`); refusing them would break a save iOS reads (D1). |
| (Gate review) 14.1.3 and 14.1.4 stay in ASV-549. | The scanner adds about 80 lines here (about 410, under the 500 budget); ASV-549 is unchanged. |
| 14.1.10 rides here. | The shared 10 MB builder is the fixture 14.1.1's measurement uses. |
| `SaveImportModel.kt` is edited here (the message and the catch); ASV-543 edits only the route file, ASV-549 only `SaveImportModelTest.kt`. | One owner per file per stage; the three stay unordered. |
| Lands in sprint 7a, before any sprint-7b Island-lane edit of `saveimport/**`. | BRIEF: the walnut import may edit `saveimport/**`. |

## Close-out

(Implementer fills.)
