# ASV-400: Bind the Farm hub rows, every-tab farm routes, search kinds and "Crops details"

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — (S5 ASV-300 merged) |

**Parity row:** `docs/parity/MATRIX.md` → Farm (S6): farms list and settings, save import, crops, machines, animals, buildings, notes (routing for all)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` — Farm hub rows 243-273 (Farm Settings, Farms, Import from Save, Crops, Machines, Animals, Buildings, Fish Ponds, Notes & To-dos, Goal Planner, Crop Planner); `.crops` / `.crop(name:)` routes 319-324; Today's `openCrops` 639-642 and `openTodo` 664-667 (`pushTodoEditor` 1383); `openSearchResult` `.machine` 2168-2173, `.animal` 2174-2179, `.upgrade` 2186-2191 (each: the detail, or the feature's root when the id is gone); `domainDetail` crops 2388-2391 (a crop item's "Crops" button opens the crop page).

**The only S6 edit of `ui/shell/ShellHubs.kt`, `ui/search/SearchRouting.kt`, `ui/checklists/ChecklistsNavGraph.kt`, `ui/design/ListDisplayOptions.kt`, and the first of `ui/shell/StardewShell.kt`** (ASV-402, ASV-407 follow; LANES hotspots).

## Scope

- New `ui/farm/FarmNavGraph.kt` (the `ChecklistsNavGraph.kt` pattern):
  - `FarmDependencies` (environment's `guideData`, `farmStore`, `feedback`, the tab's `push(route)`, `openItem`), `rememberFarmDependencies(tab, navigator)`.
  - `farmHubRowRoute(row)`: Farm hub rows 0 Farm Settings, 1 Farms, 2 Import from Save, 3 Crops, 4 Machines, 5 Animals, 6 Buildings, 8 Notes & To-dos → `tab/Farm/<slug>`; 7 Fish Ponds keeps `ChecklistsRoutes.fishPonds`; 9 Goal Planner, 10 Crop Planner stay Coming soon (S8).
  - `farmDestinations(tab, deps)`: calls each feature route file's registration, **on every tab** (README decision 3).
- `ui/shell/ShellHubs.kt` `hubRowRoute`: `Farm -> farmHubRowRoute(row)`; `ui/shell/StardewShell.kt`: one `farmDestinations(tab, …)` call in each tab's `navigation { }` beside `checklistDestinations`.
- New route files, each registering its routes with `ComingSoonScreen` naming the feature (the hub row's title) until its screen ticket, which then edits only that file. Builders take the tab, `Uri.encode` arguments:
  - `ui/farm/FarmRoutes.kt`: `farms`, `farms/edit/{farmId}` (`-1` = new), `farmSettings`.
  - `ui/saveimport/SaveImportRoutes.kt`: `saveImport`.
  - `ui/crops/CropsRoutes.kt`: `crops`, `crop/{itemId}`, `fruitTree/{id}`, `crop/{itemId}/calculator`, `crops/plantings`.
  - `ui/machines/MachinesRoutes.kt`: `machines`, `machines/list`, `machine/{id}`, `machines/calculator?input={itemId}`.
  - `ui/animals/AnimalsRoutes.kt`: `animals`, `animals/roster`, `animal/{typeId}`, `animals/entry/{uuid}`, `animals/edit/{uuid}` (`new` = add).
  - `ui/buildings/BuildingsRoutes.kt`: `buildings`, `upgrade/{rowId}` (`building:coop`), `buildings/planner`.
  - `ui/notes/NotesRoutes.kt`: `notes`, `notes/notes`, `todo/{id}` (`new` = add), `note/{id}`.
- `ui/search/SearchRouting.kt` `comingSoonFeature`: MACHINE, ANIMAL, UPGRADE return `null` (today `"Machines"`, `"Animals"`, `"Buildings"`, lines 69-72); the `when` stays exhaustive; SHOP stays "Shops" (S7).
- `ChecklistsRoutes.searchRoute` (`ChecklistsNavGraph.kt:275`): MACHINE → `machine/{id}` (`MachineSearchProvider.ID_PREFIX` dropped), ANIMAL → `animal/{id}` (`AnimalSearchProvider.ID_PREFIX`), UPGRADE → `upgrade/{rowId}` (`BuildingsSearchProvider.ID_PREFIX`, leaving `<kind>:<id>`). Never null for these kinds (the `checkNotNull` in `SearchRouting.destination`); an unknown id is the page's own empty state (ASV-300's rule).
- `ChecklistsRoutes.domainRoute` (`:251-258`): `ItemDetailStrings.DOMAIN_CROPS` → `crop/{itemId}` (no fruit-tree domain: iOS checks crops only, 2388-2391).
- `ui/today/TodayRoute.kt`: `openCrops` (`:145`) pushes `crops` on the Today tab; `openTodo` (`:148`) pushes `todo/{id}`. `toggleTodo` stays a no-op (ASV-429).
- `ui/design/ListDisplayOptions.kt` id record: `crops`, `crops.plantings`, `artisan.machines`, `animals.chores`, `animals.roster`, `buildings`, `notes.todos`, `notes.notes` (README decision 4).
- Existing tests moved off what S6 ships (LANES "Routing tests"): `ShellActivityTest` `hubRow_opensComingSoonNamingTheFeature_andBackReturnsToTheHub` uses "Goal Planner" (`:171-189` today use "Notes & To-dos"); `ChecklistsNavGraphTest` `theDomainButton_opensFishingCookingAndMuseumRoutes_andCropsStillOpensComingSoon` (`:196-215`) asserts `tab/Explore/crop/(O)24` and is renamed `…_andCropsOpensTheCropPage`; its null loop (`:226`) drops "Crops details"; `ShellActivityTest` `today_villagerScheduleSectionAndInSeasonRowsOpenTheirRoutesOnTheTodayTab` (its "In season now → Crops" step, about lines 361–366, asserts the text `ShellStrings.comingSoon(TodayRouteStrings.CROPS)`) asserts `ShellNavigator.currentRoute() == "tab/Today/crops"` instead, so ASV-420's real Crops screen never breaks it (review of #204, finding 2); `SearchRoutingTest` gets `Route` rows for MACHINE, ANIMAL, UPGRADE.

## Out of scope

- Every screen (ASV-402…428, sprint 6b). The co-op chrome (ASV-407).

**Files:** new `…/ui/farm/{FarmNavGraph,FarmRoutes}.kt`, `…/ui/{saveimport/SaveImportRoutes,crops/CropsRoutes,machines/MachinesRoutes,animals/AnimalsRoutes,buildings/BuildingsRoutes,notes/NotesRoutes}.kt`; `…/ui/shell/{StardewShell,ShellHubs}.kt`, `…/ui/search/SearchRouting.kt`, `…/ui/checklists/ChecklistsNavGraph.kt`, `…/ui/today/TodayRoute.kt`, `…/ui/design/ListDisplayOptions.kt`; tests new `test/…/ui/farm/SprintSixRoutesTest.kt`, `test/…/ui/checklists/ChecklistsNavGraphTest.kt`, `test/…/ui/search/SearchRoutingTest.kt`, `test/…/ui/shell/ShellHubsTest.kt`, `app/src/testDebug/…/ui/shell/ShellActivityTest.kt`. About 450 lines.

## Acceptance criteria

- [ ] New `SprintSixRoutesTest` (Robolectric, `RoomTestDb`): the eight Farm rows open `tab/Farm/{farmSettings,farms,saveImport,crops,machines,animals,buildings,notes}` and Fish Ponds still `tab/Farm/fishPonds`, asserted by `ShellNavigator.currentRoute()` only; `crop/(O)24`, `crops`, `machine/(BC)12`, `animal/chicken`, `upgrade/building:coop`, `buildings`, `todo/new` push on the Today, Checklists and Explore tabs and land on their own destination pattern.
- [ ] Same test: search results `machine:(BC)12`, `animal:<an Animals.json id>`, `upgrade:building:coop` open `machine/(BC)12`, `animal/…`, `upgrade/building:coop` on the searched tab; Parsnip's item page → "Crops details" opens `crop/(O)24`; the Today route's `openCrops` and `openTodo("x")` callbacks (called directly: no planting or to-do exists yet) push `crops` and `todo/x` on the Today tab.
- [ ] `SearchRoutingTest`: `comingSoonFeature` is null for MACHINE, ANIMAL, UPGRADE; SHOP still Coming soon "Shops".
- [ ] `ShellActivityTest.today_villagerScheduleSectionAndInSeasonRowsOpenTheirRoutesOnTheTodayTab`: the In-season Crops step asserts the route `tab/Today/crops` and no screen text, so it passes with the placeholder and with ASV-420's screen.
- [ ] `ChecklistsNavGraphTest` and `ShellActivityTest` changed only in the cases above; `ShellHubsTest` (Goal Planner and Crop Planner still Coming soon) and every `shell_*` golden green and unchanged.
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Every S6 route is registered on every tab. | README decision 3; lesson "an every-tab page never pushes a tab-only route". |
| Moved Coming-soon cases use Goal Planner (S8) and Shops (S7). | A screen ticket must never break a routing test it does not own (ASV-300's rule). |

## Close-out

(Implementer fills.)
