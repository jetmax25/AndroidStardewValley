# ASV-423: Build the harvest calculator

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-421 (`CropsRoutes.kt`), ASV-422 |

**Parity row:** `docs/parity/MATRIX.md` → Crops (profit, best use)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/HarvestCalculatorView.swift` (entry plank; steppers "Planted: Season D" :40, "Year N" 1…99 :46, "How many: N" 1…999 :54; pickers Season :43, Fertilizer ("No fertilizer") :48, Where :51; toggles "Agriculturist" :58, "Paddy near water" :60 for a paddy crop; "Harvest N: …" lines :73; plank "Profit per day" :84 with the Quality / Raw / Keg / Jar table; toggles "Artisan" :104, "Tiller" :105; best use with its Quality picker :122-139 and "See all"; "Add planting" and its confirmation; the "My plantings" row), `CropDetailViewController.swift:189-220` (bar "Harvest calculator" with the farm line); tests `CropsPlanningTests.swift` (`testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow`, `testTheCalculatorScreenComposesEveryPartAndItsControlsAct`), `CropsBestUseTests.swift` (`testTheSectionIsDrawnAndSeeAllActs`).

## Scope

- `ui/crops/HarvestCalculatorScreen.kt`: every part above over `HarvestCalculatorModel` (ASV-422). Toggle rows are `StardewRow` with a `StardewSwitch` (`ui/design/StardewControls.kt:54`) control, steppers `StardewStepperCard` (`ui/design/StardewFactCard.kt:92`) or the feature's own row; no new `ui/design` component (BACKLOG 2.10's toggle row stays later). Writes go through `launchEdit` (`ui/design/StardewEdits.kt`) and the page stays open (iOS reloads in place, A12). Inputs are `rememberSaveable` (A13).
- "See all" pushes `machines/calculator?input={itemId}` on the same tab (ASV-400 registers it on every tab: Coming soon until sprint 6b ASV-464). "My plantings" pushes `crops/plantings` (ASV-424).
- `ui/crops/CropsRoutes.kt`: `crop/{itemId}/calculator` renders it; its model is the page's own (`rememberCoroutineScope`, A14 "a page's own model").

## Out of scope

- The chain calculator screen (sprint 6b). My plantings (ASV-424).

**Files:** new `ui/crops/HarvestCalculatorScreen.kt`, `ui/crops/CropsRoutes.kt`; tests `test/…/ui/crops/{HarvestCalculatorScreenTest,HarvestCalculatorScreenshotTest}.kt`, goldens `harvest_calculator_{light,dark}.png`. About 500 lines.

## Acceptance criteria

- [ ] `HarvestCalculatorScreenTest` (`RoomTestDb`): ports `testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow`, `testTheCalculatorScreenComposesEveryPartAndItsControlsAct`, `testTheSectionIsDrawnAndSeeAllActs`; choosing Speed-Gro changes the "Harvest 1" line; Artisan on persists `professionToggles/artisan = on` for the host and Tiller stays off; **Add planting** shows the confirmation and one `plantings` row; "See all" lands on `tab/Farm/machines/calculator?input=…` (`ShellNavigator.currentRoute()`).
- [ ] Goldens `harvest_calculator_light`, `harvest_calculator_dark` (Blueberry, Summer 1).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
