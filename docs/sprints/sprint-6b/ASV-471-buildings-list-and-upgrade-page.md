# ASV-471: Build the Buildings list and the upgrade page

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-470, S6a-ASV-400 (`ui/buildings/BuildingsRoutes.kt` placeholders) |

**Parity row:** `docs/parity/MATRIX.md` → Buildings, tools, renovations
**iOS reference (at `034ccf35`):** `Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsViews.swift:27-61` (`BuildingsListView`: a tracker list with the pinned planner header), `:63-130` (`UpgradeDetailView` / `UpgradeDetailContent`: the done row, the plan row, planks "About" and "Materials", a material row opens its item); `BuildingsFeature.swift:74-98` (`make`, `makeDetail(rowID:)`, `makeDetail(buildingID:)`; every screen re-reads on appearance and on a farm change); `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:262` (hub row "Buildings", icon `Hardwood`), `:797-814` (`makeBuildingsScreen`, `buildingsDeps`), `:2186-2191` (an `upgrade` search result opens the page; an id the tables no longer hold falls back to the Buildings list); tests `BuildingsScreenTests.swift:29` `testTheRenderedChecklistComposesItsPartsAndItsRowsAct`, `:67` `testAComputedRowOffersNoBox`, `:80` `testTheRenderedDetailDrawsItsBoxesFactsAndMaterialsWhichAct`; `BuildingsListViewModelTests.swift:108` `testTheFactoryPushesTheDetailAndThePlanner`; `BuildingsWiringTests.swift:46` `testTheBuildingsHubRowOpensTheChecklist`, `:62` `testBuildingAndRenovationBoxesAreCheckOffsAndThePlannerAndToolLevelsAreNot`; `SearchTests.swift:597` `testADeluxeBarnSearchOpensTheBuildingsDetail`, `:614` `testAnUpgradeNoLongerInTheTablesFallsBackToBuildings`.

## Scope

- `ui/buildings/BuildingsListScreen.kt` (new): bar "Buildings" + the shell's farm line; `StardewTrackerList` over ASV-470's `BuildingsListModel` (list id `buildings`, "Search buildings", sort / relevant-now / show-completed sheet), the pinned "Upgrade planner" row (pushes the planner route, S6a's placeholder until ASV-472), three section planks, badges, boxes through `launchEdit` (no box on a tier built by a later one); header-only while loading.
- `ui/buildings/UpgradePageScreen.kt` (new): bar titled with the row's name; the done row, "In upgrade plan", the facts, the materials (each opens its item); edits stay on the page (iOS reloads in place, A12). No Report button (not a `ReportableScreen`). An unknown row id falls back to the Buildings list (iOS `:2186-2191`), drawn in place on that route.
- `ui/buildings/BuildingsRoutes.kt` (S6a-ASV-400's file): the list and `upgrade/{rowId}` render these on **every** tab (Perfection pushes the list from the Checklists tab, ASV-473; Animals pushes a page, ASV-468); the list and its pages share one source per farm id and viewed player through a remembered holder where they sit in one graph, per-entry sources elsewhere (A14, A18). Each source's `BuildingsProgress` gets `writePlayer = { coop.viewedPlayerId(farmId) }` (ASV-496's `ChecklistPlayer.forWrite`), never `environment.viewedPlayer` and never `{ playerId }` (sprint-6a README decision 9; added at the sprint-6a close).

## Out of scope

- The planner screen (ASV-472, same route file, after this). Perfection's rows (ASV-473). The switcher (ASV-481).

**Files:** new `ui/buildings/{BuildingsListScreen,UpgradePageScreen}.kt`, `ui/buildings/BuildingsRoutes.kt`; tests `test/…/ui/buildings/{BuildingsScreenTest,BuildingsScreenshotTest}.kt`; goldens `buildings_list_{light,dark}.png`, `upgrade_page_big_coop_light.png`, `upgrade_page_pickaxe_gold_light.png`. About 500 lines.

## Acceptance criteria

- [ ] `BuildingsScreenTest` (`RoomTestDb`): `theBuildingsHubRowOpensTheChecklist` (`ShellNavigator.currentRoute()` = `tab/Farm/buildings`); `theRenderedChecklistComposesItsPartsAndItsRowsAct` (ticking Coop makes Big Coop relevant); `aComputedRowOffersNoBox` (Coop under a ticked Big Coop); `theRenderedPageDrawsItsBoxesFactsAndMaterialsWhichAct`; `theListPushesThePageAndThePlanner` (routes by `currentRoute()`); `buildingAndRenovationBoxesAreCompletionsAndPlanAndToolLevelsAreNot`.
- [ ] Same test: `aDeluxeBarnSearchOpensItsPageOnTheSearchedTab` (Explore, `upgrade:building:deluxeBarn` → `tab/Explore/upgrade/building:deluxeBarn`); `anUpgradeNoLongerInTheTablesFallsBackToBuildings`.
- [ ] Goldens above, exact on Linux.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|

## Close-out

(Implementer fills.)
