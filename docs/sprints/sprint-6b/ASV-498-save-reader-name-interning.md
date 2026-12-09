# ASV-498: Harden the save reader against Android's element-name interning

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-488 (`SaveXmlReader.kt`: the element-name ceiling, the attribute bounds, `SaveXmlAttributes`) |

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

- [ ] **Bound option:** a file at the bound reads; one over the bound is `MalformedXml`. Both are tested on the JVM through the header read, the snapshot and the `SaveGameInfo` preview.
  **Parser option:** the same three reads are verified on the emulator with rows a and b's shapes. Those shapes cannot fail on the JVM, so a JVM test does not count.
- [ ] If a bound is chosen, it has a stated floor well above about 1,000 distinct element names, and that basis is recorded in the Decisions table. The basis is the game's `XmlSerializer` type and member names counted from a known 1.6 save schema, or real saves supplied by The Developer. It also has a ceiling sized for two or three unfinalized parsers within the 51,200-entry table. A JVM test shows a file with the floor's count of distinct names reads. The parser option needs no bound.
- [ ] One emulator run of rows a and b is recorded, including consecutive reads at the bound. Pass means no abort, and linear time: doubling the input takes at most about 2.5 times as long. For the bound option, row b is also measured at the bound with 256-character names and must stay within the stated multiple of an honest-shaped 8 MB read.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from ASV-488. ASV-488 fixes only what it introduced: row c, and the test in row d. Rows a and b were on master before it. | A unanimous 3-juror jury in the round-3 review of #267. |
| (Planning) ASV-486 (the import screen) depends on this ticket, so the import cannot ship with rows a and b open. | Same review. |

## Close-out

(Implementer fills.)
