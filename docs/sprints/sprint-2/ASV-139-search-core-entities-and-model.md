# ASV-139: Index items, villagers, bundles, recipes and museum entries, and add the search state

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data, logic | ASV-120, ASV-138 |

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

- [x] `RealContentSearchTest` ports iOS `RealContentSearchTests` (lines 13-95) by name: "pufferfsh" → Pufferfish first; "farmers lunch" → Farmer's Lunch; "cc" → only the Bundles group, 31 entities; "abig" → Abigail, a villager; "puffer fish", "star fruit", "cat fish", "sea weed", "blue berry", "straw berry" find the joined names; "zzzzqqqq" empty; "ancient" → Ancient Fruit first; a recipe and a museum item are one row each; a lost book is found; a bundle is found by its room; every synonym finds something.
- [x] `SearchViewModelTest`: blank → prompt; a 60-char unmatched query echoes 40 chars + "…"; `prepare` twice builds once; a new `indexVersion` rebuilds.
- [x] Validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ported all 14 iOS `RealContentSearchTests` by name, including "puffer" and "jojamart" which the ticket list leaves out, plus one Android check of entity ids, subtitles and keywords. | Ticket: port by name; the extra check pins the GDSearch.swift shapes directly. |
| `SynonymRows.kt` adds `GuideData.synonyms()` as an extension (no edit to `GuideData.kt`); the row type has `term` and `expansions` only, as iOS's. | Keeps the ticket's file list; Moshi ignores the unread `id`. |
| `CoreSearchEntities` takes items from `itemGraph().allItems`, standard bundles only (`variant == "standard"`), every recipe, and museum rows whose kind is `mineral` / `artifact` / `lostBook`, shown as "Mineral" / "Artifact" / "Lost Book" (subtitle and keyword); an unknown kind is dropped. | iOS `GDSearch.swift:61-105`, `MuseumRow.dto`; ASV-138 review note 3 (iOS museum kinds). |
| Villager and museum subtitles are English literals ("Birthday Fall 13", "Mineral", "Recipe"). | iOS localizes the subtitle; languages are S9 (D9). Recorded as a follow-up. |
| `SearchViewModel` is an androidx `ViewModel`: `prepare()` and `update()` launch on `viewModelScope`, build and search on an injected dispatcher (`Dispatchers.Default`), a `Mutex` makes concurrent `prepare()` calls build once per `indexVersion`, and each `update()` cancels the previous so the last query wins. | Ticket: off the main thread; the iOS view model is main-actor synchronous. |
| The 40-character echo counts grapheme clusters (`BreakIterator`). | Swift counts `Character`s. |
| `SearchEngine.kt`'s only change: it copies the caller's list (`entities.toList()`). | ASV-138 review note 2 (iOS arrays are values). |
| `SearchPerformanceTest` now uses `CoreSearchEntities` and ports the iOS every-shape (with the derived worst query inside it, as iOS), efficiency-core and cold-build tests; keystroke-to-rows is left for the search screen. | ASV-138 review note 1. |
| Performance limits: 100 ms for every shape, the 50 queries and the derived worst query at sizes up to 2,500 (iOS Release `derivedBudget`, not the 250 ms Debug one). 5,000 is measured, not asserted, as on iOS. One untimed warm-up pass over each engine's queries first. | Review round 1: after warm-up the JVM runs JIT-compiled code, nearer iOS Release; measured 4-12 ms, so 100 ms holds with margin. |
| A provider or `synonyms()` that throws (anything but `CancellationException`) counts as an empty list, and the build is kept for its `indexVersion` as iOS keeps its `?? []` build; a broken table is read again on the next version change, not on every keystroke. The failures are logged once per build (`Log.w`: count and first error), through an injectable `logFailures`. | Review round 1 blocking 1 (no crash); review round 2 notes (no rebuild per keystroke, make a broken table findable). |
| `indexVersion()` is read on the main thread through both `prepare()` and `update()`: `update` prepares on `viewModelScope` and only the build and search run on the dispatcher. `indexVersionIsReadOnTheMainThread` checks it with separate Main and build threads. | Review round 2 blocking 1: iOS's is `@MainActor`, so the S6 lambda need not be thread-safe. |
| The every-shape test holds each query to the **median** of 3 runs, where iOS takes the worst (`SearchPerformanceTests.swift:42-52`); the 50-query test keeps iOS's worst of 3. | Review round 2: on a shared CI runner the worst of 3 left a 2x margin (CI 50.7 ms worst, adversarial/1316 "typo 8+", run `46340276648`, against 100 ms), so one GC pause or CPU-steal spike could fail the build; the median still catches an algorithm regression. |
| Layer set to `data, logic`. | Review round 1: the view model half verifies as `logic` (JVM tests). |
| Efficiency cores: a `Thread.MIN_PRIORITY` thread, 10 repeats, measured only; cold build measured only. | The JVM has no QoS classes; iOS asserts neither. |


## Close-out

- `search/CoreSearchEntities.kt`: items, villagers (`villager:<name>`, "Birthday <Season> <day>"), standard bundles (room + "Community Center"), recipes ("Recipe", item id = recipe id), museum entries (Lost Book / Mineral / Artifact + "Museum", item id); 1,316 entities from the committed tables.
- `guidedata/SynonymRows.kt`: `SynonymRow` + `GuideData.synonyms()` via `typedTable`.
- `search/SearchViewModel.kt`: `SearchState` (Prompt / NoMatch / Results), `prepare()`, `update(query)`, `state: StateFlow`, `indexVersion` hook.
- `search/SearchEngine.kt`: copies its entity list.
- Tests: `RealContentSearchTest` 15, `SearchViewModelTest` 10, `SearchPerformanceTest` 4; all pass. Local (JDK 21, after review round 2): worst asserted shape at <=2,500 entities 5.7 ms (median of 3), derived worst <=3.5 ms, slowest of the 50 queries 0.14 ms, background-priority derived worst 7.4 ms, cold read 23 ms, cold build 5 / 20 / 59 ms at 1,316 / 2,500 / 5,000.
- Validate command green locally.
- Follow-ups: localize the villager/museum/recipe subtitles with the S9 languages (D9).
