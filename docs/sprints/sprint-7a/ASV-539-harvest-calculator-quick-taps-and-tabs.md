# ASV-539: Harvest calculator: two quick taps step twice, the switches flip the current value, and the route tests run off the Farm tab (BACKLOG 13.5.1, 13.5.5, 14.3.3 in part)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | — |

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

- [ ] `HarvestCalculatorScreenTest.twoQuickTapsOnPlantedPlus_stepTwice`: with `compose.mainClock.autoAdvance = false`, two clicks on the Planted stepper's plus with no frame between them, then the clock advanced; the stepper reads "Spring 3" (from Spring 1). On the old screen it reads "Spring 2" (recorded in the close-out).
- [ ] `HarvestCalculatorScreenTest.twoQuickTapsOnHowManyMinus_stepTwice`: from 3, two quick minus clicks read 1, never 2; a third quick click stays at 1 (the range's floor).
- [ ] `HarvestCalculatorScreenTest.twoQuickTapsOnAgriculturist_endWhereTheyBegan`: two quick taps on the switch (no frame between) leave `inputs.agriculturist` off; on the old screen it ends on (recorded). The same for Paddy near water on a paddy crop (Unmilled Rice, `(O)271`, `isPaddy` in `Crops.json`): `twoQuickTapsOnPaddy_endWhereTheyBegan`.
- [ ] `theSteppersStepTheInputs` (`:301`) passes unchanged.
- [ ] `HarvestCalculatorScreenTest.testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow` and `seeAll_landsOnTheMachinesCalculatorOnTheSameTab` each run on Farm and on Villagers (new `…_onTheVillagersTab` cases or one parameterised body), asserting `ShellNavigator.currentRoute()` on each tab; the close-out records that a `ShellTab.Farm` hard-coded in `CropsRoutes.calculator`'s caller fails the Villagers case.
- [ ] `grep -n "Coming soon until ASV-464" app/src/test/java/com/pickledgames/stardewvalleyguide/ui/crops/HarvestCalculatorScreenTest.kt` finds nothing.
- [ ] No golden changes (`HarvestCalculatorScreenshotTest` untouched).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) Ports about 26 iOS lines: `HarvestCalculatorView.swift:36-61`. iOS has no quick-tap test of these controls (UIKit/SwiftUI plumbing); the new cases are Android's own. | Budget (BRIEF); D1 is the binding's read-at-tap behaviour. |
| (Plan) Layer `logic`: the fix changes no pixel and commits no golden. | BRIEF: a ticket with no golden is `logic`. |
| (Plan) No lock and no two-thread test: the inputs are screen state in one `MutableStateFlow`, written on the main thread; `update { }` is the atomic read-modify-write. The race is two taps within one frame, pinned with the paused test clock. | LANES rule 2 covers stored writes; these inputs are never stored (`HarvestCalculatorScreen.kt:106`). |
| (Plan) The second tab is Villagers. | ASV-500 replaces the Explore graph in 7a; Villagers' graph is stable and registers the Farm destinations. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
