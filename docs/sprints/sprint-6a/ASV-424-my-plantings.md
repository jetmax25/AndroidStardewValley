# ASV-424: Port and build My plantings

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-423 (`CropsRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Crops (my plantings)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/PlantingsViewModel.swift:8-170` (list id `crops.plantings` :42, placeholder "Search plantings", screen "My plantings" :44; sorts "Next harvest" (stored as in-game) / A–Z; hide-completed is the default; row "Crop ×N"; statuses :125-140 "Ready today", "Ready in N days", "Ready to harvest", "Next regrow: X (in N days)", "Season over", "Harvested"; the Harvested box only on a one-shot crop :17, :37; `toggleHarvested` :146, a check-off; `remove` :152 "Remove planting"; a row opens its crop item; empty text "No plantings yet. Add one from a crop's harvest calculator."), `PlantingsView.swift:7-110` (`StardewListScreen` with a context-menu remove; bar = screen name + farm line); tests `CropsPlanningTests.swift` (`testReadyTodayArrivesWithTheFarmsDate`, `testARegrowingPlantingShowsItsNextRegrowAndAnOutdoorOneEndsWithItsSeason`, `testAHarvestedOneShotIsHiddenByHideCompleted`, `testTheListsPlantingsRowPushesMyPlantingsWithTheFarmLine`, `testAPlantingRowIsOneElementWithItsActions`).

## Scope

- `…/crops/PlantingsModel.kt`: rows from `PlantingsStore` (ASV-418) and `PlantingHarvests`, the statuses and sorts above over `ListDisplayOptionsStore` id `crops.plantings` (in the id record since ASV-400), search, hide-completed; `toggleHarvested` and `remove` through the store (its lock).
- `ui/crops/PlantingsScreen.kt`: `StardewTrackerList` (`ui/design/StardewTrackerList.kt`) with a box only on one-shot rows, "Remove planting" as a long-press menu item and a custom accessibility action, a row tap opening the crop's item page on the same tab. Header-only while loading (LANES rule 6). Bar "My plantings" + `rememberShellFarmName()`.
- `ui/crops/CropsRoutes.kt`: `crops/plantings` renders it on every tab (pushed from the Crops list and the calculator).

## Out of scope

- Editing a planting (iOS has none). The co-op switcher (sprint 6b ASV-481).

**Files:** new `…/crops/PlantingsModel.kt`, `ui/crops/PlantingsScreen.kt`, `ui/crops/CropsRoutes.kt`; tests `test/…/crops/PlantingsModelTest.kt`, `test/…/ui/crops/{PlantingsScreenTest,PlantingsScreenshotTest}.kt`, goldens `plantings_{light,dark}.png`, `plantings_empty_light.png`. About 500 lines.

## Acceptance criteria

- [ ] `PlantingsModelTest` ports `testReadyTodayArrivesWithTheFarmsDate`, `testARegrowingPlantingShowsItsNextRegrowAndAnOutdoorOneEndsWithItsSeason`, `testAHarvestedOneShotIsHiddenByHideCompleted`; each status string once; the list id is `crops.plantings`.
- [ ] `PlantingsScreenTest` (`RoomTestDb`): ports `testTheListsPlantingsRowPushesMyPlantingsWithTheFarmLine` and `testAPlantingRowIsOneElementWithItsActions`; ticking Harvested writes the completed slot and removing deletes the index entry; a row opens `…/item/(O)…` on the same tab.
- [ ] Goldens `plantings_light`, `plantings_dark`, `plantings_empty_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Remove is not confirmed, as iOS. | D1 (README decision 7's rule for deletes). |

## Close-out

(Implementer fills.)
