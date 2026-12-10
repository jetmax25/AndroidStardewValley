# ASV-566: Index where each item is found in the Mines: nodes, geodes, forage, chests and monster drops

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-560 (`caveguide/MinesTables.kt`, `MinesFixtures`), ASV-562 (`caveguide/MinesProgress.kt`: `MinesState.clamp`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesResourceIndex.swift:9-92` (`MinesResourceIndex`: `Kind` oreNode, gemNode, geode, forage, monsterDrop, treasure; `ResourceHit` with merged floor ranges, monster id and drop entry; `Annotated`; `Item`; built from the floor table and the monster table, a monster's drop floors being the floors whose normal (or, in dangerous mode, dangerous) list names it; `elevatorStops` with 0 first), `:94-130` (`hits`, `find(itemId:deepestFloor:)` with `reachableNow`, `inCurrentWindow`, `nearestElevator`; `searchItems` case- and diacritic-insensitive, by name, blank = all), `:132-153` (`merge` of contiguous floors only; `ordered`: lowest floor, then kind order, then monster id). Tests ported (all 11 of `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesResourceIndexTests.swift`): `:13` `testGoldOreOnTheRealTables`, `:54` `testEctoplasmOnAGhostFloorCarriesTheQuestCondition`, `:73` `testConditionalDropsStayHitsAndCarryTheirCondition`, `:93` `testOreRangesMergeAndAnnotate`, `:111` `testReachableNowMeansAlreadyReached`, `:127` `testMonsterDropsFollowTheFloorListsAndDangerousMode`, `:144` `testHitsSortByLowestFloor`, `:159` `testSearchItemsCoversOnlyItemsWithHits`, `:172` `testMergeJoinsOnlyContiguousFloors`, `:179` `testMonsterDropTiesBreakByMonsterID`, `:198` `testSearchItemsIgnoresDiacritics`.

## Scope

- `…/caveguide/MinesResourceIndex.kt` (new): a pure port of the index above over `MineFloor` rows, the typed monster rows (`monsters/MonstersRows.kt`, `MonstersTables` :105) with their drops (chance and condition note) and the item graph for names. Search folds case and diacritics the way `ui/design/StardewList.kt:78-81` (`StardewListSearch.matches`) does.

## Out of scope

- The finder screen model (ASV-567).

**Files:** new `…/caveguide/MinesResourceIndex.kt`; test `test/…/caveguide/MinesResourceIndexTest.kt` (new). About 360 lines.

## Acceptance criteria

- [ ] `MinesResourceIndexTest` ports by name: `goldOreOnTheRealTables`, `ectoplasmOnAGhostFloorCarriesTheQuestCondition`, `conditionalDropsStayHitsAndCarryTheirCondition`, `oreRangesMergeAndAnnotate`, `reachableNowMeansAlreadyReached`, `monsterDropsFollowTheFloorListsAndDangerousMode`, `hitsSortByLowestFloor`, `searchItemsCoversOnlyItemsWithHits`, `mergeJoinsOnlyContiguousFloors`, `monsterDropTiesBreakByMonsterId`, `searchItemsIgnoresDiacritics`, each with iOS's assertions.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 360 iOS lines: `MinesResourceIndex.swift` 153, `MinesResourceIndexTests.swift` 205. | Budget. |
| `ClosedRange<Int>` becomes `IntRange`; the order of kinds is the enum's declaration order, as iOS's `CaseIterable`. | iOS `ordered`. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
