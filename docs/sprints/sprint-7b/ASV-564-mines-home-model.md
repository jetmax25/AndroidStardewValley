# ASV-564: Build the Mines home model: deepest floor, next elevator, the next five floors, gear and the closed banner

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-563 (`caveguide/MinesPlanner.kt`), ASV-561 (`caveguide/CaveGuideTables.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesViewModel.swift:12-89` (`MinesFloorRow`: `ItemIcon` ore / gem / geode / treasure, `Monster`, `Action` item or monster; `title` "Floor 37"; `subtitle` band · sub-theme · Elevator · Reached; `specialFloorsText` "Possible: …"; `monstersText` "Monsters: …"; `accessibilityLabel`; `actions` "Open <item>" per icon, then "Show <monster>" per monster only when monsters open), `:92-135` (`MinesText`: band, special-floor, icon-kind and category names; `date` "Spring 5, Year 1"), `:139-165` (`MinesFloorRowBuilder.row`: names from the item graph, monsters from the monster table), `:177-325` (`MinesViewModel`: `Destination`, `GearLine`, `screenName` "The Mines", `browseRows` :193-198 "Floor browser", "Treasure", "Resource finder", "Prep checklist"; `reload` :244-272 builds `nextElevatorText` "Next elevator: floor 40 — 3 floors to go" / "— 1 floor to go" / "Bottom reached", `progressText` "37 / 120", `upcoming`, `newAreaWarning` "New area ahead: Frozen from floor 40", `gear`, `elevatorStops` 0, 5 … 120, `elevatorStart`, `closedBanner` "The Mines open on Spring 5, Year 1"; reloads on every farm-context change; `setDeepestFloor`, `stepUp` / `stepDown` :296-297, `jumpToElevator` :300, `setDangerousMode` :302, `openItem`, `showMonster`, `perform`). Tests ported: `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesScreenTests.swift:101` `testTheStepperAndElevatorPickerWriteTheFarmsDeepestFloorAndTheTextFollows`, `:143` `testAt37TheRealTablesShowFloors36To40AndTheNewAreaWarning`, `:165` `testTheDangerousSwitchPersistsAndSwapsTheMonsters`, `:174` `testTheGearCardShowsTheBestBuyNowAndTheNextUnlock`, `:186` `testTheClosedBannerShowsBeforeTheOpenDateOnly`, `:268` `testAnOreIconOpensItsItemAndAMonsterNameCallsShowMonster`, `:280` `testWithoutShowMonsterMonsterNamesArePlainText`, and the model half of `:293` `testANextFloorRowIsOneElementWithACustomActionPerIconAndMonster` (the rendered half is ASV-569's).

## Scope

- `…/caveguide/MinesFloorRow.kt` (new): `MinesFloorRow` and `MinesText` with iOS's exact English strings, and the row builder (item names from `CaveGuideTables`' item graph, monster names from its monster rows; an unknown id shows its raw id, as iOS's fallback).
- `…/caveguide/MinesHomeModel.kt` (new): `MinesHomeModel(tables, store, farmId, scope, openItem, showMonster: ((String) -> Unit)?)` exposing one `StateFlow<MinesHomeState>` (every published value above) from `MinesProgress.observe()` combined with the farm's date (`FarmStore.farms()`), so a day advance or a date edit updates `closedBanner` (iOS reloads on `farmContextDidChange`). Writes: `setDeepestFloor`, `stepUp` / `stepDown` (ASV-562's locked `stepDeepestFloor`), `jumpToElevator`, `setDangerousMode`, each passing the viewed player at write time (DECISIONS A20). `BROWSE_ROWS` lists the four titles with their destinations.
- The plural form: "1 floor to go" for one floor, "N floors to go" otherwise (iOS's catalog variation; the Android string is a plurals resource or a `when`, as `StardewText` already does elsewhere).

## Out of scope

- The screen (ASV-569). The floor browser and treasure models (ASV-565). Localization beyond English (D9/S9).

**Files:** new `…/caveguide/{MinesFloorRow,MinesHomeModel}.kt`; test `test/…/caveguide/MinesHomeModelTest.kt` (new). About 480 lines.

## Acceptance criteria

- [ ] `MinesHomeModelTest.theStepperAndElevatorPickerWriteTheFarmsDeepestFloorAndTheTextFollows`: at 0 "Next elevator: floor 5 — 5 floors to go"; jump to 35 and two steps up give 37 stored in `mines` / `deepestFloor`, "Next elevator: floor 40 — 3 floors to go", "37 / 120", elevator start 35; at 39 "— 1 floor to go"; a step down stores 36; jump to 120 stores 120 and reads "Bottom reached", a step up stays 120; a new model on the same farm reads 37; farm 2 starts at 0 and keeps its own 12; farm 1 still reads 37.
- [ ] Same test: `at37TheRealTablesShowFloors36To40AndTheNewAreaWarning` (titles "Floor 36" … "Floor 40"; "New area ahead: Frozen from floor 40"; first ore "Copper Ore"; monsters text starts "Monsters: "; floor 36 has gem and geode icons, Amethyst and Topaz among them, each with an "Open <name>" action; at 42 no warning), `theDangerousSwitchPersistsAndSwapsTheMonsters` (floor 1 "Normal Earth", on → text `"true"` and "Dangerous Earth"), `theGearCardShowsTheBestBuyNowAndTheNextUnlock` (at 37 "Weapon: (G)mid-sword" and "Next unlocks at floor 45: (G)deep-sword"; at 120 "Nothing more to unlock"), `theClosedBannerShowsBeforeTheOpenDateOnly` (Spring 4 "The Mines open on Spring 5, Year 1"; after `FarmStore.advanceDay` none).
- [ ] Same test: `anOreIconOpensItsItemAndAMonsterNameCallsShowMonster` ("Open Copper Ore" opens `(O)378`; "Show Normal Earth" shows `normal-earth`), `withoutShowMonsterMonsterNamesArePlainText` (actions only "Open Copper Ore"; "Monsters: Normal Earth"; `showMonster` does nothing), `aNextFloorRowCarriesAnActionPerIconAndMonster` (the model half of iOS `:293`: at 9 the first row is floor 6; floor 10's actions are "Open (T)10"; the row's label lists title, subtitle, ores, monsters).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 480 iOS lines: `MinesViewModel.swift` 325, eight `MinesScreenTests` cases about 155. | Budget. |
| The model is a `StateFlow` over Room flows (no reload call): the farm switch and day advance iOS observes arrive through `FarmStore`'s flows. The tests switch farms through `FarmStore` and assert the next emitted state. | DECISIONS A13 (loads keyed on the farm id); A18 (each screen's own source over the shared store). |
| Monster names open through a nullable `showMonster`, as iOS's optional `showMonster`; the screen passes the push to `MonstersRoutes.monster(tab, id)` (ASV-569). | iOS `AppShellCoordinator.swift:479-511`. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
