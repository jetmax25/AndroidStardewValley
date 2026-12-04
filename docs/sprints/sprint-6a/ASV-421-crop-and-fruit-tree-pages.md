# ASV-421: Build the crop page and the fruit tree page, and open "Crops details" from the item page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-420 (`CropsRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Crops (fruit trees)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/CropDetailViewController.swift` (title = the crop name :59; figure lines :98-113 "N Gold/Day", "Seeds: Ng", a missing figure left out; growth strip :116-131 "Planting", "Day: N", "Harvest: N Days", "Regrowth: N Days"; the "Harvest calculator" `.opens` row :189-196; `ReportableScreen` :247-249, context "Crop: <name>"), `FruitTreeDetail.swift:9-73` ("Fruits in X" / "Fruits in no season", "N days to mature", "Sapling: Ng"; chips "Open <fruit>", "Open <sapling>"); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:2388-2391` (item page domain "Crops" → the crop page), `:2547` (`makeRoutedScreen(…, domainName: "Crops")`); tests `CropsFeatureTests.swift` (`CropDetailTests`: `testTheHeaderIsTheNameInTheDisplayFaceOverTheFrameWithTheSeason`, `testTheStatsFiguresAndGrowthAreLegacysWithLegacysArt`, `testAMissingFigureIsLeftOut`, `testTheNameStartsBelowTheBar`; `testMakeDetailBuildsTheCropsDetail`), `CropsPlanningTests.swift` (`testTheChipsAndThePlantingRowOpenTheirItems`).

## Scope

- `ui/crops/CropPageScreen.kt`: `StardewDetailHeader` (`ui/design/StardewDetailHeader.kt`) with the crop's name and seasons, the figure lines, a feature-local `GrowthStrip` (phase sprites at tie-free sizes, LANES rule 4), and the "Harvest calculator" row pushing `crop/{itemId}/calculator` (ASV-423 fills it). The bar carries the **Report** button (`StardewBarTitle(onReport = …)`) with context "Crop: <name>" (LANES rule 7), from the first frame.
- `ui/crops/FruitTreePageScreen.kt`: the three lines and the two "Open …" chips, each opening its item on the same tab. No Report button (iOS's fruit tree detail is not a `ReportableScreen`).
- `ui/crops/CropsRoutes.kt`: `crop/{itemId}` and `fruitTree/{id}` (registered on every tab by ASV-400) render these; an id the tables do not hold shows the bar "Crops" over the backdrop alone (as ASV-307's unknown skill).
- Item page → "Crops details" already routes to `crop/{itemId}` (ASV-400 `domainRoute`); this ticket's test proves it lands on the real page.

## Out of scope

- The calculator (ASV-423).
- The fruit's item page as the way into the tree page. *Corrected in review:* iOS **does** reach the tree page from an item page: the Crops list's fruit-tree row opens the fruit's item page with the tree page as that page's domain detail, so the item page's "Crops details" opens the tree page (`CropsListViewController.swift` `didSelectRowAt`, the `fruitTreesSection` branch, about lines 348-358; `AppShellCoordinator.swift` `cropsDeps`' `itemOpener(on:domainName: "Crops")`, about line 721, and `openFindingDetail`, about lines 2362-2376). `domainDetail` (`:2388-2391`) checks crops only, which is why a fruit opened any other way has no tree button. Android's item page takes no caller-supplied domain detail yet, and `ItemDetailScreen.kt` (ASV-430, then ASV-410) and `ChecklistsNavGraph.kt` (ASV-400 only) are not this ticket's, so the list's row keeps pushing `fruitTree/{id}` directly (ASV-420): a recorded deviation, with a follow-up below.

**Files:** new `ui/crops/{CropPageScreen,FruitTreePageScreen,GrowthStrip}.kt`, `ui/crops/CropsRoutes.kt`; tests `test/…/ui/crops/{CropPageScreenTest,CropPagesScreenshotTest}.kt`, goldens `crop_page_{light,dark}.png`, `crop_page_regrowing_light.png`, `fruit_tree_page_light.png`. About 450 lines.

## Acceptance criteria

- [x] `CropPageScreenTest` (`RoomTestDb`): ports `testTheStatsFiguresAndGrowthAreLegacysWithLegacysArt` (Parsnip: "Planting", "Day: …", "Harvest: 4 Days"; Blueberry adds "Regrowth: 4 Days"), `testAMissingFigureIsLeftOut`, `testTheChipsAndThePlantingRowOpenTheirItems` (the fruit tree's two chips); Parsnip's item page on Explore → "Crops details" lands on `tab/Explore/crop/(O)24` (`ShellNavigator.currentRoute()`); the Report button's context reads "Crop: Parsnip"; "Harvest calculator" pushes `crop/(O)24/calculator`; an unknown id shows no root.
- [x] Goldens `crop_page_light`, `crop_page_dark`, `crop_page_regrowing_light`, `fruit_tree_page_light` (exact, no threshold; green on Linux CI run 47305839555).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The growth strip is feature-local (`ui/crops`), not a `ui/design` component. | One user; keeps the catalog out of the Crops lane (sprint-5 decision for feature composables). |
| **Deviation (review correction 1):** the fruit tree page is reached from the Crops list's row directly (`fruitTree/{id}`), not through the fruit's item page and its "Crops details" as on iOS. | iOS opens the fruit's item page with the tree page as its domain detail (`CropsListViewController.swift` fruit-tree branch, `AppShellCoordinator.swift` `cropsDeps` `itemOpener` and `openFindingDetail`). Android's item page has no caller-supplied domain detail; `ItemDetailScreen.kt` belongs to ASV-430 then ASV-410 and `ChecklistsNavGraph.kt` to ASV-400 only (LANES rule 1), so neither is edited here. **Follow-up:** after ASV-410 merges, the item page takes a domain override (a route and its title), and the list's fruit-tree row opens the fruit's item with `fruitTree/{id}` as that override, as iOS. The Out of scope line is corrected above. |
| The crop page hides a quality with no energy or health (`CropPageFacts.statRows`), so no crop draws an iridium row. | Review correction 2: iOS `GDStats` needs all three values, so `crop.stats[.iridium]` is nil for every crop (`CropDetailViewController.swift` `statRows`); Android's `FishingModel.statRows` applies the same rule for fish. Test `aQualityWithNoEnergyOrHealth_isLeftOut`. |
| The fruit tree half of iOS `testTheChipsAndThePlantingRowOpenTheirItems` is ported (`testTheChipsAndThePlantingRowOpenTheirItems_theFruitTreesChips`): Apple Tree's chips open `(O)613` then `(O)633`; lines "Fruits in Fall", "28 days to mature", "Sapling: 4000g". | Review correction 3. The calculator and planting halves are ASV-423's and ASV-424's. |
| The header's name stays beside the frame in `screenTitle`, not iOS's display face over the frame (`nameRole: .displayTitle, nameAbove: true`). | Android's `StardewDetailHeader` has no name-above layout and is lane D's file; iOS moved the name above because 48 pt beside the frame broke "Cauliflower" mid-word, so the display face beside the frame would break words. Follow-up for the design lane: a name-above option. |
| The figure lines (iOS `StardewFigureLines`) are a private composable in `CropPageScreen.kt`. | One user, as the growth strip; Android's design system has no figure-lines component and `ui/design` is not this ticket's. |
| The phase art is a fixed 40 dp (iOS `StatsMetric.phaseImage`), not grown with the text size. | Tie-free at the goldens' xhdpi (80 px: the 48 × 48, 50 × 80, 41 × 91 and 55 × 80 phase art), checked by `thePhaseAndFigureArt_isDrawnAtATieFreeSize`; the strip stacks at the accessibility sizes, so the labels never clip. |
| The goldens draw Sunflower (two seasons, no regrowth, a negative gold per day) and Corn (two seasons, regrowing), not Parsnip and Blueberry. | A one-season crop draws the season's icon (48 × 32 art in the 32 dp line icon: 64 × 43 at xhdpi, one tied row, as `VillagerDetailScreenshotTest` records), and LANES rule 4 allows no threshold. Parsnip and Blueberry are asserted by `CropPageScreenTest`. The shared header sprite and stats icons draw the same on the Mac and Linux since ASV-452. |
| While the table loads, and for an id it does not hold, the bar reads "Crops" with no Report; the Report appears with the crop's name on the first frame that draws the crop. | The ticket's "an id the tables do not hold shows the bar Crops over the backdrop alone" (as ASV-307's unknown skill); iOS builds the page from a crop it already holds, so its bar always has one. |
| The "Harvest calculator" row is always drawn. | iOS draws it only with farm services (a `HarvestCalculatorModel`); Android's every-tab route always exists (ASV-400), and ASV-423 fills it. |

## Close-out

Done. New `…/ui/crops/CropPageScreen.kt` (screen, `CropPage`, the figure lines, `CropPageFacts`, `CropPageMetric`), `…/ui/crops/FruitTreePageScreen.kt` (screen, `FruitTreeFacts`, `FruitTreePageMetric`), `…/ui/crops/GrowthStrip.kt`; `…/ui/crops/CropsRoutes.kt` renders them on `crop/{itemId}` and `fruitTree/{id}` on every tab (the calculator and My plantings stay Coming soon); tests new `test/…/ui/crops/{CropPageScreenTest,CropPagesScreenshotTest}.kt`; goldens `crop_page_light`, `crop_page_dark`, `crop_page_regrowing_light`, `fruit_tree_page_light` (no threshold). No other file touched.

- `CropPageScreenTest` 13/13 (`RoomTestDb`): `testMakeDetailBuildsTheCropsDetail`, `testTheStatsFiguresAndGrowthAreLegacysWithLegacysArt` (Parsnip: "Planting", "Day: 1"–"Day: 3", "Harvest: 4 Days"; Blueberry adds "Regrowth: 4 Days"), `testAMissingFigureIsLeftOut`, the fruit tree half of `testTheChipsAndThePlantingRowOpenTheirItems` (`(O)613`, `(O)633`), review correction 2 (`aQualityWithNoEnergyOrHealth_isLeftOut`), Parsnip's item page on Explore → "Crops details" → `tab/Explore/crop/(O)24`, Report sends "Crop: Parsnip", "Harvest calculator" → `tab/Farm/crop/(O)24/calculator`, a tree chip → `tab/Farm/item/(O)633`, an unknown id draws the bar "Crops" and no page. UI waits use the plural `fetchSemanticsNodes()` only.
- `CropPagesScreenshotTest` 5/5: four goldens recorded on the Mac at `w410dp-h1000dp-xhdpi`, and `thePhaseAndFigureArt_isDrawnAtATieFreeSize` (32 phase and figure icons tie-free at 80 px and 64 px).
- `ui.crops.*` 36/36.
- Validate command (4 GB heap): `BUILD SUCCESSFUL in 13m 26s` (assembleDebug, testDebugUnitTest, verifyRoborazziDebug, lintDebug, performanceTest); `Reference data ok`; `missing 0`; `guidedata check ok: 79 files match MANIFEST.json`; `v4 id map and seed databases up to date`. The first run failed only on the known flake `SkillsScreenTest.theCriteriaWalk_farmingToLevel10_tillerThenArtisan_thenTheRootReadsThem` (as ASV-420 recorded); the rerun passed.
- Goldens: the first Linux CI run (47235131268) differed by 96 to 134 px in the shared header sprite and stats icons (tied nearest-neighbour samples). After ASV-452 (#241, deterministic nearest-neighbour scaling) merged, the branch merged `origin/master` and the four goldens were re-recorded with no threshold; Linux CI run 47305839555 is green.
- Follow-ups: the item page's domain override for the fruit-tree row (after ASV-410); a name-above option for `StardewDetailHeader` (design lane).
