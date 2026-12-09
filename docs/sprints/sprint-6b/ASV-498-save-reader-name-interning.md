# ASV-498: Harden the save reader against Android's element-name interning

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-488 (`SaveXmlReader.kt`'s name and attribute bounds, `SaveProgressCollector.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Save import (file picker)
**iOS reference (at `034ccf35`):** none. Android only: iOS reads with `XMLParser`, which has no JNI global-reference table. This hardens ASV-474's `SaveXmlReader` (`SaveXMLReader.swift` is its iOS counterpart) against files crafted to crash or stall the import.

## Background

These were measured on an API 35 emulator in the round-3 review of #267 (ASV-488). The JVM tests cannot see them.

- Android's Expat wrapper (`org.apache.harmony.xml.ExpatParser`) interns every distinct element name, and every attribute name fetched with `getQName`, as one JNI global reference. ART's global-reference table holds **51,200**; an overflow aborts the process (SIGABRT, "global reference table overflow").
- Its intern table has **128 buckets** and a 31-multiplier hash, so names that collide make the parse quadratic.

| Row | Input | Effect | Status |
|---|---|---|---|
| a | about 51,000 distinct element names (448 KB) | process aborts | open (on master before ASV-488) |
| b | colliding names (7.92 MB) | parse takes 13 s (quadratic) | open (on master before ASV-488) |
| c | one element with 52,000 distinct attribute names | aborts even the header-only read and the `SaveGameInfo` preview | fixed in ASV-488 (`SaveXmlReader.MAX_ATTRIBUTES` = 64, checked before any `getQName`) |
| d | a test with 60,000 distinct leaf names | passes on the JVM, would abort on Android | fixed in ASV-488 (the tests reuse 100 names) |

## Scope

Under `…/saveimport/`:

- `SaveXmlReader.kt`: harden against rows a and b. Choose one, and record the choice in the Decisions table:
  - a bound on the number of distinct element and attribute names in one read, refused as `SaveParseError.MalformedXml`;
  - a move to a pure-Java pull parser, which has no JNI intern table. The prolog check (`checkProlog`) stays either way.
- Calibrate any bound on real saves: the most distinct names in a real PC, mobile and modded save, with a wide margin. Record the numbers.
- Verify once on an emulator (A4 exception, like A8, under the PROCESS emulator lock): rows a and b no longer abort or stall.

## Out of scope

- The collector's rules (ASV-488, ASV-482).
- The name-length ceiling and the attribute bound (both shipped in ASV-488).

**Files:** `…/saveimport/SaveXmlReader.kt`; `test/…/saveimport/SaveHeaderRulesTest.kt` (or a new rules test); the ticket md. About 200 lines.

## Acceptance criteria

- [ ] A file at the bound reads. One over the bound is `MalformedXml`, tested through the header read, the snapshot and the `SaveGameInfo` preview. If the parser is replaced instead, the same three reads are tested with rows a and b's shapes.
- [ ] The bound's calibration (real PC, mobile and modded saves) is recorded in the Decisions table.
- [ ] One emulator run of rows a and b is recorded: no abort, and linear time.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Planning) Split from ASV-488. ASV-488 fixes only what it introduced (row c, and the test in row d); rows a and b were on master before it. | A 3-juror jury, unanimous, in the round-3 review of #267. |
| (Planning) ASV-486 (the import screen) depends on this ticket, so the import cannot ship with rows a and b open. | Same review. |

## Close-out

(Implementer fills.)
