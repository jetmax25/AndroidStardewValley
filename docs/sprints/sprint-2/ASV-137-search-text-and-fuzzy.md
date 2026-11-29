# ASV-137: Port search's text folding and edit distance

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Global search
**iOS reference (at `034ccf35`):** `Packages/SearchFeature/Sources/SearchFeature/SearchText.swift:1-80` (`SearchText.tokens`: diacritic, case and width folding, apostrophes `' ’ ‘ ʼ \`` dropped, other non-letter/digit a break, UTF-8 bytes; `FuzzyRule`: <4 → 0 edits, 4–7 → 1, ≥8 → 2; `FuzzyTerm`: Myers bit-vector Levenshtein, ≤64 bytes); tests `SearchEngineTests.swift:172-300` (folding and distance cases).

## Scope

- `search/SearchText.kt`: `tokens(text): List<ByteArray>` (Unicode NFD + strip marks + full-width fold + lowercase with `Locale.ROOT`), `FuzzyRule`, `FuzzyTerm` (bit-vector, `ULong`/`Long`), exactly as iOS.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/search/SearchText.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/search/SearchTextTest.kt`.

## Out of scope

- The index and ranking (ASV-138).

## Acceptance criteria

- [x] `SearchTextTest` ports iOS `testEditDistance` (`SearchEngineTests.swift:278-297`, `FuzzyTerm` direct, including nil past 64 bytes) and tests `tokens`/`FuzzyRule` directly with the inputs of iOS `SearchNormalisationTests` and `SearchFuzzyTests` (166-277; their engine-level assertions are ASV-138's): case and diacritics fold both ways, apostrophe dropped not a break (`Farmer's` → `farmers`), curly apostrophe too, punctuation breaks words, punctuation alone is no token, full-width letters fold, non-Latin letters kept, an emoji is a break; edit-distance table of `testEditDistance` including insertion and deletion; 3 letters 0 edits, 4 → 1, 7 → 1, 8 → 2.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The fold is rebuilt from Foundation's measured behaviour, not only "NFD + strip all marks + lowercase": full case folding (`ß`→`ss`, `ﬁ`→`fi`, σ never ς), marks `U+0300`–`U+036F` dropped after any base, other non-spacing/enclosing marks dropped only after a base below `U+0500`, then NFC. | Running the iOS fold with `swift` on macOS showed Foundation keeps Japanese dakuten, Devanagari virama and Arabic vowel marks, and keeps Hangul as syllables; stripping every mark after NFD would differ for ja and other scripts. Recorded outputs are pinned in `foldMatchesFoundation`. |
| Width fold: `U+FF01`–`U+FF5E` → ASCII; `U+FF61`–`U+FF9D` and `U+FFE0`–`U+FFEE` by NFKC; half-width sound marks and half-width Hangul left as they are. | Matches Foundation for the cases measured; the remaining half-width Hangul mapping (Foundation gives conjoining jamo) is not reachable from the English corpus. |
| "Numeric" = `Character.getNumericValue != -1` or a general category `Nd`/`Nl`/`No`. | Closest JVM equivalent of Swift's `numericType != nil`; checked on `²`, `½`, `①`. |
| `FuzzyTerm` is a class with a private constructor and `FuzzyTerm.of(bytes): FuzzyTerm?` (Swift's failable `init?`); `distance(word: ByteArray)` over `Long` bits. | Kotlin has no failable constructor; `Long` arithmetic wraps like Swift's `&+`. |

## Close-out

- `search/SearchText.kt`: `SearchText.tokens`, `FuzzyRule.allowedEdits`, `FuzzyTerm` (Myers bit-vector, ≤ 64 bytes, `null` past that) ported from iOS `SearchText.swift` at `034ccf35`.
- `SearchTextTest` (19 tests, all green): `testEditDistance` verbatim, every `SearchNormalisationTests` input at token level, every `SearchFuzzyTests` input as `FuzzyRule` + distance, plus Foundation fold outputs recorded with `swift` on macOS.
- Validate command: `BUILD SUCCESSFUL`, reference data, images, guidedata manifest and v4 id map checks all ok.
