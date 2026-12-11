# ASV-566: Index where each item is found in the Mines: nodes, geodes, forage, chests and monster drops

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-560 (`caveguide/MinesTables.kt`, `MinesFixtures`), ASV-562 (`caveguide/MinesProgress.kt`: `MinesState.clamp`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesResourceIndex.swift:9-92` (`MinesResourceIndex`: `Kind` oreNode, gemNode, geode, forage, monsterDrop, treasure; `ResourceHit` with merged floor ranges, monster id and drop entry; `Annotated`; `Item`; built from the floor table and the monster table, a monster's drop floors being the floors whose normal (or, in dangerous mode, dangerous) list names it; `elevatorStops` with 0 first), `:94-130` (`hits`, `find(itemId:deepestFloor:)` with `reachableNow`, `inCurrentWindow`, `nearestElevator`; `searchItems` case- and diacritic-insensitive, by name, blank = all), `:132-153` (`merge` of contiguous floors only; `ordered`: lowest floor, then kind order, then monster id). Tests ported (all 11 of `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesResourceIndexTests.swift`): `:13` `testGoldOreOnTheRealTables`, `:54` `testEctoplasmOnAGhostFloorCarriesTheQuestCondition`, `:73` `testConditionalDropsStayHitsAndCarryTheirCondition`, `:93` `testOreRangesMergeAndAnnotate`, `:111` `testReachableNowMeansAlreadyReached`, `:127` `testMonsterDropsFollowTheFloorListsAndDangerousMode`, `:144` `testHitsSortByLowestFloor`, `:159` `testSearchItemsCoversOnlyItemsWithHits`, `:172` `testMergeJoinsOnlyContiguousFloors`, `:179` `testMonsterDropTiesBreakByMonsterID`, `:198` `testSearchItemsIgnoresDiacritics`.

## Scope

- `…/caveguide/MinesResourceIndex.kt` (new): a pure port of the index above over `MineFloor` rows, the typed monster rows (`monsters/MonstersRows.kt`, `MonstersTables` :105) with their drops (chance and condition note) and the item graph for names. Search folds case and diacritics the way `ui/design/StardewList.kt:78-81` (`StardewListSearch.matches`) does.

## Out of scope

- The finder screen model (ASV-567).

**Files:** new `…/caveguide/MinesResourceIndex.kt`; test `test/…/caveguide/MinesResourceIndexTest.kt` (new). About 360 lines.

## Acceptance criteria

- [x] `MinesResourceIndexTest` ports by name: `goldOreOnTheRealTables`, `ectoplasmOnAGhostFloorCarriesTheQuestCondition`, `conditionalDropsStayHitsAndCarryTheirCondition`, `oreRangesMergeAndAnnotate`, `reachableNowMeansAlreadyReached`, `monsterDropsFollowTheFloorListsAndDangerousMode`, `hitsSortByLowestFloor`, `searchItemsCoversOnlyItemsWithHits`, `mergeJoinsOnlyContiguousFloors`, `monsterDropTiesBreakByMonsterId`, `searchItemsIgnoresDiacritics`, each with iOS's assertions. Evidence: `MinesResourceIndexTest` 11/11 (tests 11, failures 0); 10 mutations each killed (Close-out).
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: Close-out.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 360 iOS lines: `MinesResourceIndex.swift` 153, `MinesResourceIndexTests.swift` 205. | Budget. |
| `ClosedRange<Int>` becomes `IntRange`; the order of kinds is the enum's declaration order, as iOS's `CaseIterable`. | iOS `ordered`. |
| (Implementer) `MinesResourceIndex(floors: List<MineFloor>, monsters: List<MonsterRow>, items: List<ItemRow> = emptyList(), dangerousMode: Boolean = false)`; `items` is the item graph's `allItems` (`guideData.itemGraph().allItems`, iOS `loader.allItems`). `hits(for:)` is `hits(itemId)`, `find(itemId:deepestFloor:)` is `find(itemId, deepestFloor)`, `searchItems(matching:)` is `searchItems(text)`; `ResourceHit.monsterID` is `monsterId`; the drop is `monsters.MonsterDrop`. | Kotlin naming; one type per concept with ASV-560 / ASV-301. |
| (Implementer) `searchItems` builds a `StardewListSearch(text)` and uses its `isActive` / `matches` (`ui/design/StardewList.kt`), not a copy of the fold. | The Scope names it; logic packages already import it (`crops/CropsListModel.kt`, `calendar/FestivalsListModel.kt`). |
| (Implementer) `merge` is `internal` in the companion (iOS `static`, module-internal) so the test calls it. `Kind` keeps iOS's raw strings in `raw`. | iOS test `testMergeJoinsOnlyContiguousFloors`. |
| (Implementer) The search list sorts by `(name, id)` with Kotlin `String` order (UTF-16 units), iOS by Swift `String` `<` (Unicode canonical order). They differ only for names with combining marks or astral characters; none of the tests or Mines item names hit it. | No Unicode-collation helper on Android's side; same order for the shipped names. |
| (Implementer) The real-table tests read `MinesTables.of`, `MonstersTables.monsters()` and `itemGraph().allItems` over the shipped `guidedata/` (`GuideDataTestFiles.guideData()`), as iOS reads `PipelineGuideDataLoader`. | D1; tests never read the iOS repo. |
| (Review of #352) Four Android-only cases added beside the 11 ports: `searchItemsSortByNameNotFloorOrder` (P1: fixture names against floor order, and the real tables' `searchItems("")` equal to itself sorted by `(name, id)`), `sameFloorTiesBreakByKindOrder` (N2: a treasure and a monster drop on one floor), `findClampsANegativeDeepestFloor` (N3: deepest −5 reads as 0), `aRepeatedDropKeepsTheFirstEntry` (N5). `monsterDropTiesBreakByMonsterId` also permutes the floor's own monster list (N1). None skipped. | Android's hits and search list keep insertion order (`LinkedHashMap`), so iOS's cases did not pin the sorts; the extra cases only add assertions. |

## Close-out

- **Done.** `caveguide/MinesResourceIndex.kt` (new, 162 lines): `MinesResourceIndex` with `Kind` (iOS order), `ResourceHit` (`lowestFloor`), `Annotated`, `Item`, `elevatorStops` (0 first), `hits(itemId)`, `find(itemId, deepestFloor)` (clamps through `MinesState.clamp`, window end `MinesState.MAX_FLOOR`), `searchItems(text)`, companion `merge` and the `(lowestFloor, kind, monsterId)` order.
- **Tests added.** `test/…/caveguide/MinesResourceIndexTest.kt` (11, all of iOS's by name): `goldOreOnTheRealTables`, `ectoplasmOnAGhostFloorCarriesTheQuestCondition`, `conditionalDropsStayHitsAndCarryTheirCondition`, `oreRangesMergeAndAnnotate`, `reachableNowMeansAlreadyReached`, `monsterDropsFollowTheFloorListsAndDangerousMode`, `hitsSortByLowestFloor`, `searchItemsCoversOnlyItemsWithHits`, `mergeJoinsOnlyContiguousFloors`, `monsterDropTiesBreakByMonsterId`, `searchItemsIgnoresDiacritics`; and 4 Android-only (review of #352): `searchItemsSortByNameNotFloorOrder`, `sameFloorTiesBreakByKindOrder`, `findClampsANegativeDeepestFloor`, `aRepeatedDropKeepsTheFirstEntry`.
- **Evidence.** `testDebugUnitTest --tests '*MinesResourceIndexTest'`: BUILD SUCCESSFUL, 15 tests, 0 failures (after the review round; 11 before it). Validate: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL, 415 classes, 4082 tests, 0 failures, 0 errors; `check_reference_data.py` `Reference data ok`, `check_item_images.py` `missing 0`, `sync_ios_content.py --check` `guidedata check ok: 79 files match MANIFEST.json`, `build_v4_id_map.py --check` `v4 id map and seed databases up to date`.
- **Mutations** (each applied alone to `MinesResourceIndex.kt`, the test class run, the file restored; all 15 killed, R1–R5 from the review of #352):

  | # | Mutation | Killed by |
  |---|---|---|
  | M1 | `merge` joins a one-floor gap (`last + 2 >= floor`) | `mergeJoinsOnlyContiguousFloors`, `oreRangesMergeAndAnnotate`, `conditionalDropsStayHitsAndCarryTheirCondition`, `monsterDropsFollowTheFloorListsAndDangerousMode`, `goldOreOnTheRealTables` |
  | M2 | order without the monster-id tie-break | `monsterDropTiesBreakByMonsterId` |
  | M3 | order by highest floor first | `hitsSortByLowestFloor`, `goldOreOnTheRealTables` |
  | M4 | dangerous mode ignored (normal list always) | `monsterDropsFollowTheFloorListsAndDangerousMode` |
  | M5 | window start inclusive (`start >= windowStart`) | `reachableNowMeansAlreadyReached` |
  | M6 | `reachableNow` strict (`start < deepest`) | `reachableNowMeansAlreadyReached`, `goldOreOnTheRealTables` |
  | M7 | search folds case only, not diacritics | `searchItemsIgnoresDiacritics` |
  | M8 | monster-drop hits carry no drop | `conditionalDropsStayHitsAndCarryTheirCondition`, `ectoplasmOnAGhostFloorCarriesTheQuestCondition` |
  | M9 | search lists every named item, hit or not | `searchItemsCoversOnlyItemsWithHits` |
  | M10 | nearest elevator strictly below the floor | `reachableNowMeansAlreadyReached` |
  | R1 | search list unsorted (the `sortedWith` deleted) | `searchItemsSortByNameNotFloorOrder` (passed every test before the review round) |
  | R2 | order without the kind tie-break | `sameFloorTiesBreakByKindOrder` |
  | R3 | `find` without the clamp | `findClampsANegativeDeepestFloor` |
  | R4 | the last repeated drop wins (`put`) | `aRepeatedDropKeepsTheFirstEntry` |
  | R5 | order without the monster-id tie-break, with the floor list permuted | `monsterDropTiesBreakByMonsterId` |

- **A19.** The merge-base diff lists only the ticket's Files plus this ticket file.
- **For dependent tickets.** ASV-567: build `MinesResourceIndex(tables.floors, MonstersTables(guideData).monsters(), guideData.itemGraph().allItems, dangerousMode = state.dangerousMode)` and rebuild it when dangerous mode flips (`MinesProgress.observe()`); `find(itemId, deepestFloor)` takes the raw deepest floor (it clamps); a conditional drop's label is `hit.drop?.conditionNote`; `searchItems("")` lists every item with a hit, by name.
- **Left.** Nothing.
