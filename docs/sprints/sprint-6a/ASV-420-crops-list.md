# ASV-420: Build the Crops list

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-400, ASV-419 |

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

- [x] `CropsScreenTest` (`RoomTestDb`): ports `testTheInlinePillsAreSeasonAndSortIsInTheSheet`, `testTheHeaderIsThePatternsWithSearchCrops`, `testATapOnSortAndFilterOpensTheSheet`, `testTheSeasonPillNamesTheSeasonAndNoPlankIsLeft`, `testAChosenSeasonSurvivesAReturnUntilTheFarmMoves`, `testATapAfterASortLandsOnTheRowDrawnThere`; a crop row opens `tab/Farm/item/(O)24` for Parsnip (asserted with `ShellNavigator.currentRoute()`), a fruit tree its `fruitTree/…` route, "My plantings" `crops/plantings`, each on the tab the list is on (Farm and Today).
- [x] Goldens `crops_list_light`, `crops_list_dark`, `crops_sheet_light` (sprites at tie-free sizes, LANES rule 4).
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| A fruit tree row pushes `fruitTree/{id}` on the list's tab, not the fruit's item page. | The ticket's Scope and criterion; iOS opens the fruit's item with the tree page as its domain detail, and Android's item page has only the crops domain button (ASV-400, `AppShellCoordinator.swift:2388-2391`), so the tree page would be unreachable that way. |
| The model lives in a `CropsListHolder` ViewModel in the list's own back-stack entry (`deps.backStackEntry(CropsRoutes.crops(tab))`, else the local owner), which collects `state()` once. | DECISIONS A18 (an every-tab list holds its own per-entry source); review note 1. The model keys its plantings source on the farm id itself (`distinctUntilChanged`), so one model per entry is one source per farm id (LANES rule 3). |
| The season choice and the last-followed farm season are `rememberSaveable` and seed the holder only when it is first made. | Review note 3, as `FishingScreen`: a model rebuilt after process death starts where it was and still follows a farm season that moved meanwhile; `load()` cannot take that season. |
| `menu.reload()` on every resume (`LifecycleResumeEffect`). | Review note 2, iOS `viewWillAppear` (`displayMenu.reload()`): Crops can be live on two tabs. Ported iOS's two "two live lists" tests. |
| The empty-state row is drawn by the screen (not `StardewListScreen`'s own), with "My plantings" still under it. | iOS section 2 does not depend on the empty state; `StardewListScreen` would drop every row after the empty one. The row is hidden while a search is on (model), so a search that leaves nothing shows the empty row alone. |
| Crop and tree rows use `StardewRow`'s `tags` line for the figures (seed art, `Gold`, `calandar_icon`, no icon for last safe day and seasons), as the Cooking list. | iOS `.stats` rows; Android's stats line is the `tags` variant (Cooking, ASV-219). The title stays leading, as Cooking's. |
| `CropsText.goldPerDay`'s rounding is left as is and recorded. | Review note 5: `String.format("%.2f")` rounds half-up on the decimal (0.125 → "0.13"), iOS printf on the binary value ("0.12"). `CropsText.kt` is ASV-419's file (ASV-422 edits it next), not this ticket's; no `Crops.json` `goldPerDay` lands on such a tie in the shipped data the list draws. Follow-up in the PR. |
| No Report button. | LANES rule 7: only the crop page reports. |

## Close-out

Done. New `…/ui/crops/CropsScreen.kt` (screen, `CropsListHolder`, `CropsListMetric`); `…/ui/crops/CropsRoutes.kt` renders it on `crops` on every tab (the other four routes stay Coming soon); tests new `test/…/ui/crops/{CropsScreenTest,CropsScreenshotTest}.kt`; goldens `crops_list_light`, `crops_list_dark`, `crops_sheet_light` (no threshold). No other file touched.

- `CropsScreenTest` 15/15 (`RoomTestDb`): the six named iOS cases by name; iOS's two "two live lists" cases (`testPoppingBackRedrawsWhatTheOtherStackSaved`, `testAListComingBackKeepsWhatItsTwinSaved`, review note 4) on the Farm and Today tabs of the real shell; the routes on Farm and Today (`tab/<tab>/item/(O)24`, `tab/<tab>/fruitTree/<id>`, `tab/<tab>/crops/plantings`, by `ShellNavigator.currentRoute()`); Parsnip's row label; "0 growing"; a search that leaves nothing draws the empty-state row (no "My plantings") and its tap clears it; the loading list draws its header alone; the saved season words.
- `CropsScreenshotTest` 3/3, recorded on the Mac; 48 dp sprites at xhdpi = 96 px (6x the 16 px art).
- Validate command: `BUILD SUCCESSFUL in 12m 13s` (assembleDebug, testDebugUnitTest, verifyRoborazziDebug, lintDebug, performanceTest); `Reference data ok`; `missing 0`; `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`. The first run had one unrelated failure, `SkillsScreenTest.theCriteriaWalk_farmingToLevel10_tillerThenArtisan_thenTheRootReadsThem` (`skills.row.farming` not found); it passed alone and in the full rerun (follow-up in the PR).
- Left: ASV-421 (crop and fruit tree pages), ASV-424 (My plantings) fill the routes this list pushes; ASV-481 passes the viewed player.
