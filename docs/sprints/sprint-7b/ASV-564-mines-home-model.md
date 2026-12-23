# ASV-564: Build the Mines home model: deepest floor, next elevator, the next five floors, gear and the closed banner

| Status | Layer | Depends on |
|--------|-------|------------|
| done | logic | ASV-563 (`caveguide/MinesPlanner.kt`), ASV-561 (`caveguide/CaveGuideTables.kt`) |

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

- [x] `MinesHomeModelTest.theStepperAndElevatorPickerWriteTheFarmsDeepestFloorAndTheTextFollows`: at 0 "Next elevator: floor 5 — 5 floors to go"; jump to 35 and two steps up give 37 stored in `mines` / `deepestFloor`, "Next elevator: floor 40 — 3 floors to go", "37 / 120", elevator start 35; at 39 "— 1 floor to go"; a step down stores 36; jump to 120 stores 120 and reads "Bottom reached", a step up stays 120; a new model on the same farm reads 37; farm 2 starts at 0 and keeps its own 12; farm 1 still reads 37.
- [x] Same test: `at37TheRealTablesShowFloors36To40AndTheNewAreaWarning` (titles "Floor 36" … "Floor 40"; "New area ahead: Frozen from floor 40"; first ore "Copper Ore"; monsters text starts "Monsters: "; floor 36 has gem and geode icons, Amethyst and Topaz among them, each with an "Open <name>" action; at 42 no warning), `theDangerousSwitchPersistsAndSwapsTheMonsters` (floor 1 "Normal Earth", on → text `"true"` and "Dangerous Earth"), `theGearCardShowsTheBestBuyNowAndTheNextUnlock` (at 37 "Weapon: (G)mid-sword" and "Next unlocks at floor 45: (G)deep-sword"; at 120 "Nothing more to unlock"), `theClosedBannerShowsBeforeTheOpenDateOnly` (Spring 4 "The Mines open on Spring 5, Year 1"; after `FarmStore.advanceDay` none).
- [x] Same test: `anOreIconOpensItsItemAndAMonsterNameCallsShowMonster` ("Open Copper Ore" opens `(O)378`; "Show Normal Earth" shows `normal-earth`), `withoutShowMonsterMonsterNamesArePlainText` (actions only "Open Copper Ore"; "Monsters: Normal Earth"; `showMonster` does nothing), `aNextFloorRowCarriesAnActionPerIconAndMonster` (the model half of iOS `:293`: at 9 the first row is floor 6; floor 10's actions are "Open (T)10"; the row's label lists title, subtitle, ores, monsters).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 480 iOS lines: `MinesViewModel.swift` 325, eight `MinesScreenTests` cases about 155. | Budget. |
| The model is a `StateFlow` over Room flows (no reload call): the farm switch and day advance iOS observes arrive through `FarmStore`'s flows. ~~The tests switch farms through `FarmStore` and assert the next emitted state.~~ (Replaced by the farm-id row below: a farm switch is a new model.) | DECISIONS A13 (loads keyed on the farm id); A18 (each screen's own source over the shared store). |
| Monster names open through a nullable `showMonster`, as iOS's optional `showMonster`; the screen passes the push to `MonstersRoutes.monster(tab, id)` (ASV-569). | iOS `AppShellCoordinator.swift:479-511`. |
| Constructor is `MinesHomeModel(tables, store, farmId, scope, player: ChecklistPlayer = HOST, openItem, showMonster = null)`: the `player` parameter after the farm, as `MinesProgress(store, farmId, player)` (carry from the ASV-562 review). Reads are the host's (`mines` is shared); every write goes through `MinesProgress`, which asks `player.forWrite(farmId)` at write time (A20). | One co-op pattern; A20. |
| The model is keyed on `farmId` (Scope's signature), so it does not follow `FarmStore.selectFarm`: iOS's `store.switchFarm(key: 1)` + `reload()` becomes a second model on farm 2 in the test (farm 2 at 0, writes 12; farm 1 still 37 on the old and a new model). The screen (ASV-569) keys the model on the current farm id (A13). The date half still flows: `FarmStore.farms()` re-emits on a day advance or date edit, so `closedBanner` follows. | Scope signature wins over the Decisions row's "switch farms through FarmStore"; A13. |
| Writes (`setDeepestFloor`, `stepUp`, `stepDown`, `jumpToElevator`, `setDangerousMode`) are `suspend` and return when stored; the state lands through the store's flow (the screen runs them through `launchEdit`, A13). `stepUp` / `stepDown` call ASV-562's locked `stepDeepestFloor(±1)` (fresh read under `MinesProgress.lockFor`, LANES rule 2), not iOS's `deepestFloor ± 1` from the drawn value. Each write carries the LANES rule 17 comment (all are iOS edits past the check-off wrapper). | LANES rules 2, 17. |
| `MinesHomeState.isLoaded` is false until the Mines rows and the farm's date have both been read once (LANES rule 6: the screen draws its header alone meanwhile). | Rule 6. |
| Plural: `MinesText.nextElevator(next, left)` with `if (left == 1)` (iOS catalog `one` / `other`), no plurals resource (English only, D9). | Scope allows either. |
| Two Android-only cases: `twoQuickStepsStepTwice` (kills a step computed from the drawn state) and `theFourBrowseRowsAreTheirScreensTitles` (the title half of iOS `testTheFourBrowseRowsOpenTheirOwnScreens`; the pushes are ASV-569's). | Rule 2 evidence; `BROWSE_ROWS` pinned. |

## Close-out

- **Done.** `caveguide/MinesFloorRow.kt`: `MinesFloorRow` (`ItemIcon` ore / gem / geode / treasure, `Monster`, `Action` with `Target.Item` / `Target.Monster`; `title`, `subtitle`, `specialFloorsText`, `monstersText`, `accessibilityLabel`, `actions`), `MinesText` (band, special-floor, icon-kind, category names, `date`, `nextElevator` plural), `MinesFloorRowBuilder(tables, monstersOpen)` (`name(of)` with the raw-id fallback, `row(floor, deepest)`). `caveguide/MinesHomeModel.kt`: `MinesHomeState` and `MinesHomeModel` (`state: StateFlow`, `GearLine`, `Destination`, `BROWSE_ROWS`, `SCREEN_NAME`, the five writes, `openItem`, `showMonster`, `perform`, `monstersOpen`).
- **Review of #356.** `theClosedBannerShowsBeforeTheOpenDateOnly` adds a second farm past the open date (no banner there; farm 1's stays); `theGearCardShowsTheBestBuyNowAndTheNextUnlock` pins `weapon.itemId`. Mutants: banner reads the first farm in the list (`farms.firstOrNull()`) killed by `theClosedBannerShowsBeforeTheOpenDateOnly` ("farm 2 read another farm's date"); `itemId` from the next unlock killed by `theGearCardShowsTheBestBuyNowAndTheNextUnlock`; baseline `MinesHomeModelTest` 10/10.
- **Tests added.** `MinesHomeModelTest` (10): the seven iOS names in the acceptance boxes, `aNextFloorRowCarriesAnActionPerIconAndMonster` (model half of iOS `:293`), `twoQuickStepsStepTwice`, `theFourBrowseRowsAreTheirScreensTitles`.
- **Evidence.** Targeted `testDebugUnitTest --tests '*caveguide.MinesHomeModelTest'`: BUILD SUCCESSFUL, 10 tests, 0 failures. Validate: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL, 420 classes, 4119 tests, 0 failures. Python: `Reference data ok`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- **Mutations** (each applied alone, `MinesHomeModelTest` run, file restored; 9 of 9 killed):

  | # | Mutation | Killed by |
  |---|---|---|
  | M1 | plural: `left == 0` for the one form | `theStepperAndElevatorPickerWriteTheFarmsDeepestFloorAndTheTextFollows` |
  | M2 | `stepUp` writes the drawn floor + 1 | `twoQuickStepsStepTwice`, `theStepper…` |
  | M3 | banner reads the new-farm date, not the farm's | `theClosedBannerShowsBeforeTheOpenDateOnly` |
  | M4 | Dangerous switch writes `false` | `theDangerousSwitchPersistsAndSwapsTheMonsters` |
  | M5 | "Nothing to unlock" | `theGearCardShowsTheBestBuyNowAndTheNextUnlock` |
  | M6 | monsters always open | `withoutShowMonsterMonsterNamesArePlainText` |
  | M7 | an item action calls `showMonster` | `anOreIconOpensItsItemAndAMonsterNameCallsShowMonster` |
  | M8 | treasure icon dropped | `aNextFloorRowCarriesAnActionPerIconAndMonster` |
  | M9 | warning names the old band | `at37TheRealTablesShowFloors36To40AndTheNewAreaWarning` |

- **A19.** The merge-base diff lists the ticket's three Files and this ticket file only.

### Notes for dependent tickets

- **ASV-565 (floor browser, treasure):** reuse `MinesFloorRowBuilder(tables, monstersOpen)`.`row(planner.detail(ofFloor)!!, deepest)`; `MinesText` holds the band and date words; `MinesFloorRow.Action.Target` is what `perform` dispatches on.
- **ASV-567 (resource finder):** the dangerous switch is `MinesHomeModel.setDangerousMode(on)` (suspend), stored as `mines` / `dangerousMode` text.
- **ASV-569 (screen):** build the model on `rememberKeyedScope(farmId, …)` (A14, the ASV-537 pattern), since `state` uses `SharingStarted.Eagerly` and must be cancelled with its farm's scope; name the composable `MinesFloorRowView` so it does not clash with `caveguide.MinesFloorRow`; pass `player = ChecklistPlayer(coop)`, `openItem`, `showMonster = { deps.push(MonstersRoutes.monster(tab, it)) }`; run writes through `launchEdit`; draw the header alone while `!state.isLoaded`; Browse rows from `MinesHomeModel.BROWSE_ROWS`; the row's one-stop semantics use `accessibilityLabel` and `actions`.
