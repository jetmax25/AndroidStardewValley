# ASV-563: Port the Mines planner: elevators, the next five floors, band changes, gear and the open date

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-560 (`caveguide/MinesTables.kt`), ASV-562 (`caveguide/MinesProgress.kt`: `MinesState`) |

**Parity row:** `docs/parity/MATRIX.md` → Cave guide
**iOS reference (at `034ccf35`):** `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesPlanner.swift:8-75` (`MinesPlanner`, `UpcomingFloor`, `BandChange`, `GearRecommendation`, `ReachedTreasure`, `Gear`, the elevator stops), `:76-91` (`elevatorStart`, `nextElevator`, `floorsToNextElevator`), `:93-141` (`upcomingFloors(count: 5)` from the elevator start, monsters from the dangerous list in dangerous mode, a collected chest omitted; `bandChangeAhead`; `detail(ofFloor:)`), `:143-178` (`recommendedGear`: weapon, boots, ring; current = deepest unlock at or above, ties by higher price (`isWorse`); next = soonest deeper unlock, ties by higher price (`isSooner`); treasures reached with their collected flag), `:180-190` (`isOpen(on:)`: before the rules' open date is closed; missing rules = open). Fixture helper `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/Fixtures.swift:58-61`. Tests ported: `MinesPlannerTests.swift:15` `testElevatorStartNextAndDistanceOnFixtures`, `:24` `testElevatorStartNextAndDistanceOnTheRealTables`, `:36` `testDeepestFloorClampsAtBothEnds` (planner half), `:61` `testUpcomingFloorsAt37AreThirtySixToFortyWithABandChange`, `:72` `testNoBandChangeInsideOneBand`, `:79` `testUpcomingFloorsOnTheRealTablesUseTheDangerousList`, `:101` `testCollectedTreasureIsOmittedFromUpcomingFloors`, `:149` `testRecommendedGearAtTheEntranceIsFloorZeroOnly`, `:162` `testRecommendedGearAtAnUnlockFloorReturnsThatUnlock`, `:177` `testRecommendedGearAtTheEntranceOnTheRealTables`, `:190` `testIsOpenFromTheRulesOpenDate`, `:213` `testIsOpenIsTrueWhenTheRulesFailedToLoad`.

## Scope

- `…/caveguide/MinesPlanner.kt` (new): a pure function of the tables and a `MinesState`, porting every member above with iOS's tie rules. `isOpen(farm)` reads the farm's season, day and year (`farm/` context) against `MinesRules.openDate`; null rules = open.
- `MinesPlannerTest` holds iOS's `Fixtures.planner(deepest:dangerous:collected:)` and `planner(floorsFrom:)` helpers (`Fixtures.swift:58-61`, `MinesPlannerTests.swift:223-228` (`planner(floorsFrom:)`)) over ASV-560's `MinesFixtures`.

## Out of scope

- The Mines home model and its text (ASV-564). Progress (ASV-562).

**Files:** new `…/caveguide/MinesPlanner.kt`; test `test/…/caveguide/MinesPlannerTest.kt` (new). About 380 lines.

## Acceptance criteria

- [ ] `MinesPlannerTest` ports by name: `elevatorStartNextAndDistanceOnFixtures`, `elevatorStartNextAndDistanceOnTheRealTables`, `deepestFloorClampsAtBothEnds` (planner half: deepest 121 starts at 120 with no next elevator and 0 to go; −3 starts at 0, next 5, 5 to go), `upcomingFloorsAt37AreThirtySixToFortyWithABandChange` (floors 36–40, band change at 40 earth → frozen, first floor's monsters `normal-earth`, dangerous `dangerous-earth`), `noBandChangeInsideOneBand` (none at 0 or 42; none below 120; at 117 floors 116–120), `upcomingFloorsOnTheRealTablesUseTheDangerousList`, `collectedTreasureIsOmittedFromUpcomingFloors`.
- [ ] Same test: `recommendedGearAtTheEntranceIsFloorZeroOnly` (weapon, boots, ring; `starter-sword` by the price tie; next `mid-sword`; boots next at 10; ring next `ring-b`; no treasures), `recommendedGearAtAnUnlockFloorReturnsThatUnlock` (at 20 with chest 10 collected: `mid-sword` then `deep-sword` at 45, `leather-boots` with no next, treasures 10 and 20 collected true, false; at 19 still `starter-sword`), `recommendedGearAtTheEntranceOnTheRealTables`.
- [ ] Same test: `isOpenFromTheRulesOpenDate` (Spring 1 and 4 year 1 closed; Spring 5, Summer 1 and Spring 1 year 2 open; the real open date open and the day before closed), `isOpenIsTrueWhenTheRulesFailedToLoad`.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 375 iOS lines: `MinesPlanner.swift` 190, the `Fixtures.planner` helper 4, twelve `MinesPlannerTests` cases about 180. | Budget. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
