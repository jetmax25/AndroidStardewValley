# ASV-498: Harden the save reader against Android's element-name interning

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-488 (`SaveXmlReader.kt`: the element-name ceiling, the attribute bounds, `SaveXmlAttributes`) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** none. This is Android only: iOS reads with `XMLParser`, which has no JNI global-reference table. The ticket hardens ASV-474's `SaveXmlReader` (iOS counterpart: `SaveXMLReader.swift`) against files crafted to crash or stall the import.

## Background

These numbers were measured on an API 35 emulator in the round-3 and round-4 reviews of #267 (ASV-488). The JVM tests cannot see them.

- Android's Expat wrapper (`org.apache.harmony.xml.ExpatParser`) interns every distinct element name as one JNI global reference. It does the same for every attribute name fetched with `getQName`.
- ART's global-reference table holds **51,200**. An overflow aborts the process (SIGABRT, "global reference table overflow").
- The wrapper's intern table has **128 buckets** and a 31-multiplier hash, so names that collide make the parse quadratic.

| Row | Input | Effect | Status |
|---|---|---|---|
| a | about 51,000 distinct element names (448 KB) | the process aborts | open: this ticket (on master before ASV-488) |
| b | colliding element names (7.92 MB) | the parse takes 13 s (quadratic) | open: this ticket (on master before ASV-488) |
| c | attribute names: one element with 52,000 distinct names, or many elements (800 × 64, 30,000 × 2) | aborted the header, snapshot, items and preview reads at ASV-488's round-3 head | settled in ASV-488: with no sink, no attribute name is fetched. The sink reads attributes on demand (`SaveXmlAttributes`), and the collector asks only a `GameLocation` for `type`. A read is refused once it has fetched more than `MAX_ATTRIBUTES` (64) distinct attribute names, and an element with more than 64 attributes is refused from the count alone. |
| d | a test with 60,000 distinct leaf names | passes on the JVM, would abort on Android | settled in ASV-488 (its tests reuse 100 names) |

## Scope

Under `…/saveimport/`:

- `SaveXmlReader.kt`: harden against rows a and b, for **element names only**; ASV-488 settled attribute names. Choose one option, and record the choice in the Decisions table:
  - **A bound** on the number of distinct element names in one read, refused as `SaveParseError.MalformedXml`.
    - The fixtures are synthetic (59 distinct element names) and are not a basis. A real 1.6 farm file is estimated at about 1,000 distinct element names.
    - State a floor well above that estimate. The basis is the game's `XmlSerializer` type and member names, counted from a known 1.6 save schema, or real saves if The Developer can supply them. Record the basis.
    - State a ceiling tied to the 51,200-entry table (see the next bullet).
    - Add a JVM test that a file with the floor's count of distinct names reads.
    - Interned names stay in ART's table until GC finalizes the parser (measured 277 → 352 → 277 entries). Size the bound for two or three unfinalized parsers at once.
    - A distinct-name bound may not close row b: the cost is bound × name length × elements. Measure row b at the chosen bound with 256-character names (`MAX_NAME_LENGTH`) on the emulator, against an absolute budget: a stated multiple of the time an honest-shaped 8 MB save read takes on the same emulator.
  - **A pure-Java pull parser**, which has no JNI intern table. It needs no bound.
    - It changes `app/build.gradle` and `gradle/libs.versions.toml`.
    - It must re-prove every ASV-474 hardening case (`SaveHeaderRulesTest`: the prolog check, entities, DTDs, encodings, deep nesting).
    - Either keep a SAX-shaped `startElement(…, Attributes)` seam on `SaveXmlReader`, or edit the three SAX-driven tests in `SaveProgressRulesTest.kt` (`tooManyAttributesAreRefusedBeforeAnyNameIsRead`, `noAttributeNameIsFetchedWithoutASinkOrOffALocation`, `theAttributeNamesFetchedInOneReadAreBounded`). That edit is the one exception to the rule below.
    - The attribute bounds (`MAX_ATTRIBUTES` per element and per read) stay with either option. Record whether they are still needed with the new parser.
- `checkProlog` stays, whichever option is chosen.
- Rules for this ticket:
  - Add no new `getQName`, `getLocalName` or `getURI` call on attributes. Each one interns on Android; only `SaveXmlAttributes.value` fetches names.
  - Stay out of `SaveProgressCollector.kt` and `SaveProgressRulesTest.kt`; those belong to ASV-488 and ASV-482. The one exception is the parser option's three seam tests above.
- Verify once on an emulator, under the PROCESS emulator lock. That is an A4 exception like A8, so add a row to `docs/parity/DECISIONS.md`.
  - **Cheap recipe:**
    1. Compile the `saveimport` sources and a small `main` that reads a crafted file.
    2. Run `d8` over them with kotlin-stdlib.
    3. `adb push` the jar, then run `adb shell CLASSPATH=<jar> app_process <dir> <Main>`.
  - An abort shows as exit code 134 plus a logcat "global reference table overflow" line.
  - Include several consecutive reads at the bound in the run, so unfinalized parsers are counted.
- **Known gap, recorded, not fixed here:** Expat before 2.6.0 reparses large tokens quadratically (CVE-2023-52425). That affects older devices (minSdk 29), and an API 35 emulator cannot show it.

## Out of scope

- The collector's rules (ASV-488, ASV-482).
- The element-name length ceiling and the attribute-name bounds (ASV-488).

**Files:**
- `…/saveimport/SaveXmlReader.kt`
- `test/…/saveimport/SaveHeaderRulesTest.kt`, or a new rules test
- `docs/parity/DECISIONS.md` (the emulator-use row)
- for the parser option only: `app/build.gradle` and `gradle/libs.versions.toml`
- the ticket md

About 200 lines.

## Acceptance criteria

- [x] **Bound option:** a file at the bound reads; one over the bound is `MalformedXml`. Both are tested on the JVM through the header read, the snapshot and the `SaveGameInfo` preview.
  **Parser option:** the same three reads are verified on the emulator with rows a and b's shapes. Those shapes cannot fail on the JVM, so a JVM test does not count.
- [x] If a bound is chosen, it has a stated floor well above about 1,000 distinct element names, and that basis is recorded in the Decisions table. The basis is the game's `XmlSerializer` type and member names counted from a known 1.6 save schema, or real saves supplied by The Developer. It also has a ceiling sized for two or three unfinalized parsers within the 51,200-entry table. A JVM test shows a file with the floor's count of distinct names reads. The parser option needs no bound.
- [x] One emulator run of rows a and b is recorded, including consecutive reads at the bound. Pass means no abort, and linear time: doubling the input takes at most about 2.5 times as long. For the bound option, row b is also measured at the bound with 256-character names and must stay within the stated multiple of an honest-shaped 8 MB read.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from ASV-488. ASV-488 fixes only what it introduced: row c, and the test in row d. Rows a and b were on master before it. | A unanimous 3-juror jury in the round-3 review of #267. |
| (Planning) ASV-486 (the import screen) depends on this ticket, so the import cannot ship with rows a and b open. | Same review. |
| **Option: the bound.** `SaveXmlReader.MAX_ELEMENT_NAMES` = 8192: one read may hold at most 8,192 distinct element names, counted as written (prefix included); one more is `MalformedXml` with its line, checked in `startElement` after the name-length check. The pure-Java pull parser was not taken. | The bound meets the floor, the ceiling and row b's budget (the next rows and the emulator table). The parser option would swap the parser under every ASV-474 hardening case (each re-proved against a new parser), edit two single-writer hotspots (`app/build.gradle`, `gradle/libs.versions.toml`), and its JVM tests would run the `kxml2` artifact, not Android's patched `KXmlParser`, so the JVM would again not test the parser that ships. |
| Floor basis (an **estimate**, not a count): a real 1.6 farm file holds about 1,000 distinct element names, the game's `XmlSerializer` member and type names. No real save is in either repo and no 1.6 schema count was available; the fixtures are synthetic (17 to 56 distinct names per file, `grep -o '<[A-Za-z_][^ />]*' … \| sort -u \| wc -l`). 8,192 is about eight times the estimate. `SaveElementNamesRulesTest.aFileAtTheBoundReadsThroughEveryRead` reads a file with exactly 8,192 through the header read, the snapshot and the preview. | Ticket Scope. A real save from The Developer would turn the estimate into a count; nothing else changes. |
| Ceiling: a read interns at most `MAX_ELEMENT_NAMES + 1` element names and `MAX_ATTRIBUTES + 1` attribute names (8,258). Three unfinalized parsers (one import's header, snapshot and preview reads) hold 24,774 of ART's 51,200 entries; six hold 49,548. Pinned by `theBoundHasItsFloorAndItsCeiling`. | Interned names are released only when GC finalizes the parser (Background). |
| Row b budget: a read at the bound with 256-character colliding names may take at most **20 times** an honest-shaped 8 MB read on the same emulator. Measured at the head: honest 8 MB at most 285 ms (budget 5.7 s); 8 MB at the bound at most 2,673 ms (about 9.4 times; 2,857 ms, about 10 times, in an earlier run the same session). 4,096 was measured as an alternative (1,230 ms at 8 MB) and not taken: its floor would be only four times the estimate. | 20 times keeps a crafted 8 MB file to a few seconds off the main thread, against 13 s (row b) to 21 s (this run's master control) before; past the bound's names the cost grows linearly. |
| Reading of "doubling takes at most about 2.5 times": it holds for every doubling whose smaller file already holds the bound's names (2 → 4 → 8 MB: 1.6 and 1.9 times at the bound; the all-distinct shape is refused at about the same time from 4 MB on). From 1 to 2 MB it is 3.6 times, as on master: with 256-character names a file under about 2.1 MB holds fewer than 8,192 names, so each name is new and the cost climbs to the bound's (quadratic by construction there, capped at about 1.1 s). | Recorded so the reviewer can check the box against the numbers. |
| A name counts as written (`qName`, prefix included), not by local name: Android interns the name as written, so `p:e1` and `e1` are two entries. The refusal comes after Android has interned the 8,193rd name, so a read holds at most `MAX_ELEMENT_NAMES + 1`. | `aPrefixedNameCountsAsItIsWritten`; mutation M3. |
| The attribute bounds (`MAX_ATTRIBUTES`, per element and per read) stay as ASV-488 left them: Android's Expat parser stays, so they are still needed. No `getQName`, `getLocalName` or `getURI` call was added. | Ticket Scope. |
| Tests in a new `SaveElementNamesRulesTest.kt` (the ticket's "or a new rules test"); `SaveHeaderRulesTest.kt` and `SaveProgressRulesTest.kt` are untouched. | Keeps ASV-474's file as it is. |

## Close-out

**Files:** `SaveXmlReader.kt` (the bound and its KDoc), new `test/…/saveimport/SaveElementNamesRulesTest.kt` (8 tests), `docs/parity/DECISIONS.md` (A21, the emulator-use row), this ticket. No other file.

**JVM tests** (`SaveElementNamesRulesTest`): at the bound, every read reads; one name over, every read is `MalformedXml` at the over name's line (header and snapshot line 6, preview line 5); rows a's counts (52,000 and 60,000) are refused; a repeated name counts once; a prefixed name counts as written; the bound is per read (three rounds of different names at the bound); the floor and ceiling arithmetic; colliding names at the bound (8 MB, one `String.hashCode`) read inside a 20 s test timeout with the values asserted.

**Emulator run** (2026-12-09, 16:23 to 16:35 EST; AVD `Medium_Phone_API_35`, API 35, `-no-window -read-only -no-snapshot-save -no-audio -no-boot-anim`, under `~/.asv-emulator.lock`). The `saveimport` classes compiled at the code commit (`6606291c`; later commits change only docs), `d8` with kotlin-stdlib 2.4.21, run as `adb shell CLASSPATH=<jar> app_process -Xmx512m <dir> Asv498Main …`. Each crafted file puts the required fields after the crafted body, so an OK read has read it all. Times are one read each (ms), header / snapshot / preview.

| Case | Input | master (control) | head |
|---|---|---|---|
| control | row a, 52,000 distinct names, header | exit 134, logcat "global reference table overflow (max=51200)" | — |
| a | 52,000 distinct names (457 KB) | aborts (above) | `MalformedXml(2)` ×3: 34 / 38 / 34 |
| a | 60,000 distinct names (529 KB) | — | `MalformedXml(2)` ×3: 36 / 44 / 30 |
| b, all distinct | 256-char colliding names, 1 MB (3,862 names) | OK 241 / 199 / 197 | OK 275 / 213 / 206 |
| b, all distinct | 2 MB (7,723) | OK 872 / 752 / 755 | OK 1,137 / 826 / 791 |
| b, all distinct | 4 MB (15,445) | OK 4,465 / 3,122 / 3,070 | `MalformedXml(2)` ×3: 1,239 / 1,108 / 856 |
| b, all distinct | 8 MB (30,889) | OK 20,906 / 13,345 / 12,627 | `MalformedXml(2)` ×3: 1,266 / 889 / 863 |
| b at the bound | 256-char colliding names cycled, 8,180 + the document's own (8,192 in a farm file), 1 MB, two reads each | — | OK 275, 222 / 219, 212 / 214, 210 |
| b at the bound | 2 MB | — | OK 994, 785 / 793, 780 / 740, 713 |
| b at the bound | 4 MB | — | OK 1,704, 1,230 / 1,236, 1,239 / 1,286, 1,338 |
| b at the bound | 8 MB | — | OK 2,673, 2,321 / 2,251, 2,211 / 2,338, 2,370 |
| honest | 8 MB of the performance test's filler locations, two reads each | header 203 to 216, snapshot 233 to 254 | OK 277, 234 / 285, 260 / 223, 216 |
| consecutive | 20 × header, then 20 × snapshot, then 20 × preview of one file at the bound (8,180 short names), one process | — | 60 / 60 OK, 15 to 81 ms each; no overflow line in logcat |
| ASV-488 attributes | 800 `GameLocation` × 64 distinct names | — | OK / `MalformedXml(2)` / OK |
| ASV-488 attributes | 30,000 `GameLocation` × 2 | — | OK / `MalformedXml(2)` / OK |
| ASV-488 attributes | 800 × 64 and 30,000 × 2 off a location | — | OK ×3 |
| ASV-488 attributes | one element with about 52,000 attributes (480 KB) | — | `MalformedXml(2)` ×3 |
| fixtures | the 7 files (5 farm files: header and snapshot; 2 `SaveGameInfo`: preview), 12 outputs | identical to the JVM | identical to the JVM (sha1 `35455c30…` both sides) |

No logcat "global reference table overflow" line in the head run. After the run: the device scratch (`/data/local/tmp/asv498`) was removed, the emulator stopped (`adb emu kill`), the adb server started for the run killed, and the lock removed.

**Mutation proof** (`SaveElementNamesRulesTest` run per mutation, each reverted; `git diff` empty after):

| Mutation of `SaveXmlReader.kt` | Tests that failed |
|---|---|
| M1: the bound check removed | `aFloodOfDistinctNamesIsMalformed`, `oneNameOverTheBoundIsMalformedThroughEveryRead`, `aPrefixedNameCountsAsItIsWritten` |
| M2: `>` → `>=` (one short) | `aFileAtTheBoundReadsThroughEveryRead`, `oneNameOverTheBound…`, `aPrefixedName…`, `aRepeatedNameCountsOnce`, `theBoundIsPerRead`, `collidingNamesAtTheBoundReadInLinearTime` |
| M3: counted by local name | `aPrefixedNameCountsAsItIsWritten` |
| M4: one set shared by every read | `aFileAtTheBound…`, `oneNameOverTheBound…`, `aPrefixedName…`, `aRepeatedName…`, `theBoundIsPerRead`, `collidingNames…` |
| M5: bound raised to 60,000 | `aFloodOfDistinctNamesIsMalformed`, `theBoundHasItsFloorAndItsCeiling`, `collidingNames…` |
| M6: every element counted, not distinct names | `aRepeatedNameCountsOnce`, `collidingNames…` |

**Not verified:** a real 1.6 save (the floor is an estimate, see Decisions); devices older than API 35 (CVE-2023-52425, the known gap in Scope, stays open); the real app process's own global-reference count (the `app_process` baseline was 277 in ASV-488's review).

**Validate:** green at `6606291c` (2026-12-09, `--no-daemon -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.daemon.jvmargs=-Xmx4g`): `assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug` BUILD SUCCESSFUL (8 m 18 s), `performanceTest` BUILD SUCCESSFUL, and the four Python checks exit 0.
