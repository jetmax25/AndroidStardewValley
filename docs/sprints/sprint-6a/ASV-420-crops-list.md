# ASV-420: Build the Crops list

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-400, ASV-419 |

**Parity row:** `docs/parity/MATRIX.md` → Crops
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/CropsListViewController.swift` (bar title "Crops" :108, placeholder "Search crops"; pills: Season only, sort, High / Low and the toggles in the sheet :65-66, :168-221; sections :59-62, :234-246: crops, "Fruit trees", then the "My plantings" `.opens` row; taps :340-380: a crop opens its item page with the crop page as its domain detail, a fruit tree opens its fruit's item page with the fruit-tree page as its domain detail); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:256` (hub row), `:639-642` (Today `openCrops`), `:711` (`makeCropsScreen`, `coopScoped(.crops, …)`); tests `CropsDisplayOptionsTests.swift` (screen cases), `CropsPlanningTests.swift` (`testTheListsPlantingsRowPushesMyPlantingsWithTheFarmLine`), `CropsFeatureTests.swift` (`testARowTapCallsOpenItemOnceWithItsIDAndABuilderForTheOldDetail`).

## Scope

- `ui/crops/CropsScreen.kt`: `StardewList` with the search header ("Search crops"), the Season pill and the sort-and-filter sheet (`StardewFilterSheet` / `ListDisplayOptionsMenu`), the crop rows as stats rows with no box, the "Fruit trees" plank, and the "My plantings" row ("N growing"), all from `CropsListModel` (ASV-419). Bar "Crops" + farm line through `rememberShellFarmName()` (ASV-346). While loading it draws only its header (LANES rule 6).
- A crop row opens the crop's item page on the same tab (`ShellNavigator.openItem`), whose "Crops details" opens the crop page (ASV-400's domain route, ASV-421's screen); a fruit-tree row opens `fruitTree/{id}` (ASV-421); "My plantings" pushes `crops/plantings` (ASV-424 fills it; Coming soon until then).
- `ui/crops/CropsRoutes.kt` (ASV-400's): `crops` renders this screen on every tab (Farm hub row, Today's `openCrops`).

## Out of scope

- The switcher on Crops (sprint 6b ASV-481). The crop page and calculator (ASV-421…423). The old `fragments/CropsFragment.kt` stays (D11).

**Files:** new `ui/crops/CropsScreen.kt`, `ui/crops/CropsRoutes.kt` (first of 420 → 421 → 423 → 424); tests `test/…/ui/crops/{CropsScreenTest,CropsScreenshotTest}.kt`, goldens `crops_list_{light,dark}.png`, `crops_sheet_light.png`. About 450 lines.

## Acceptance criteria

- [ ] `CropsScreenTest` (`RoomTestDb`): ports `testTheInlinePillsAreSeasonAndSortIsInTheSheet`, `testTheHeaderIsThePatternsWithSearchCrops`, `testATapOnSortAndFilterOpensTheSheet`, `testTheSeasonPillNamesTheSeasonAndNoPlankIsLeft`, `testAChosenSeasonSurvivesAReturnUntilTheFarmMoves`, `testATapAfterASortLandsOnTheRowDrawnThere`; a crop row opens `tab/Farm/item/(O)24` for Parsnip (asserted with `ShellNavigator.currentRoute()`), a fruit tree its `fruitTree/…` route, "My plantings" `crops/plantings`, each on the tab the list is on (Farm and Today).
- [ ] Goldens `crops_list_light`, `crops_list_dark`, `crops_sheet_light` (sprites at tie-free sizes, LANES rule 4).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
