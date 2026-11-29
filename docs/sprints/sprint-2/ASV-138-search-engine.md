# ASV-138: Port the search index and ranking

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-137 |

**Parity row:** `docs/parity/MATRIX.md` → Global search
**iOS reference (at `034ccf35`):** `Packages/SearchFeature/Sources/SearchFeature/SearchEngine.swift:1-308` (`SearchResults` groups; limits 50 rows, 128 chars, 8 terms, 16 variants; tiers exact → prefix → token-prefix title → token-prefix keyword → fuzzy title → fuzzy keyword; per-term match bytes; tie-break shorter title, then title, then specific kind before `item`; synonyms as whole-query and per-term rewrites, expansions never fuzzy; one row per item id; groups ordered by their best row); `Packages/GuideData/Sources/GuideData/GDSearch.swift:17-59` (`GDSearchKind` 17 cases, `GDSearchEntity`, `GDSynonym`, `SearchEntityProviding`); tests `SearchEngineTests.swift:96-371` (fixture cases), `SearchPerformanceTests.swift`.

## Scope

- `search/SearchModel.kt`: `SearchKind` (all 17 iOS cases, iOS raw values), `SearchEntity(id, kind, title, subtitle, keywords, itemId)`, `Synonym(term, expansions)`, `fun interface SearchEntityProvider { suspend fun searchEntities(): List<SearchEntity> }`.
- `search/SearchEngine.kt`: the index and `search(query): SearchResults`, a 1:1 port (sorted word list, postings with the keyword bit, word runs by length with letter sets, the fuzzy scan).

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/search/{SearchModel,SearchEngine}.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/search/{SearchEngineTest,SearchPerformanceTest}.kt`.

## Out of scope

- Real content (ASV-139). The screen (ASV-142).

## Acceptance criteria

- [ ] `SearchEngineTest` ports iOS `SearchEngineTests.swift` cases 96-371 by name **except** `testEditDistance` (278-297, ASV-137): the ranking cases and the engine-level `SearchNormalisationTests` (166-227) and `SearchFuzzyTests` (227-277), which call `engine(...).search` (tiers order, title beats keyword, every term must match, any order, grouping, 50-row cap and refill, same title different items both shown, synonym whole/part term, expansion not fuzzy, literal outranks synonym, long word no match, paste limit, 8-term limit, empty index, empty query).
- [ ] `SearchPerformanceTest`: a padded 2,500-entity corpus and the 50 iOS representative queries (`SearchPerformanceTests.swift:121-131`) each answer in under **100 ms (after one untimed warm-up pass)** (iOS `testFiftyRepresentativeQueriesStayUnderBudget`, `SearchPerformanceTests.swift:100,112-138`); the slowest is printed.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
