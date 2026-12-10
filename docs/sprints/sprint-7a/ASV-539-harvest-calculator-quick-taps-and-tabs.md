# ASV-539: Harvest calculator: two quick taps step twice, the switches flip the current value, and the route tests run off the Farm tab (BACKLOG 13.5.1, 13.5.5, 14.3.3 in part)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | — |

**Backlog:** `docs/sprints/BACKLOG.md` 13.5.1, 13.5.5, and the `HarvestCalculatorScreenTest.kt` part of 14.3.3 (deleted from the backlog by the sprint-7 plan; 14.3.3's other files are ASV-545's).
**Parity row:** `docs/parity/MATRIX.md` → Crops (profit, my plantings, fruit trees, best use) (fixes on a ticked row)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/HarvestCalculatorView.swift:40-41` (the Planted stepper, `value: $model.plantDay`), `:46` (Year, `$model.plantYear`), `:54` (How many, `$model.quantity`), `:58` (Agriculturist, `isOn: $model.agriculturist`), `:60` (Paddy near water, `isOn: $model.paddyNearWater`): SwiftUI's `Stepper` and toggle read the binding's current value at each tap, so two quick taps step twice and a toggle flips what the model holds, never what was drawn.

## Scope

- **13.5.1** `…/ui/crops/HarvestCalculatorScreen.kt` (line numbers on `c3204d5b`; the row's are 2 to 5 lower):
  - The private `Stepper` computes the new value from the drawn `current` (`onStep = { up -> onChange((current + if (up) 1 else -1).coerceIn(range)) }`, `:547`), and the three steppers hand it the drawn input (`current = inputs.plantDay` `:336`, `inputs.plantYear` `:350`, `inputs.quantity` `:370`), so two taps inside one frame give +1. Make the stepper hand on the step (`onStep: (up: Boolean) -> Unit`) and compute inside the model's atomic update: `actions.update { it.copy(plantDay = (it.plantDay + step).coerceIn(range)) }` (and the same for `plantYear`, `quantity`). `canDecrement` / `canIncrement` still read the drawn value (they only enable the buttons).
  - The Agriculturist and Paddy switches pass the value the switch drew (`inputs.agriculturist` `:376`, `inputs.paddyNearWater` `:383`) and set `it.copy(agriculturist = on)`, so two quick taps set one value twice. Flip inside the update: `actions.update { it.copy(agriculturist = !it.agriculturist) }` (and Paddy).
  - `HarvestCalculatorModel.update` (`…/crops/HarvestCalculatorModel.kt:210`) is already `inputState.update(change)` (atomic): no model change. The menus (season, fertilizer, where, best-use quality) set a chosen value and need no change.
- **13.5.5** `test/…/ui/crops/HarvestCalculatorScreenTest.kt`: every case runs on the Farm tab (`showCalculator`'s `tab: ShellTab = ShellTab.Farm`, `:143`; the shell cases `testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow` `:214` and `seeAll_landsOnTheMachinesCalculatorOnTheSameTab` `:365` click the Farm tab), so a hard-coded `ShellTab.Farm` in the screen or `CropsRoutes` would pass (LANES rule 5). Run both route cases on the Farm tab and on the Villagers tab (a shared private body taking the tab; the Farm destinations are registered on every tab, `ui/shell/StardewShell.kt:225`), asserting `tab/Villagers/crop/(O)190/calculator`, `tab/Villagers/crops/plantings` and `tab/Villagers/machines/calculator?input=(O)258`. The Villagers tab, not Explore: ASV-500 rebuilds the Explore graph in sprint 7a.
- **14.3.3 (this part)** the KDoc of `seeAll_landsOnTheMachinesCalculatorOnTheSameTab` (`:363`) says "(Coming soon until ASV-464)"; ASV-464 shipped the chain calculator in sprint 6b. Drop the parenthesis.

## Out of scope

- The calculator's figures, menus and profit section; the Artisan / Tiller flips (already a fresh read through `SkillsProgress.flipToggle`, `twoQuickTapsOnArtisan_endWhereTheyBegan` `:454`).
- 14.3.3's animal KDocs and `AnimalsScreenTest.kt:330` (ASV-545).

**Files:** `…/ui/crops/HarvestCalculatorScreen.kt`; tests `test/…/ui/crops/HarvestCalculatorScreenTest.kt`. About 120 lines.

## Acceptance criteria

- [x] `HarvestCalculatorScreenTest.twoQuickTapsOnPlantedPlus_stepTwice`: with `compose.mainClock.autoAdvance = false`, two clicks on the Planted stepper's plus with no frame between them, then the clock advanced; the stepper reads "Spring 3" (from Spring 1). On the old screen it reads "Spring 2" (recorded in the close-out).
- [x] `HarvestCalculatorScreenTest.twoQuickTapsOnHowManyMinus_stepTwice`: from 3, two quick minus clicks read 1, never 2; a third quick click stays at 1 (the range's floor).
- [x] `HarvestCalculatorScreenTest.twoQuickTapsOnAgriculturist_endWhereTheyBegan`: two quick taps on the switch (no frame between) leave `inputs.agriculturist` off; on the old screen it ends on (recorded). The same for Paddy near water on a paddy crop (Unmilled Rice, `(O)271`, `isPaddy` in `Crops.json`): `twoQuickTapsOnPaddy_endWhereTheyBegan`.
- [x] `theSteppersStepTheInputs` (`:301`) passes unchanged.
- [x] `HarvestCalculatorScreenTest.testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow` and `seeAll_landsOnTheMachinesCalculatorOnTheSameTab` each run on Farm and on Villagers (new `…_onTheVillagersTab` cases or one parameterised body), asserting `ShellNavigator.currentRoute()` on each tab; the close-out records that a `ShellTab.Farm` hard-coded in `CropsRoutes.calculator`'s caller fails the Villagers case.
- [x] `grep -n "Coming soon until ASV-464" app/src/test/java/com/pickledgames/stardewvalleyguide/ui/crops/HarvestCalculatorScreenTest.kt` finds nothing.
- [x] No golden changes (`HarvestCalculatorScreenshotTest` untouched).
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports about 26 iOS lines: `HarvestCalculatorView.swift:36-61`. iOS has no quick-tap test of these controls (UIKit/SwiftUI plumbing); the new cases are Android's own. | Budget (BRIEF); D1 is the binding's read-at-tap behaviour. |
| (Plan) Layer `logic`: the fix changes no pixel and commits no golden. | BRIEF: a ticket with no golden is `logic`. |
| (Plan) No lock and no two-thread test: the inputs are screen state in one `MutableStateFlow`, written on the main thread; `update { }` is the atomic read-modify-write. The race is two taps within one frame, pinned with the paused test clock. | LANES rule 2 covers stored writes; these inputs are never stored (`HarvestCalculatorScreen.kt:106`). |
| (Plan) The second tab is Villagers. | ASV-500 replaces the Explore graph in 7a; Villagers' graph is stable and registers the Farm destinations. |
| (Impl) The private `Stepper` takes `onStep: (up: Boolean) -> Unit`; one private `stepped(value, up, range)` applies the step to the model's value inside `actions.update`. | One rule for the three steppers; the range lives where the update runs, so the floor and ceiling hold for taps made in one frame. |
| (Impl) The quick taps call the node's semantics click action N times in one `runOnUiThread` block with `mainClock.autoAdvance = false`, then advance one frame. | Gesture injection can advance the clock between clicks; the action calls are certain to share one drawn frame (the `twoQuickTapsOnArtisan` pattern). |
| (Impl) The switch cases read the switch in the frame that draws a later Planted + step ("Spring 2", then "Spring 3"). | The drawn inputs follow the model a hop later than an idle wait (a probe on the old screen read Off, then On 200 ms later), so an "Off" read right after the taps would pass on the old screen. The inputs are one value, so the frame that draws the later day also draws the switch as the taps left it. |
| (Impl) The file's five direct `ShellEnvironment(...)` constructions go through a private `testEnvironment()` on `buildTestShellEnvironment` (same arguments, same defaults). | Coordinator rule: new tests use the ASV-531 builder; BACKLOG 15.2 moves a file onto it when its owner next edits it. No other file touched. |

## Close-out

**Tests added** (`HarvestCalculatorScreenTest`, 15 → 23 cases): `twoQuickTapsOnPlantedPlus_stepTwice`, `threeQuickTapsOnPlantedPlus_stopAtTheLastDay` and `threeQuickTapsOnYearPlus_stopAtTheLastYear` (review: the ceiling), `twoQuickTapsOnHowManyMinus_stepTwice`, `twoQuickTapsOnAgriculturist_endWhereTheyBegan`, `twoQuickTapsOnPaddy_endWhereTheyBegan`, `testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow_onTheVillagersTab`, `seeAll_landsOnTheMachinesCalculatorOnTheSameTab_onTheVillagersTab` (the two route cases share a private body taking the tab). iOS has no quick-tap case for these controls (Decisions); the two iOS-named route cases keep their names.

**Commands**
- `./gradlew testDebugUnitTest --tests '…HarvestCalculatorScreenTest'` on the fix: 21 tests, 0 failures.
- Old screen (`HarvestCalculatorScreen.kt` from `origin/master` `0dedfd54`) with `ShellTab.Farm` hard-coded in `CropPageScreen.kt`'s `CropsRoutes.calculator(...)` call and in the calculator's `MachinesRoutes.calculator` / `CropsRoutes.plantings` pushes: 21 tests, 6 failed:
  - `twoQuickTapsOnPlantedPlus_stepTwice`: `expected:<Spring [3]> but was:<Spring [2]>` (the old screen reads **Spring 2**).
  - `twoQuickTapsOnHowManyMinus_stepTwice`: `expected:<[1]> but was:<[2]>`.
  - `twoQuickTapsOnAgriculturist_endWhereTheyBegan` / `twoQuickTapsOnPaddy_endWhereTheyBegan`: no node tagged with `ToggleableState = Off` after the two taps (the old screen ends **on**; a probe printed `[Off]` then `[On]` ×4 at 200 ms steps).
  - `testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow_onTheVillagersTab`: `expected:<tab/[Villagers]/crop/(O)190/calcula...> but was:<tab/[Farm]/crop/(O)190/calcula...>` (a `ShellTab.Farm` in `CropsRoutes.calculator`'s caller fails the Villagers case; the Farm case passes).
  - `seeAll_landsOnTheMachinesCalculatorOnTheSameTab_onTheVillagersTab`: `expected:<tab/[Villagers]/machines/calculator...> but was:<tab/[Farm]/machines/calculator...>`.
- Fix with `coerceIn(range)` dropped from `stepped` and both switch updates made no-ops (`actions.update { it }`): `twoQuickTapsOnHowManyMinus_stepTwice` `expected:<[1]> but was:<[0]>`; both switch cases fail on the third tap's `On` read.
- Review round (ranges now one shared constant each, `HarvestCalculatorMetric.DAY_RANGE` / `YEAR_RANGE` / `QUANTITY_RANGE`, read by the buttons and by `stepped`; `quickTaps` restores `autoAdvance` in `finally`): the class passes 23/23. Mutations against the two ceiling cases (from Spring 26 and Year 97, three quick + taps):
  - Year steps the drawn `inputs.plantYear`: `threeQuickTapsOnYearPlus_stopAtTheLastYear` `expected:<9[9]> but was:<9[8]>`.
  - Planted update range widened to `1..FarmDate.DAYS_PER_SEASON + 1`: `threeQuickTapsOnPlantedPlus_stopAtTheLastDay` `expected:<Spring 2[8]> but was:<Spring 2[9]>`.
  - Swapped pair: Planted steps the drawn `inputs.plantDay` → `but was:<Spring 2[7]>`; Year range widened to `1..MAX_YEAR + 1` → `but was:<[100]>`.
- `assembleDebug lintDebug performanceTest`: BUILD SUCCESSFUL.
- `testDebugUnitTest verifyRoborazziDebug`: BUILD SUCCESSFUL in 7m 49s (3561 tests, 0 failures, 0 errors).
- `check_reference_data.py`, `check_item_images.py`, `sync_ios_content.py --check`, `build_v4_id_map.py --check`: all exit 0.
- `grep -n "Coming soon until ASV-464" …/HarvestCalculatorScreenTest.kt`: no match (exit 1).
- No golden and no `HarvestCalculatorScreenshotTest` change (`git diff --stat` lists the screen, its test and this ticket only).

**Downstream notes**
- The same drawn-value fault remains elsewhere, out of this ticket's scope (candidate BACKLOG rows for the next plan):
  - Steppers stepping the drawn value: `ui/notes/TodoEditorScreen.kt:162` (`onDay(form.day + …)`), `:170` (`onYear(form.year + …)`), `ui/animals/AnimalEditorScreen.kt:192` (`onCount(count + …)`), and `ui/villagers/VillagerRelationshipCards.kt:146-150` → `VillagerDetailScreen.kt:292-293` (`setStepper(hearts)`; `FriendshipEditorScreen.kt:120-129` already sends a step).
  - Switches storing the drawn `on`: `ui/farm/FarmSettingsScreen.kt:307`, `:312`, `:329`; `ui/notes/TodoEditorScreen.kt:102` (`setHasDueDate(on)`).
  - `ui/crops/HarvestCalculatorScreen.kt:247`: a model rebuilt on a player switch starts from `latestInputs` (the drawn inputs), so a tap made during the rebuild is lost.
  - Skills and Fish ponds already step in the model (`SkillPageScreen.kt:94`, `FishPondScreen.kt:95`: `model.step(up)`).
- 14.3.3's other files (animal KDocs, `AnimalsScreenTest.kt:330`) are ASV-545's (merged in #304).
