# ASV-137: Port search's text folding and edit distance

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Global search
**iOS reference (at `034ccf35`):** `Packages/SearchFeature/Sources/SearchFeature/SearchText.swift:1-80` (`SearchText.tokens`: diacritic, case and width folding, apostrophes `' ’ ‘ ʼ \`` dropped, other non-letter/digit a break, UTF-8 bytes; `FuzzyRule`: <4 → 0 edits, 4–7 → 1, ≥8 → 2; `FuzzyTerm`: Myers bit-vector Levenshtein, ≤64 bytes); tests `SearchEngineTests.swift:172-300` (folding and distance cases).

## Scope

- `search/SearchText.kt`: `tokens(text): List<ByteArray>` (Unicode NFD + strip marks + full-width fold + lowercase with `Locale.ROOT`), `FuzzyRule`, `FuzzyTerm` (bit-vector, `ULong`/`Long`), exactly as iOS.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/search/SearchText.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/search/SearchTextTest.kt`.

## Out of scope

- The index and ranking (ASV-138).

## Acceptance criteria

- [ ] `SearchTextTest` ports iOS `testEditDistance` (`SearchEngineTests.swift:278-297`, `FuzzyTerm` direct, including nil past 64 bytes) and tests `tokens`/`FuzzyRule` directly with the inputs of iOS `SearchNormalisationTests` and `SearchFuzzyTests` (166-277; their engine-level assertions are ASV-138's): case and diacritics fold both ways, apostrophe dropped not a break (`Farmer's` → `farmers`), curly apostrophe too, punctuation breaks words, punctuation alone is no token, full-width letters fold, non-Latin letters kept, an emoji is a break; edit-distance table of `testEditDistance` including insertion and deletion; 3 letters 0 edits, 4 → 1, 7 → 1, 8 → 2.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
