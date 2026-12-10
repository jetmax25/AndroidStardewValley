# ASV-570: Build the floor browser and treasure screens, and open a floor from the monster page's Mines rows

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | S7a-ASV-500 (`ui/caveguide/CaveGuideRoutes.kt`: `floor(tab, area, floor)`), ASV-569 (`ui/caveguide/CaveGuideRoutes.kt` placeholders for `floors` and `treasure`; `ui/caveguide/MinesFloorRow.kt`), ASV-565 (`caveguide/FloorBrowserModel.kt`, `TreasureListModel.kt`), S7a-ASV-537 (`ui/monsters/MonstersRoutes.kt`: edited there first) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide (+ the monster page's Mines rows open their floor, deferred by S5 ASV-304)
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesViews.swift:310-394` (`MinesFloorBrowserView`: one column, band planks, each floor a row with "Expanded" / "Collapsed" that opens the floor row under it, scrolls to the focused floor; `MinesTreasureView`: a checkbox row per chest with its item name and subtitle, the item opens); `CaveGuideFeature.swift:199-228` (`makeFloorBrowser`, `makeFloor(area:floor:)` :206-212: the Mines only, focus on the floor, any other area `nil`; `makeTreasure`), `:311-345` (`CaveGuideListHostingController`: bar title with the farm line, the display-options sheet); the monster page: `Packages/MonstersFeature/Sources/MonstersFeature/MonstersViewModels.swift:306-313` (`SpawnRow.floor`, `actionName` "Open floor N"), `:349-352` (a floor only for a Mines row and only when `showCaveFloor` is set: the location's first floor), `:379-382` (`openSpawn`), `MonstersViews.swift:377-390` (a Mines row opens and names its action; any other row has no tap and no mark); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:551-570` (`monstersDeps`, `showCaveFloor` :561-567 pushes `makeFloor` on the same stack). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesScreenTests.swift:332` `testMakeFloorOpensTheFloorBrowserOnTheMinesFloorOnly`, `:377` `testTheFloorBrowserViewsListIsItsPlaceholderMenuAndRows`, `:396` `testTheTreasureViewsListIsItsPlaceholderMenuAndRows`, the rendered halves of `:418` `testTheFloorBrowserShowsTheSharedEmptyStateAndItsTapActs` and `:457` `testTreasureShowsTheSharedEmptyStateAndItsTapActs`; `Packages/AppShell/Tests/AppShellTests/MonstersWiringTests.swift:123` `testAMinesSpawnRowOpensTheCaveGuidesFloorOnTheSameStack`; `CaveGuideWiringTests.swift:199` `testTheTreasureBoxIsACheckOffAndTheFloorControlsAreNot` (in part); `Packages/MonstersFeature/Tests/MonstersFeatureTests/MonsterDetailViewModelTests.swift:24` `testOnlyMinesSpawnRowsCallShowCaveFloorWithTheirAreaAndFloor`, `:48` `testWithoutShowCaveFloorNoSpawnRowTakesATap`.

## Scope

- `ui/caveguide/FloorBrowserScreen.kt` (new) and `ui/caveguide/TreasureScreen.kt` (new): `StardewListScreen` lists with `StardewSearchField` placeholders "Search floors" and "Search treasure", the model's `ListDisplayOptionsMenu`, `ListEmptyState` rows that call `resolve`, the farm line; floor rows expand to ASV-569's `MinesFloorRow`; a treasure row is a `StardewCheckbox` row (write through `launchEdit`, no go-back) whose item opens `deps.openItem`. Search text is `rememberSaveable` (DECISIONS A13).
- `ui/caveguide/CaveGuideRoutes.kt` (chain #2): replace the `floors(tab)` and `treasure(tab)` placeholders, and ASV-500's `floor(tab, area, floor)` placeholder with the floor browser focused on that floor (expanded, scrolled to it). Add `floorFor(tab, area, floor): String?`, which is null for any area but `mines` (iOS `makeFloor` returns nil), so a caller pushes nothing.
- The monster page hook (the cross-feature edit the Cave lane owns): `monsters/MonsterDetailModel.kt` gains `MonsterSpawnRow.area` / `floor` (the Mines row's first floor when the host passes `showCaveFloor`, else null), `actionName` "Open floor N" (replacing the null getter and its KDoc at :22-26), and `openSpawn` (:92-95) calls `showCaveFloor(area, floor)`; `ui/monsters/MonsterDetailScreen.kt:138-147` draws a Mines row with the chevron and the named action (`StardewRowAccessory` default, `onClick`), any other row as now; `ui/monsters/MonstersRoutes.kt:84-91` passes `showCaveFloor = { area, floor -> CaveGuideRoutes.floorFor(tab, area, floor)?.let(deps(tab).push) }`.
- Tests the hook changes: `test/…/monsters/MonsterDetailModelTest.kt` (`withoutShowCaveFloorNoTap` :61 keeps its name and its assertion for a model built without the callback; a new case ports iOS `:24`), `test/…/ui/monsters/MonsterDetailScreenTest.kt` (`noSpawnRowHasAClickAction` :192 becomes `onlyAMinesSpawnRowHasAClickAction`), and the golden `app/src/test/screenshots/monster_detail_light.png` (`MonstersScreenshotTest.monsterDetail_light`, :121-123: green slime's Mines row now has a chevron) is re-recorded.

## Out of scope

- The finder and prep screens (ASV-571). The check-off hook iOS counts for the treasure box (S8: BACKLOG 8.3.6, 10.5.1).

**Files:** edited `…/ui/caveguide/CaveGuideRoutes.kt`, `…/monsters/MonsterDetailModel.kt`, `…/ui/monsters/MonsterDetailScreen.kt`, `…/ui/monsters/MonstersRoutes.kt`, `test/…/monsters/MonsterDetailModelTest.kt`, `test/…/ui/monsters/MonsterDetailScreenTest.kt`, `app/src/test/screenshots/monster_detail_light.png`, `test/…/ui/caveguide/{CaveGuideRoutesTest,CaveGuideScreenshotTest}.kt`; new `…/ui/caveguide/{FloorBrowserScreen,TreasureScreen}.kt`, `test/…/ui/caveguide/FloorBrowserAndTreasureScreenTest.kt`; goldens `caveguide_floors_{light,dark}.png`, `caveguide_treasure_{light,dark}.png`. About 470 lines.

## Acceptance criteria

- [ ] `CaveGuideRoutesTest.aMinesSpawnRowOpensTheCaveGuidesFloorOnTheSameStack`: on the Shadow Brute page (Mines floor 81) the spawn row's click pushes `floor/mines/81` on the same tab; the screen's bar reads "Floor browser" and floor 81 is expanded and shown; `floorFor(tab, "volcano", 1)` is null and the Volcano row pushes nothing.
- [ ] `CaveGuideRoutesTest.makeFloorOpensTheFloorBrowserOnTheMinesFloorOnly`: `floorFor` returns a route for `mines` only, for every other monster area null; the floor route focuses 81 (expanded {81}, scroll target 81).
- [ ] `MonsterDetailModelTest.onlyMinesSpawnRowsCallShowCaveFloorWithTheirAreaAndFloor` (iOS `:24`): bat's two rows each call `mines 31`; green slime's rows are "The Mines · Floors 1–120" with "Open floor 1" and "Elsewhere" with none, and only the first calls; magma sprite and serpent rows have no floor and call nothing. `withoutShowCaveFloorNoTap` (iOS `:48`) still passes.
- [ ] `MonsterDetailScreenTest.onlyAMinesSpawnRowHasAClickAction`: green slime's Mines row has a click action named "Open floor 1"; its "Elsewhere" row has none.
- [ ] `FloorBrowserAndTreasureScreenTest.theFloorBrowsersListIsItsPlaceholderMenuAndRows` and `theTreasuresListIsItsPlaceholderMenuAndRows`: the search placeholders, the "Earth" plank and the first floor; every chest row.
- [ ] `FloorBrowserAndTreasureScreenTest.theFloorBrowserShowsTheSharedEmptyStateAndItsTapActs` and `treasureShowsTheSharedEmptyStateAndItsTapActs`: typing `zzz` shows the no-matches row, whose click clears the search; with everything done and hide completed on, the all-done row, whose click shows completed again (saved under `caveGuide.floors` / `caveGuide.treasure`).
- [ ] `FloorBrowserAndTreasureScreenTest.theTreasureBoxAndTheFloorControlsWriteTheStore` (the part of iOS `CaveGuideWiringTests:199` Android can check): clicking floor 10's box stores `treasure.10` in `mines`.
- [ ] Goldens `caveguide_floors_light.png`, `caveguide_floors_dark.png` (floor 41 expanded), `caveguide_treasure_light.png`, `caveguide_treasure_dark.png` committed; `monster_detail_light.png` re-recorded and the change limited to the Mines row's chevron (close-out says so).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 400 iOS lines: `MinesViews.swift:310-394` 85, `CaveGuideFeature.swift:199-228, 311-345` 65, MonstersFeature sources about 30, five MinesScreenTests cases about 120, wiring and monster-detail cases about 100. | Budget. |
| The monster hook is in this ticket (it owns the floor route); the edits to `MonsterDetailModel.kt`, `MonsterDetailScreen.kt`, `MonstersRoutes.kt` and their tests are listed above, and no other sprint-7 ticket edits them. | BRIEF: the Cave lane owns the monster page's Mines rows. |
| The floor route stays `floor/{area}/{floor}` (ASV-500) with `floorFor` refusing non-Mines areas, instead of a Mines-only pattern. | ASV-500's contract is fixed; iOS `makeFloor` takes any area and refuses all but the Mines. |
| The ad-hook counts of iOS `testTheTreasureBoxIsACheckOffAndTheFloorControlsAreNot` are not ported; the write half is. | No check-off hook until S8 (BACKLOG 8.3.6, 10.5.1). |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
