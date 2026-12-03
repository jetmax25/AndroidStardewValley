# ASV-421: Build the crop page and the fruit tree page, and open "Crops details" from the item page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-420 (`CropsRoutes.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Crops (fruit trees)
**iOS reference (at `034ccf35`):** `Packages/CropsFeature/Sources/CropsFeature/CropDetailViewController.swift` (title = the crop name :59; figure lines :98-113 "N Gold/Day", "Seeds: Ng", a missing figure left out; growth strip :116-131 "Planting", "Day: N", "Harvest: N Days", "Regrowth: N Days"; the "Harvest calculator" `.opens` row :189-196; `ReportableScreen` :247-249, context "Crop: <name>"), `FruitTreeDetail.swift:9-73` ("Fruits in X" / "Fruits in no season", "N days to mature", "Sapling: Ng"; chips "Open <fruit>", "Open <sapling>"); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:2388-2391` (item page domain "Crops" → the crop page), `:2547` (`makeRoutedScreen(…, domainName: "Crops")`); tests `CropsFeatureTests.swift` (`CropDetailTests`: `testTheHeaderIsTheNameInTheDisplayFaceOverTheFrameWithTheSeason`, `testTheStatsFiguresAndGrowthAreLegacysWithLegacysArt`, `testAMissingFigureIsLeftOut`, `testTheNameStartsBelowTheBar`; `testMakeDetailBuildsTheCropsDetail`), `CropsPlanningTests.swift` (`testTheChipsAndThePlantingRowOpenTheirItems`).

## Scope

- `ui/crops/CropPageScreen.kt`: `StardewDetailHeader` (`ui/design/StardewDetailHeader.kt`) with the crop's name and seasons, the figure lines, a feature-local `GrowthStrip` (phase sprites at tie-free sizes, LANES rule 4), and the "Harvest calculator" row pushing `crop/{itemId}/calculator` (ASV-423 fills it). The bar carries the **Report** button (`StardewBarTitle(onReport = …)`) with context "Crop: <name>" (LANES rule 7), from the first frame.
- `ui/crops/FruitTreePageScreen.kt`: the three lines and the two "Open …" chips, each opening its item on the same tab. No Report button (iOS's fruit tree detail is not a `ReportableScreen`).
- `ui/crops/CropsRoutes.kt`: `crop/{itemId}` and `fruitTree/{id}` (registered on every tab by ASV-400) render these; an id the tables do not hold shows the bar "Crops" over the backdrop alone (as ASV-307's unknown skill).
- Item page → "Crops details" already routes to `crop/{itemId}` (ASV-400 `domainRoute`); this ticket's test proves it lands on the real page.

## Out of scope

- The calculator (ASV-423). A fruit-tree domain button on the item page (iOS has none: `domainDetail` checks crops only, `AppShellCoordinator.swift:2388-2391`).

**Files:** new `ui/crops/{CropPageScreen,FruitTreePageScreen,GrowthStrip}.kt`, `ui/crops/CropsRoutes.kt`; tests `test/…/ui/crops/{CropPageScreenTest,CropPagesScreenshotTest}.kt`, goldens `crop_page_{light,dark}.png`, `crop_page_regrowing_light.png`, `fruit_tree_page_light.png`. About 450 lines.

## Acceptance criteria

- [ ] `CropPageScreenTest` (`RoomTestDb`): ports `testTheStatsFiguresAndGrowthAreLegacysWithLegacysArt` (Parsnip: "Planting", "Day: …", "Harvest: 4 Days"; Blueberry adds "Regrowth: 4 Days"), `testAMissingFigureIsLeftOut`, `testTheChipsAndThePlantingRowOpenTheirItems` (the fruit tree's two chips); Parsnip's item page on Explore → "Crops details" lands on `tab/Explore/crop/(O)24` (`ShellNavigator.currentRoute()`); the Report button's context reads "Crop: Parsnip"; "Harvest calculator" pushes `crop/(O)24/calculator`; an unknown id shows no root.
- [ ] Goldens `crop_page_light`, `crop_page_dark`, `crop_page_regrowing_light`, `fruit_tree_page_light`.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The growth strip is feature-local (`ui/crops`), not a `ui/design` component. | One user; keeps the catalog out of the Crops lane (sprint-5 decision for feature composables). |

## Close-out

(Implementer fills.)
