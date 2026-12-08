# ASV-471: Build the Buildings list and the upgrade page

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-470, S6a-ASV-400 (`ui/buildings/BuildingsRoutes.kt` placeholders) |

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

- [x] `BuildingsScreenTest` (`RoomTestDb`): `theBuildingsHubRowOpensTheChecklist` (`ShellNavigator.currentRoute()` = `tab/Farm/buildings`); `theRenderedChecklistComposesItsPartsAndItsRowsAct` (ticking Coop makes Big Coop relevant); `aComputedRowOffersNoBox` (Coop under a ticked Big Coop); `theRenderedPageDrawsItsBoxesFactsAndMaterialsWhichAct`; `theListPushesThePageAndThePlanner` (routes by `currentRoute()`); `buildingAndRenovationBoxesAreCompletionsAndPlanAndToolLevelsAreNot`.
- [x] Same test: `aDeluxeBarnSearchOpensItsPageOnTheSearchedTab` (Explore, `upgrade:building:deluxeBarn` → `tab/Explore/upgrade/building:deluxeBarn`); `anUpgradeNoLongerInTheTablesFallsBackToBuildings`.
- [x] Goldens above, exact on Linux.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| The planner route stays a Coming soon placeholder, but now inside the nested graph `tab/<key>/buildingsGroup` (the list is its start), so ASV-472's planner shares the group's one source by `rememberBuildingsSource`. | A14: the list and the screens pushed over it read one source; ASV-472 only swaps the placeholder for its screen. |
| `upgrade/{rowId}` sits beside the group, not in it (as Machines' `machine/{id}`): pushed over the list it finds the group's entry and shares its holder; pushed on a tab with no list (search, Animals, Perfection) it holds its own per-entry source. | A14 inside one graph, A18 elsewhere; a page inside the group would open a Buildings group under every search result. |
| The list drawn in place of an unknown id keeps its source in its own entry (`shareGroup = false`), never the group's. | The group's list model carries `openRow` and the search; a fallback list sharing it would rebind them for the list beneath. |
| The list model is built on first use (`by lazy`) inside `BuildingsSource`. | A page's own source then collects no list reads. |
| While loading, the bar and the list's header (field and "Sort & filter") draw, as Machines does. | LANES rule 6 ("a list draws only its header"); iOS's `TrackerListView` always shows its header. |
| The list's `openRow` pushes only an id the catalog names (`UpgradeRef.parse` then `catalog.name`); the model's `openRow` / `openPlanner` are set in a `SideEffect` with the latest `deps`. | iOS `make`'s `guard let detail = makeDetail(...) else { return }`: an unknown id pushes nothing. |
| The facts are one `StardewCard` with one `Text` (lines joined `\n`) and one TalkBack stop, not `StardewFactCard`. | iOS `BuildingsFactCard` is one `Text`; `StardewFactCard` spaces lines `space.xs` apart. |
| The page's bar has no farm line; the list's has it. | iOS `UpgradeDetailHostingController` sets only `title`; `BuildingsListHostingController` calls `setStardewBarTitle(screen:farm:)`. |
| The page ends with `space.l` under the last row (as `MachinePage`), not iOS's `assistantBubbleClearance` spacer. | Android has no assistant bubble; the merged Machines page set the pattern. |
| "A check-off" (iOS's ad hook count) is asserted as the completion flag written, and an edit as the int or text slot. | Android has no ad hook, as `BuildingsProgressTest` records. |
| `testTheFactoryPushesTheDetailAndThePlanner` is ported as `theListPushesThePageAndThePlanner`; `makeDetail(buildingID:)` is `BuildingsRoutes.upgrade(tab, UpgradeRef(UpgradeKind.BUILDING, id))`, whose unknown id draws the list. | Ticket AC names; ASV-470's Decisions table assigned the factory test here; Animals' link (ASV-468) routes through the ref. |
| Four tests beyond the AC: `aComputedPageDrawsNoDoneRow`, `aPageWithNoMaterialsDrawsNoMaterialsPlank`, `whileItLoadsOnlyTheHeaderDraws`, `aRowIdThatDoesNotParseFallsBackToBuildings`. | Each pins an iOS branch (`canToggleDone`, `materials.isEmpty`, the loading rule, `UpgradeRef(rowID:)` nil) a mutation must fail. |

## Close-out

- Tests: `BuildingsScreenTest` 12, `BuildingsScreenshotTest` 4, all pass; goldens recorded with `./gradlew :app:recordRoborazziDebug --tests '*ui.buildings.BuildingsScreenshotTest'` (only the four named files appeared).
- Validate command run locally: `./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug --no-daemon` with `-Xmx4g`: BUILD SUCCESSFUL (7 m 32 s).
- Every test that toggles waits in `@After` for `BuildingsProgress.lockFor(farmId, HOST)` through `compose.waitUntil` (no blocking `withLock` on the main thread); every `runBlocking` is under `withTimeout`.
- Mutations (each applied, `BuildingsScreenTest` run, failed, reverted):
  - done row drawn when not toggleable (`if (true)` for `if (state.canToggleDone)`): `aComputedPageDrawsNoDoneRow` FAILED.
  - Materials plank always drawn (`if (true)` for `if (model.materials.isNotEmpty())`): `aPageWithNoMaterialsDrawsNoMaterialsPlank` FAILED.
  - header-only gate removed (`!state.isLoaded` dropped): `whileItLoadsOnlyTheHeaderDraws` FAILED.
  - unknown id pushed (`openRow`'s catalog check removed): `theListPushesThePageAndThePlanner` FAILED.
- Outside the ticket's Files: none.
