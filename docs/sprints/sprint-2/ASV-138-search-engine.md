# ASV-138: Port the search index and ranking

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-137 |

**Parity row:** `docs/parity/MATRIX.md` → Global search
**iOS reference (at `034ccf35`):** `Packages/SearchFeature/Sources/SearchFeature/SearchEngine.swift:1-308` (`SearchResults` groups; limits 50 rows, 128 chars, 8 terms, 16 variants; tiers exact → prefix → token-prefix title → token-prefix keyword → fuzzy title → fuzzy keyword; per-term match bytes; tie-break shorter title, then title, then specific kind before `item`; synonyms as whole-query and per-term rewrites, expansions never fuzzy; one row per item id; groups ordered by their best row); `Packages/GuideData/Sources/GuideData/GDSearch.swift:17-59` (`GDSearchKind` 17 cases, `GDSearchEntity`, `GDSynonym`, `SearchEntityProviding`); tests `SearchEngineTests.swift:96-371` (fixture cases), `SearchPerformanceTests.swift`.

## Scope

- `search/SearchModel.kt`: `SearchKind` (all 17 iOS cases, iOS raw values), `SearchEntity(id, kind, title, subtitle, keywords, itemId)`, `Synonym(term, expansions)`, `fun interface SearchEntityProvider { suspend fun searchEntities(): List<SearchEntity> }`.
- `search/SearchEngine.kt`: the index and `search(query): SearchResults`, a 1:1 port (sorted word list, postings with the keyword bit, word runs by length with letter sets, the fuzzy scan).

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/search/{SearchModel,SearchEngine}.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/search/{SearchEngineTest,SearchPerformanceTest}.kt`.

## Out of scope

- Real content (ASV-139). The screen (ASV-142).

## Acceptance criteria

- [x] `SearchEngineTest` ports iOS `SearchEngineTests.swift` cases 96-371 by name **except** `testEditDistance` (278-297, ASV-137): the ranking cases and the engine-level `SearchNormalisationTests` (166-227) and `SearchFuzzyTests` (227-277), which call `engine(...).search` (tiers order, title beats keyword, every term must match, any order, grouping, 50-row cap and refill, same title different items both shown, synonym whole/part term, expansion not fuzzy, literal outranks synonym, long word no match, paste limit, 8-term limit, empty index, empty query).
- [x] `SearchPerformanceTest`: a padded 2,500-entity corpus and the 50 iOS representative queries (`SearchPerformanceTests.swift:121-131`) each answer in under **100 ms (after one untimed warm-up pass)** (iOS `testFiftyRepresentativeQueriesStayUnderBudget`, `SearchPerformanceTests.swift:100,112-138`); the slowest is printed.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Words, title keys and synonym keys are held as Latin-1 strings of their UTF-8 bytes. | One char per byte, so equality, hashing, prefix and `compareTo` (unsigned) match iOS's `[UInt8]` keys; a `ByteArray` has no content hash. |
| The 128-character paste limit counts grapheme clusters (`java.text.BreakIterator`). | Swift's `String.prefix(128)` counts `Character`s, not UTF-16 units. |
| Added `FuzzyTerm.distance(ByteArray, offset, length)` to `SearchText.kt`, nothing else there; tested against the whole-array version in `SearchEngineTest.aSliceOfAPackedListMeasuresAsTheWholeWord`. | Orchestrator's note: score packed word runs without copying, as iOS `SearchEngine.swift:221-224`. The test sits in a ticket file rather than `SearchTextTest`. |
| `SearchPerformanceTest`'s unpadded part is built from the committed tables (items, villagers, standard bundles, museum) shaped as iOS's pipeline entities, plus `Synonyms.json`; recipes are left out. | Real providers are ASV-139; this keeps the 50 queries meeting real names and synonym rewrites. |
| Warm-up: all 50 queries once, untimed, then each query timed as the worst of 3 runs (iOS `timed`). | Orchestrator's note (JIT); iOS's repeat count kept. |
| `RealContentSearchTests` (iOS lines 13-95) not ported here. | Outside the ticket's 96-371 range; needs real providers (ASV-139). |

## Close-out

- `search/SearchModel.kt`: `SearchKind` (17 cases, iOS raw values), `SearchEntity`, `Synonym`, `SearchEntityProvider`.
- `search/SearchEngine.kt`: 1:1 port of iOS `SearchEngine` (sorted words, postings with keyword bit, word runs by length with letter sets, fuzzy scan, tiers, variants, grouping).
- Tests: `SearchEngineTest` 41 (40 iOS cases by name + the offset-overload check), `SearchPerformanceTest` 1; all pass. Slowest of 50 queries on 2,500 entities: `sandfissh` 0.39 ms (local, JDK 21).
- Validate command green locally.
