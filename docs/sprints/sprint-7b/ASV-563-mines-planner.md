# ASV-563: Port the Mines planner: elevators, the next five floors, band changes, gear and the open date

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-560 (`caveguide/MinesTables.kt`), ASV-562 (`caveguide/MinesProgress.kt`: `MinesState`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesPlanner.swift:8-75` (`MinesPlanner`, `UpcomingFloor`, `BandChange`, `GearRecommendation`, `ReachedTreasure`, `Gear`, the elevator stops), `:76-91` (`elevatorStart`, `nextElevator`, `floorsToNextElevator`), `:93-141` (`upcomingFloors(count: 5)` from the elevator start, monsters from the dangerous list in dangerous mode, a collected chest omitted; `bandChangeAhead`; `detail(ofFloor:)`), `:143-178` (`recommendedGear`: weapon, boots, ring; current = deepest unlock at or above, ties by higher price (`isWorse`); next = soonest deeper unlock, ties by higher price (`isSooner`); treasures reached with their collected flag), `:180-190` (`isOpen(on:)`: before the rules' open date is closed; missing rules = open). Fixture helper `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/Fixtures.swift:58-61`. Tests ported: `MinesPlannerTests.swift:15` `testElevatorStartNextAndDistanceOnFixtures`, `:24` `testElevatorStartNextAndDistanceOnTheRealTables`, `:36` `testDeepestFloorClampsAtBothEnds` (planner half), `:61` `testUpcomingFloorsAt37AreThirtySixToFortyWithABandChange`, `:72` `testNoBandChangeInsideOneBand`, `:79` `testUpcomingFloorsOnTheRealTablesUseTheDangerousList`, `:101` `testCollectedTreasureIsOmittedFromUpcomingFloors`, `:149` `testRecommendedGearAtTheEntranceIsFloorZeroOnly`, `:162` `testRecommendedGearAtAnUnlockFloorReturnsThatUnlock`, `:177` `testRecommendedGearAtTheEntranceOnTheRealTables`, `:190` `testIsOpenFromTheRulesOpenDate`, `:213` `testIsOpenIsTrueWhenTheRulesFailedToLoad`.

## Scope

- `…/caveguide/MinesPlanner.kt` (new): a pure function of the tables and a `MinesState`, porting every member above with iOS's tie rules. `isOpen(farm)` reads the farm's season, day and year (`farm/` context) against `MinesRules.openDate`; null rules = open.
- `MinesPlannerTest` holds iOS's `Fixtures.planner(deepest:dangerous:collected:)` and `planner(floorsFrom:)` helpers (`Fixtures.swift:58-61`, `MinesPlannerTests.swift:223-228` (`planner(floorsFrom:)`)) over ASV-560's `MinesFixtures`.

## Out of scope

- The Mines home model and its text (ASV-564). Progress (ASV-562).

**Files:** new `…/caveguide/MinesPlanner.kt`; test `test/…/caveguide/MinesPlannerTest.kt` (new). About 380 lines.

## Acceptance criteria

- [x] `MinesPlannerTest` ports by name: `elevatorStartNextAndDistanceOnFixtures`, `elevatorStartNextAndDistanceOnTheRealTables`, `deepestFloorClampsAtBothEnds` (planner half: deepest 121 starts at 120 with no next elevator and 0 to go; −3 starts at 0, next 5, 5 to go), `upcomingFloorsAt37AreThirtySixToFortyWithABandChange` (floors 36–40, band change at 40 earth → frozen, first floor's monsters `normal-earth`, dangerous `dangerous-earth`), `noBandChangeInsideOneBand` (none at 0 or 42; none below 120; at 117 floors 116–120), `upcomingFloorsOnTheRealTablesUseTheDangerousList`, `collectedTreasureIsOmittedFromUpcomingFloors`.
- [x] Same test: `recommendedGearAtTheEntranceIsFloorZeroOnly` (weapon, boots, ring; `starter-sword` by the price tie; next `mid-sword`; boots next at 10; ring next `ring-b`; no treasures), `recommendedGearAtAnUnlockFloorReturnsThatUnlock` (at 20 with chest 10 collected: `mid-sword` then `deep-sword` at 45, `leather-boots` with no next, treasures 10 and 20 collected true, false; at 19 still `starter-sword`), `recommendedGearAtTheEntranceOnTheRealTables`.
- [x] Same test: `isOpenFromTheRulesOpenDate` (Spring 1 and 4 year 1 closed; Spring 5, Summer 1 and Spring 1 year 2 open; the real open date open and the day before closed), `isOpenIsTrueWhenTheRulesFailedToLoad`.
- [x] Validate command green (`.claude/sprint-config.json`): see Close-out "Evidence".

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 375 iOS lines: `MinesPlanner.swift` 190, the `Fixtures.planner` helper 4, twelve `MinesPlannerTests` cases about 180. | Budget. |
| `isOpen(on: FarmContext)` takes the farm context (as iOS `isOpen(on: FarmContext)`), not the Room `Farm`; callers pass `FarmContext.of(farm)`. Seasons compare by `farm.Season.ordinal` (declared spring, summer, fall, winter = iOS `GDSeason.allCases`). | D1; one date type for the planner and its callers. |
| iOS's `max(by: isWorse)` / `min(by: isSooner)` become `maxWithOrNull(BEST)` / `minWithOrNull(SOONEST)` comparators with the same three keys (floor, price, id). | Same order, Kotlin idiom. |
| The two `planner` helpers live in `MinesPlannerTest`'s companion (not in `MinesFixtures`), as ASV-560 left them; `planner(floorsFrom: MinesProgress)` suspends (reads `observe().first()`), since Android's progress is a flow, not iOS's synchronous `state`. No case here uses it (iOS's only caller, `testTreasureCollectionPersistsPerFarm`, is ASV-562's and already ported); it is there for later tests. | Ticket Scope; A19 (no edit to `MinesFixtures.kt`). |
| `detail(ofFloor:)` is `internal` (iOS: internal); no test here, as iOS has none in `MinesPlannerTests`; ASV-565's floor browser exercises it. | D1. |

## Close-out

- **Done.** `caveguide/MinesPlanner.kt`: `MinesPlanner(floors, guildShop, rules: MinesRules?, state: MinesState)` with `UpcomingFloor`, `BandChange`, `GearRecommendation`, `ReachedTreasure`, `Gear`, `GEAR_CATEGORIES`, `elevatorStops`, `elevatorStart`, `nextElevator`, `floorsToNextElevator`, `upcomingFloors(count = 5)`, `bandChangeAhead(count = 5)`, `internal detail(ofFloor)`, `recommendedGear`, `isOpen(on: FarmContext)`.
- **Tests added.** `MinesPlannerTest` (12): the twelve iOS names in the acceptance boxes; helpers `planner(deepest, dangerous, collected)` and `suspend planner(floorsFrom: MinesProgress)` in its companion.
- **Evidence.** Targeted: `testDebugUnitTest --tests '*caveguide.MinesPlannerTest'` BUILD SUCCESSFUL, 12 tests, 0 failures. Validate in its two Gradle halves: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL, 415 classes, 4083 tests, 0 failures. Python: `Reference data ok`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`.
- **Mutations** (each applied alone to `MinesPlanner.kt`, `MinesPlannerTest` run, file restored; all 11 killed):

  | # | Mutation | Killed by |
  |---|---|---|
  | M1 | `elevatorStart`: `<` instead of `<=` | `elevatorStartNextAndDistanceOnFixtures`, `…OnTheRealTables`, `deepestFloorClampsAtBothEnds`, `noBandChangeInsideOneBand` |
  | M2 | `nextElevator`: `>=` instead of `>` | `elevatorStartNextAndDistanceOnFixtures`, `…OnTheRealTables`, `deepestFloorClampsAtBothEnds` |
  | M3 | upcoming window ends one floor short | `upcomingFloorsAt37…`, `noBandChangeInsideOneBand`, `upcomingFloorsOnTheRealTables…`, `collectedTreasureIsOmitted…` |
  | M4 | Dangerous mode ignored | `upcomingFloorsAt37…`, `upcomingFloorsOnTheRealTablesUseTheDangerousList` |
  | M5 | collected treasure still shown | `collectedTreasureIsOmittedFromUpcomingFloors` |
  | M6 | band change test inverted | `noBandChangeInsideOneBand`, `upcomingFloorsAt37…`, `upcomingFloorsOnTheRealTables…` |
  | M7 | current gear: lower price wins a floor tie | `recommendedGearAtTheEntranceIsFloorZeroOnly`, `recommendedGearAtAnUnlockFloorReturnsThatUnlock` |
  | M8 | next gear: lower price wins a floor tie | `recommendedGearAtTheEntranceIsFloorZeroOnly`, `recommendedGearAtAnUnlockFloorReturnsThatUnlock` |
  | M9 | reached treasures exclude the deepest floor | `recommendedGearAtAnUnlockFloorReturnsThatUnlock` |
  | M10 | null rules = closed | `isOpenIsTrueWhenTheRulesFailedToLoad` |
  | M11 | open date compares day before season | `isOpenFromTheRulesOpenDate` |

- **A19.** The merge-base diff lists only the ticket's Files plus this ticket file.

### Notes for dependent tickets

- **ASV-564 (Mines home):** build `MinesPlanner(tables.floors, tables.guildShop, tables.rules, state)` from each `MinesProgress.observe()` value; `isOpen(FarmContext.of(farm))` for the closed banner (null rules = open). `upcomingFloors()` / `bandChangeAhead()` default to 5. `recommendedGear.guild` is weapon, boots, ring in that order; `treasures` are floors `<= deepest`, by floor, with `collected`.
- **ASV-565 (floor browser):** `planner.detail(ofFloor)` is `internal` (same module); null for a floor the table lacks; a collected chest is null in it, as in the window.
- **Tests:** `MinesPlannerTest.planner(deepest, dangerous, collected)` is the iOS fixture helper; `MinesPlannerTest.planner(floorsFrom = progress)` suspends.
