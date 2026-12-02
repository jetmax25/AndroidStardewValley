# ASV-171: Build the Gifts list

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-164, ASV-166, ASV-167, ASV-177, S2 ASV-131 |

**Parity row:** `docs/parity/MATRIX.md` → Gifts (+ gave today)
**iOS reference (at `034ccf35`):** `Packages/GiftsFeature/Sources/GiftsFeature/GiftsListViewController.swift`, `GiftsViewModel.swift` (`itemCategories`); tests `GiftsDisplayOptionsTests.swift`, `GiftsFeatureTests.swift`

**Starts only after** Sprint 2 ASV-131 (universal item detail, `item/{id}`) is merged on `master`: the list's only action is opening an item.

## Scope

- `…/ui/villagers/GiftsListScreen.kt`: List pattern header (search, Sort & filter; list id `gifts`), every gift item once as a tile under its category plank (A–Z, "Other" last), items ordered by the sort, in a lazy grid (no paging; ASV-164 decision); tapping a tile calls `openItem(id)`.
- `VillagersNavGraph.kt`: the `gifts` route renders this screen.

## Out of scope

- "Gave as gift today" (lives on a villager's gifts, ASV-169: the item-keyed list has no villager).

## Acceptance criteria

- [x] `GiftsListScreenTest`: planks in A–Z with "Other" last; each item once; search narrows; A–Z sort survives recreating the screen; tapping Amethyst opens the item detail route for its item id.
- [x] Goldens: `gifts_list_{light,dark}`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The model is built off the main thread: `GiftsListContent.load(guideData, Dispatchers.Default)` wraps `GiftsModel.load` (about 16k `GiftTastes.json` rows mapped to reactions), the unique-item list and the column-measuring forms in `withContext`. | A reviewer noted `GiftsModel.load` mapped the rows on the main thread on every visit; `GuideData` only puts the table read on IO. `GiftModels.kt` (ASV-164) is not claimed, so the wrapper lives in `GiftsListScreen.kt`. |
| The item id for a tile comes from a lookup kept beside the model (`GiftsListContent.itemIdForName`, the item graph's `itemNamed`), as `VillagerDetailScreen` does. | `GiftsModel.itemIdForName` is private and `GiftModels.kt` is not claimed. |
| A tile's art is its item's `Items.json` `spriteKey` (`GiftsListSections.sprite(graph, id, name)`); the name is the key only when the guide has no item by that name. (Review round 1 fixed the first version, which looked the art up by name.) | iOS `GiftTiles.tile` calls `deps.sprite(id, name)`, and the host's `ItemSpriteLookup.sprite(id:name:)` uses only the `spriteKey` when there is an id, as `CookingScreen` and the item detail do. By name, 7 of the 472 gift items (Pepper Poppers, Seafoam Pudding, Midnight Carp, Coffee Bean, Lemon Stone, Shrimp Cocktail, Cactus Seeds) resolve to another member of their sprite's collision group, so the picture changed one tap away. |
| The villager page's gift tiles (`VillagerDetailScreen.kt`, ASV-169) use the same rule: `VillagerDetailContent` keeps the item graph, `giftTile` takes it and is now `internal` so `VillagerDetailScreenTest.aGiftTile_drawsItsItemsSpriteKey_notItsName` can check its form. Files outside Scope: `VillagerDetailScreen.kt` and `VillagerDetailScreenTest.kt`, claimed for this by the orchestrator in review round 1. | The same name-keyed bug, in the same tile form; one rule for every gift tile. The graph is threaded rather than looked up per tile, as the id lookup is. |
| Planks stick (the `stardewTileItems` default). | iOS's list is a plain `UITableView` (`super.init(style: .plain)`), whose section headers stick. |
| The columns are counted over every item's name with no sprite (`GiftsListContent.measure`), so a search or a sort never changes the count. | iOS `GiftTiles.measure` / `GiftsListViewController.measure`. |
| `VillagersNavGraphTest`'s "each other hub row is Coming soon" test (Gifts was its last row) is replaced by a Gifts row test: hub → list → search "Amethyst" → tap → `item/{id}` with id `(O)66` on the Villagers tab → back. | The placeholder it asserted is gone; the ticket's "tapping Amethyst opens the item detail route for its item id" is checked on the real route there. |
| Goldens at `w410dp-h900dp-xhdpi`, compared exactly. | A 24 dp name sprite is 48 px: 48 × 48 art draws at 1, 96 × 96 at half then 1, 136 × 136 at 68 then 12/17; `everyComposedSprite_isDrawnAtATieFreeSize` checks every tile the window composes (Animal Product and Artifact). No tolerance needed. |
| The shipped data has no gift item without a category, so it has no "Other" plank; "Other" last is tested on iOS's `SortLoader` data. | `GiftsListScreenTest.load_…` asserts the shipped planks run A–Z with no "Other". |

## Close-out

- `ui/villagers/GiftsListScreen.kt` (new): `GiftsListScreen(deps)` loads `GiftsListContent` off the main thread and reads the farm line; `GiftsList(content, store, onOpenItem, farmName)` draws the bar "Gifts" over the farm line, then one `LazyColumn` (`StardewListScreen`, test tag `gifts_list`): "Search gifts" and "Sort & filter" (list `gifts`, Sort alone, in `StardewFilterSheet`, no pill row), then the planks (category A–Z, "Other" last) and name tiles through `stardewTileItems`, no paging. A tile opens `deps.openItem(id)` (the tab-bound `ShellNavigator.openItem`) when the guide knows the name, else it is inert. A search leaving nothing shows the no-matches row; its tap clears the search.
- `VillagersNavGraph.kt`: the `gifts` route renders `GiftsListScreen`; no row is Coming soon now (the `ComingSoonScreen` import is gone).
- Tests:
  - `GiftsListScreenTest` (14): iOS `GiftsDisplayOptionsTests`' list cases by name (`testTheListRunsItemsInGameWithinEachCategoryAndAToZPersists` incl. A–Z surviving a recreated screen, `testThePlanksAreTheCategoriesAToZWithOtherLastUnderEitherSort`, `testAnItemTileShowsItsSpriteAndOpensThatItem`, `testTheSearchFieldNarrowsTheTilesAndClearingRestoresThem`, `testTheListsSortAndFilterIsLabelledWithTheSortOnly`, `testATapAfterASortOpensTheItemDrawnThere`, `testPoppingBackToTheListRedrawsWhatAnotherCopySaved`, `testTheHeaderIsThePatternsWithSearchGiftsAndNoPillRow`, `testTheSheetHoldsSortAloneWithItsFallbackAsTheDefault`, `testNoMatchesShowsTheTileTablesRowAndItsTapClearsTheQuery`, `testATapOnSortAndFilterOpensTheSheet`), `GiftsFeatureTests.testTheListsTilesCarryTheOpener` (Amethyst opens `(O)66`, Wheat inert), the loading state, and the off-main-thread load over the shipped tables (each item once).
  - `GiftsListGoldenScreenTest` (3): the two goldens and `everyComposedSprite_isDrawnAtATieFreeSize`.
  - `VillagersNavGraphTest`: Gifts row → list → Amethyst → `item/{id}` = `(O)66` on the Villagers tab → back.
- Goldens (exact, no tolerance): `gifts_list_{light,dark}.png`, 820 × 1800.
- Review round 1 (PR #150): gift tiles (list and villager page) draw the item's `spriteKey`; tests `GiftsListScreenTest.anItemTile_drawsItsItemsSpriteKey_notItsName` (Coffee Bean), `VillagerDetailScreenTest.aGiftTile_drawsItsItemsSpriteKey_notItsName`, and the ported `testAnItemTileShowsItsSpriteAndOpensThatItem` again checks the art is looked up by id and name; the golden test's tie check reads the same key. Goldens unchanged (none of the 7 items is in the window). Validate after the fixes and merging `origin/master` (ASV-260, ASV-265): `BUILD SUCCESSFUL in 3m 27s`, the four checks ok, exit 0. `VillagersHubRoute.title`'s stale "placeholder" comment fixed.
- Validate command, after merging `origin/master` (ASV-214): `BUILD SUCCESSFUL in 3m 5s` (before the merge: 2m 54s, 1720 unit tests, 0 failed), then "Reference data ok. 830 image names checked, 38 use the placeholder…", "missing 0", "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date"; exit 0. No `SearchKeystrokePerformanceTest` timing failure.
- Repeats: `--tests '*.ui.villagers.GiftsList*' '*VillagersNavGraphTest' --rerun`, 10 runs one after another: 10 × (27 tests, 0 failures, 0 errors).

## Follow-ups

- `docs/design-system/ANDROID.md`'s screenshot list does not name the `gifts_list_*` goldens; that file is not claimed by this ticket.
- `GiftsModel.load` itself (ASV-164, `GiftModels.kt`) still runs on its caller's dispatcher; `VillagerDetailScreen` (ASV-169) calls it from `produceState` on the main thread. Moving the `withContext` into `GiftsModel.load` would cover both; neither file is claimed here.
- iOS keeps an assistant-bubble clearance under the last row; Android has no assistant bubble yet (Sprint 9).

