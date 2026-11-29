# ASV-120: Build the item graph and let later tickets type tables in their own files

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Universal item detail + Report incorrect info (also feeds Today and Global search)
**iOS reference (at `034ccf35`):** `Packages/GuideData/Sources/GuideData/ItemGraph.swift:3-164` (`GDItemID`, `gameOrder`, `GDItemSource.isAvailable`, `GDItemTaste`, `GDItemUse`, `ItemGraphProviding`); `Packages/GuideData/Sources/GuideData/PipelineGuideDataLoader.swift:513-545` (accessors, `sources(_:in:)`) `:781-782` (the graph gets standard bundle rows only) and `:788-837` (`ItemGraphIndex`: by id, by lower-cased name and alias, `lovedBy`, `neededFor`); `Packages/GuideKnowledge/Sources/GuideKnowledge/StructuredFactService.swift:37-53` (`lovedGiftItems(forVillager:)`).

## Scope

- `guidedata/ItemGraph.kt` (new): `ItemGraph` built from `items()`, `giftTastes()`, `bundles()`, `recipes()`, `museum()`:
  - `item(id)`, `item(named)` (case-insensitive over name then aliases, first item wins, as `ItemGraphIndex.init` lines 801-807), `allItems` (table order);
  - `lovedBy(id)`: `GiftTastes` rows with `taste == "love"`, sorted by villager id (lines 809-813);
  - `neededFor(id)`: `ItemUse(kind, ownerId, ownerName, quantity)` for every **standard** bundle's item (`variant == "standard"`: iOS builds the graph from `bundleRows.filter { $0.variant == GDBundle.standardVariant }`, `PipelineGuideDataLoader.swift:781-782`), recipe ingredient and museum entry with an item id, in that order (lines 815-835); kinds `bundle, recipe, museum, quest, specialOrder, shipping`;
  - `sources(id, season)`: all sources when `season == null`, else those whose `seasons` is empty or contains it;
  - `lovedGiftItems(villagerId)`: items whose `lovedBy` holds the villager (case-insensitive), sorted by (name, id) (`StructuredFactService.swift:37-53`);
  - `gameOrder(id)` (`ItemGraph.swift:22-29`).
- `GuideData.itemGraph()`: suspend, built once on the IO dispatcher and cached like a table.
- `GuideData.typedTable(name: String, row: Class<R>): GuideTable<R>` made public (today the private `table`), with the same envelope checks, so S2 tickets add row types in their own files without editing `GuideData.kt` or `Rows.kt`.

Files: `app/src/main/java/com/pickledgames/stardewvalleyguide/guidedata/ItemGraph.kt`, `guidedata/GuideData.kt`, `app/src/test/java/com/pickledgames/stardewvalleyguide/guidedata/ItemGraphTest.kt`.

## Out of scope

- Content-pack merging (`activeItemGraph`'s merged graph, S6).
- Any screen. Typing more tables (each consumer ticket does that in its own file through `typedTable`).

## Acceptance criteria

- [x] `ItemGraphTest` (JVM, real assets through `FileGuideDataSource`), facts read from the pinned tables:
  - 1054 items; 153 items have at least one "love" taste.
  - `lovedBy("(O)74")` (Prismatic Shard) is 33 villagers, first `Abigail`, last `Wizard`, and includes `Kent` and `Leo`.
  - `neededFor("(O)24")` (Parsnip) is, in order: bundle Spring Crops Bundle ×1, recipe Parsnip Soup ×1, recipe Farmer's Lunch ×1 (no remixed bundle; order within a kind = table order).
  - `neededFor("(O)74")` is bundle The Missing Bundle ×1 then museum Prismatic Shard.
  - `sources("(O)128", SPRING)` (Pufferfish) is empty; `sources("(O)128", SUMMER)` and `sources("(O)128", null)` are its one `fish` source.
  - `item(named = "PARSNIP")` and an alias of some item resolve; an unknown name is null.
  - `lovedGiftItems("abigail")` is sorted by name and every entry's `lovedBy` holds `Abigail`.
- [x] `itemGraph()` called twice returns the same instance and parses on the injected IO dispatcher (pattern of `GuideDataLoaderTest`).
- [x] A test types an extra table through the public `typedTable` and gets the envelope error for a wrong name.
- [x] Validate command green (`docs/parity/PROCESS.md`); CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Item ids stay `String` (no value class). | Every typed row already holds ids as `String` (ASV-004); a wrapper would touch them all. |
| `item(named)` is `itemNamed(name)`. | Kotlin cannot overload `item(id: String)` with `item(named: String)` (same JVM signature) without a wrapper type. |
| The graph keeps `ItemRow` as its item type (no `GDItem` port); `ItemTaste.taste` stays the `GiftTastes` string; `ItemUse.Kind` is an enum whose `raw` is the Swift case name. | Rows.kt keeps enum-like strings as strings until a screen needs a closed set; `Kind` is a closed set in the iOS API. |
| `sources` takes `farm.Season` (iOS `GDSeason`, already ported) and matches its `raw` against `ItemSource.seasons`. | The ticket's `SPRING`/`SUMMER` are that enum; no second season type. |
| `gameOrder` and `isAvailable(source, season)` live in `ItemGraph`'s companion. | Ids are plain `String`, so there is no `GDItemID` to extend. |
| The standard-bundle filter (`STANDARD_BUNDLE_VARIANT = "standard"`) is applied in `GuideData.itemGraph()`, as iOS does in `PipelineGuideDataLoader.swift:781-782`; `ItemGraph` indexes the bundles it is given. | Keeps `ItemGraph` the port of `ItemGraphIndex`, which takes pre-filtered rows. |
| `lovedGiftItems` is built lazily on first call inside `ItemGraph`. | iOS builds its index on first call too (`StructuredFactService.swift:41-51`). |
| `typedTable` replaces the private `table` (same body, renamed and public); the existing typed accessors call it. | One code path for every typed table. |
| `GuideData` gained a private `cached(key, build)` that `load` now uses; `itemGraph()` caches through it. | Same once-per-key, failures-not-cached, IO-dispatcher rule as tables. |

## Close-out

- `guidedata/ItemGraph.kt` (new): `ItemGraph`, `ItemTaste`, `ItemUse` (+ `Kind`), `ItemGraph.gameOrder`, `ItemGraph.isAvailable`.
- `guidedata/GuideData.kt`: `itemGraph()` (standard bundles only, cached, built on `ioDispatcher`), public `typedTable(name, row)`, private `cached(key, build)`, `STANDARD_BUNDLE_VARIANT`.
- `ItemGraphTest` (11 tests, real assets): every figure in the first criterion, plus no remixed bundle in any `neededFor`, `gameOrder`, the once-on-IO test (5 table reads, all on the injected thread, same instance), and `typedTable("Walnuts", …)` (64 rows) with the wrong-name envelope error.
- Validate command: see the PR body for the result lines.
