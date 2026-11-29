# ASV-139: Index items, villagers, bundles, recipes and museum entries, and add the search state

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | ASV-120, ASV-138 |

**Parity row:** `docs/parity/MATRIX.md` → Global search
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/GDSearch.swift:61-105` (items: subtitle category, keywords aliases; villagers: id `villager:<name>`, subtitle "Birthday <Season> <day>"; standard bundles only: subtitle room, keywords room + "Community Center"; museum: subtitle and keyword Mineral/Artifact/Lost Book + "Museum", item id); `PipelineGuideDataLoader.swift:503-510` (`recipeEntities`: every recipe, subtitle "Recipe", item id = recipe id); `Synonyms.json`; `Packages/SearchFeature/Sources/SearchFeature/SearchViewModel.swift:1-64` (`SearchState` prompt / noMatch(echo 40 chars + "…") / results; `prepare` builds once per index version; trimmed query); tests `SearchEngineTests.swift:13-95` (`RealContentSearchTests`).

## Scope

- `search/CoreSearchEntities.kt`: the five kinds above from `GuideData` / `ItemGraph`, ids `item:`, `villager:`, `bundle:`, `recipe:`, `museum:`.
- `guidedata/SynonymRows.kt`: `Synonyms.json` row type via `typedTable`.
- `search/SearchViewModel.kt`: `providers: List<SearchEntityProvider>`, `prepare()` on focus (off the main thread), `update(query)`, `state: StateFlow<SearchState>`, `indexVersion` hook (content packs, S6).

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/search/{CoreSearchEntities,SearchViewModel}.kt`, `guidedata/SynonymRows.kt`, tests `app/src/test/.../search/{RealContentSearchTest,SearchViewModelTest}.kt`.

## Out of scope

- The 12 feature providers (ASV-140, ASV-141). Content-pack rebuilds (S6).

## Acceptance criteria

- [ ] `RealContentSearchTest` ports iOS `RealContentSearchTests` (lines 13-95) by name: "pufferfsh" → Pufferfish first; "farmers lunch" → Farmer's Lunch; "cc" → only the Bundles group, 31 entities; "abig" → Abigail, a villager; "puffer fish", "star fruit", "cat fish", "sea weed", "blue berry", "straw berry" find the joined names; "zzzzqqqq" empty; "ancient" → Ancient Fruit first; a recipe and a museum item are one row each; a lost book is found; a bundle is found by its room; every synonym finds something.
- [ ] `SearchViewModelTest`: blank → prompt; a 60-char unmatched query echoes 40 chars + "…"; `prepare` twice builds once; a new `indexVersion` rebuilds.
- [ ] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
