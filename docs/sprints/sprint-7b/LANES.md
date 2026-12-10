# Sprint 7b lanes

Cave Guide (560–579) and Ginger Island with Perfection's Golden Walnuts (580–589). A ticket starts only when every `Depends on` is merged (sprint-7a ones too); two tickets that edit one file never run at once. Up to **5** implementers at once across sprints 7a and 7b. **Every rule in [sprint 7a's LANES](../sprint-7a/LANES.md) "Rules every sprint-7 ticket follows" binds each ticket here.**

- **Routes tests (sprint-7a gate review).** S7a-ASV-500's `SprintSevenRoutesTest` and `ShellHubsTest` assert only each Explore row's route and title, never "Coming soon" (Pro excepted). ASV-569 and ASV-586 replace the Cave Guide and Island placeholders without editing either test; content assertions live in this sprint's own `CaveGuideRoutesTest` and `IslandRootScreenTest`.
- **New UI tests build their shell through the one test-shell helper** (S7a-ASV-531, BACKLOG 13.8.7): `shellTestEnvironment` / `WithShellEnvironment` or `WithTestShell`; no test constructs a `ShellEnvironment` itself.
- **`RoomTestDb.kt` chain.** S7a-ASV-531 → S7a-ASV-525 → S7a-ASV-535 → S7a-ASV-534 → ASV-590. ASV-590 adds this sprint's three lock maps (`MinesProgress`, `MinesPrepChecklist`, `SkullCavernProgress`) to the teardown lock check; no other 7b ticket edits `RoomTestDb.kt` or `RoomTestDbTest.kt`.

## Tickets

| Ticket | Title | Layer | Depends on |
|---|---|---|---|
| ASV-560 | Type the Mines floor, guild shop, prep and rules tables | data | — |
| ASV-561 | Type the Skull Cavern, Qi target, Volcano, dwarf shop, Forge and secret-area tables, and load every Cave Guide table in one place | data | ASV-560 |
| ASV-562 | Store the deepest Mines floor, dangerous mode and opened chests, and make the prep checks and today's luck daily | logic | — |
| ASV-563 | Port the Mines planner: elevators, the next five floors, band changes, gear and the open date | logic | ASV-560, ASV-562 |
| ASV-564 | Build the Mines home model: deepest floor, next elevator, the next five floors, gear and the closed banner | logic | ASV-563, ASV-561 |
| ASV-565 | Build the floor browser and treasure list models, with focus on one floor | logic | ASV-564 |
| ASV-566 | Index where each item is found in the Mines: nodes, geodes, forage, chests and monster drops | logic | ASV-560, ASV-562 |
| ASV-567 | Build the resource finder model: "I need…", quick chips, best floors and monster drops | logic | ASV-566, ASV-564 |
| ASV-568 | Port the Mines prep checklist: suggested items, own lines, Reset and the daily clear | logic | ASV-560, ASV-561, ASV-562 |
| ASV-569 | Build the Cave Guide root and the Mines home screen | ui | S7a-ASV-500, ASV-564 |
| ASV-570 | Build the floor browser and treasure screens, and open a floor from the monster page's Mines rows | ui | S7a-ASV-500, ASV-569, ASV-565, S7a-ASV-537 |
| ASV-571 | Build the resource finder and prep checklist screens | ui | S7a-ASV-500, ASV-570, ASV-567, ASV-568 |
| ASV-572 | Port the Skull Cavern run planner and store the last kit and today's luck | logic | ASV-561, ASV-562 |
| ASV-573 | Build the Skull Cavern planner model: counts, luck, the estimate card and Qi's targets | logic | ASV-572, ASV-562 |
| ASV-574 | Build the Skull Cavern planner screen | ui | S7a-ASV-500, ASV-571, ASV-573 |
| ASV-575 | Store reached Volcano floors and opened secret areas, and browse the Forge | logic | ASV-561, ASV-562 |
| ASV-576 | Build the Volcano Dungeon model: floors, features, the Forge line, the dwarf shop and the Ginger Island banner | logic | ASV-575 |
| ASV-577 | Build the Forge and secret-area list models | logic | ASV-576, ASV-575 |
| ASV-578 | Build the Volcano Dungeon screen | ui | S7a-ASV-500, ASV-574, ASV-576 |
| ASV-579 | Build the Forge and secret-area screens | ui | S7a-ASV-500, ASV-578, ASV-577 |
| ASV-580 | Load the Ginger Island tables, its progress rules and the island's one source | logic | — |
| ASV-581 | Port the walnut tracker's model: counter, rows, solutions, grouping and the root's browse rows | logic | ASV-580 |
| ASV-582 | Port the Parrot unlocks and Journal Scraps models | logic | ASV-580, ASV-581 |
| ASV-583 | Port the Field Office model: donations per slot and each collection's walnut reward | logic | ASV-580 |
| ASV-584 | Port the Island Trader calculator and its model | logic | ASV-580 |
| ASV-585 | Draw the walnut row, the item chips, the chip flow and the counter card | ui | ASV-581 |
| ASV-586 | Build the Ginger Island root: the walnut tracker on every tab, its co-op switcher and its group's one source | ui | ASV-581, ASV-585, S7a-ASV-500 |
| ASV-587 | Build the Parrot unlocks, Field Office and Journal Scraps screens | ui | ASV-582, ASV-583, ASV-586 |
| ASV-588 | Build the Island Trader screen | ui | ASV-584, ASV-585, ASV-587 |
| ASV-589 | Count Perfection's Golden Walnuts, and open Ginger Island from them | ui | ASV-580, ASV-586, S7a-ASV-500, S7a-ASV-536, S7a-ASV-534 |
| ASV-590 | Add the Cave Guide's three process-wide locks to the teardown lock check | infra | S7a-ASV-534, S7a-ASV-525, S7a-ASV-535, ASV-562, ASV-568, ASV-572 |

Lanes: T = 560, 561; M = 562–571; S = 572–574; V = 575–579; IS = 580–589; L = 590 (locks).

## Dependency graph

```
T:  560 ─► 561
M:  562 ─► 563 (+560) ─► 564 (+561) ─► 565 ; 560 + 562 ─► 566 ─► 567 (+564) ; 560 + 561 + 562 ─► 568
    S7a-500 + 564 ─► 569 ─► 570 (+565, S7a-537) ─► 571 (+567, 568)
S:  561 + 562 ─► 572 ─► 573 ─► 574 (+571)
V:  561 + 562 ─► 575 ─► 576 ─► 577 ; 578 (+574, 576) ─► 579 (+577)
IS: 580 ─► 581 ─► 582 ; 580 ─► 583 ; 580 ─► 584 ; 581 ─► 585
    581 + 585 + S7a-500 ─► 586 ─► 587 (+582, 583) ─► 588 (+584, 585)
    580 + 586 + S7a-500 + S7a-536 + S7a-534 ─► 589
L:  S7a-534 + 562 + 568 + 572 ─► 590
route-file chains: CaveGuideRoutes.kt 569 ─► 570 ─► 571 ─► 574 ─► 578 ─► 579 ; IslandRoutes.kt 586 ─► 587 ─► 588
```

**Critical path:** the cave route-file chain, 560 → 561 → 564 → 569 → 570 → 571 → 574 → 578 → 579 (nine), with 562 → 563 → 564 beside it. **Start set:** 560, 562, 580 (no dependency), then 561, 563, 566, 572, 575, 581, 583, 584 as their parents merge; the screen tickets wait on S7a-ASV-500. 570 also waits on S7a-ASV-537, 589 on S7a-ASV-534 and 536.

## Lanes (no two lanes edit one file)

| Lane | Order | Files it owns |
|---|---|---|
| T tables | 560 → 561 | new `caveguide/` table files (560: Mines floors, guild shop, prep items, Mines rules and their fixtures; 561: Skull Cavern rules, Qi targets, planner constants, Volcano floors, dwarf shop, Forge, secret areas, and the one loader) |
| M mines | 562 → 563 → 564 → 565; 566 → 567; 568; 569 → 570 → 571 | 562: new `caveguide/` progress files, `farm/DailyDomainRegistrations.kt` (`minesPrep`, `skullLuck`), `monsters/MonsterReach.kt` (constants only), `test/…/farm/DailyDomainRegistrationsTest.kt`; 563–568: new `caveguide/` model files; 569: `ui/caveguide/CaveGuideRoutes.kt` (S7a-ASV-500's), new root and Mines home screens, new `CaveGuideRoutesTest.kt`, `CaveGuideScreenshotTest.kt`; 570: `CaveGuideRoutes.kt`, `monsters/MonsterDetailModel.kt`, `ui/monsters/MonsterDetailScreen.kt`, `ui/monsters/MonstersRoutes.kt` (after S7a-ASV-537), `MonsterDetailModelTest`, `MonsterDetailScreenTest`, `monster_detail_light.png` (re-recorded: a Mines row gains its chevron); 571: `CaveGuideRoutes.kt` |
| S skull cavern | 572 → 573 → 574 | new `caveguide/` Skull Cavern files; 574: `CaveGuideRoutes.kt` (after 571) |
| V volcano | 575 → 576 → 577; 578 → 579 | new `caveguide/` Volcano, Forge and secret-area files; 578, 579: `CaveGuideRoutes.kt` (after 574) |
| IS island | 580 → 581 → 582; 583; 584; 585; 586 → 587 → 588; 589 | new `island/**` (580 tables, progress, words, the one source; 584 edits 580's `IslandText.kt`), `ui/island/**` (`IslandRoutes.kt` 586 → 587 → 588; `IslandScreenshotTest.kt` 586 → 587 → 588), `island_*`, `walnut*_*`, `trader_*` goldens; 589: `perfection/PerfectionCalculator.kt`, `perfection/PerfectionTrackers.kt` (KDoc), `ui/perfection/PerfectionScreen.kt`, `PerfectionCalculatorTest`, `CoopPerfectionTest`, `PerfectionScreenTest`, the `perfection_*` goldens that change (after S7a-ASV-536 and 534) |

`test/…/ui/caveguide/CaveGuideRoutesTest.kt` and `CaveGuideScreenshotTest.kt` are created by 569 and then edited only along the route-file chain.

## Single-writer hotspots

| File | Edited by | Edit |
|---|---|---|
| `ui/caveguide/CaveGuideRoutes.kt` | S7a-ASV-500 → 569 → 570 → 571 → 574 → 578 → 579 | placeholder, then each screen |
| `ui/island/IslandRoutes.kt` | S7a-ASV-500 → 586 → 587 → 588 | |
| `farm/DailyDomainRegistrations.kt` | 562 only | `minesPrep`, `skullLuck` (iOS daily domains) |
| `monsters/MonsterReach.kt` | 562 only (constants) | |
| `test/…/testing/RoomTestDb.kt`, `test/…/testing/RoomTestDbTest.kt` | S7a-ASV-531 → S7a-ASV-525 → S7a-ASV-535 → S7a-ASV-534 → 590 | 590: the three Cave Guide lock maps and a held-lock case each |
| `monsters/MonsterDetailModel.kt`, `ui/monsters/MonsterDetailScreen.kt`, `ui/monsters/MonstersRoutes.kt` | S7a-ASV-537 → 570 | |
| `perfection/PerfectionCalculator.kt`, `ui/perfection/PerfectionScreen.kt` | S7a-ASV-536 → 589 | |
| `perfection/PerfectionTrackers.kt` | S7a-ASV-534 → 589 | |
| `farm/FarmStore.kt`, `farm/ProgressScope.kt`, `ui/shell/CoopScreens.kt`, `ui/perfection/PerfectionRoutes.kt`, `saveimport/**`, `StardewShell.kt`, `AndroidManifest.xml`, `StardewDatabase.kt`, `app/build.gradle` | **none** in 7b | 568 clears the prep flags under its own lock instead of a new `FarmStore` reset; every domain is classified; walnut import is not iOS behaviour |

## Persisted names (identical to iOS; never change)

All rows are `tracker_progress`; every domain here is shared except `journalScraps` (per-player), matching `farm/ProgressScope.kt` and iOS `ProgressScope.swift`.

| Domain | Entity id | Slot / format | Scope | iOS source | Ticket |
|---|---|---|---|---|---|
| `mines` | `deepestFloor` | int, clamped 0…120 | shared | `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesProgress.swift:56, 67-70` | 562 |
| `mines` | `dangerousMode` | text `true` / `false`; absent = false | shared | `MinesProgress.swift:57, 72-75` | 562 |
| `mines` | `treasure.<floor>` | completed | shared | `MinesProgress.swift:58, 96-98` | 562 |
| `minesPrep` (daily) | `item.<item id>`, `custom.<line>` | completed; cleared by Next day | shared | `MinesPrepChecklist.swift:103-104` | 568 |
| `minesPrep` | `custom` | text = JSON array of strings (`/` as `\/`); absent when empty | shared | `MinesPrepChecklist.swift:17, 93-101` | 568 |
| `skullCavern` | `skull.lastKit` | text = sorted-key JSON `{"bombs":…,"cherryBombs":…,"foodServings":…,"megaBombs":…,"staircases":…}` | shared | `SkullCavernProgress.swift:29, 75-85` | 572 |
| `skullLuck` (daily) | `luck.<veryGood\|good\|bad\|veryBad>` | completed; neutral = no row; cleared by Next day | shared | `SkullCavernProgress.swift:30, 47-61, 94` | 572 |
| `volcano` | `volcano-<n>` | completed | shared | `VolcanoProgress.swift:9, 32-38` | 575 |
| `caveAreas` | area id (`quarry-mine` …) | completed | shared | `CaveSecretAreasChecklist.swift:9, 32-38` | 575 |
| `walnuts` | walnut id | completed | shared | `Packages/IslandFeature/Sources/IslandFeature/IslandProgress.swift:7-18` | 580 |
| `parrotUnlocks` | unlock id | completed | shared | same | 580 |
| `fieldOffice` | `<collectionId>.<itemId>` (`bat.(O)827`) | completed | shared | `IslandProgress.swift:28-30` | 580 |
| `journalScraps` | scrap id | completed | per-player | `IslandProgress.swift:7-18` | 580 |

Saved list ids (written into the id record by S7a-ASV-500): `caveGuide.floors`, `caveGuide.treasure`, `caveGuide.prep`, `caveGuide.qiTargets`, `caveGuide.volcano`, `caveGuide.forge` (extra `appliesTo`: `weapon`, `innate`, `ring-combine`, `axe`, `fishingRod`, `hoe`, `pickaxe`, `wateringCan`, `pan`; absent = All), `caveGuide.secretAreas`, `island.walnuts` (extras `group` = `method`, `spoilers.showAll` = `on` shared with Secret Notes, `reachableFirst` = `off`), `island.parrotUnlocks`, `island.fieldOffice`, `island.journalScraps`. The Island Trader saves nothing.
