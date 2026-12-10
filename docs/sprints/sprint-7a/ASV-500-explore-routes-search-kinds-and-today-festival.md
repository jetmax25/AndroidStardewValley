# ASV-500: Bind the Explore hub rows, every-tab Explore routes, the festival and shop search kinds, and Today's festival

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — |

**Parity row:** `docs/parity/MATRIX.md` → Map + pins, Ginger Island, Cave guide, Calendar + festivals, Shops, More (routing only; each row's screens are its own tickets)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:191-205` (the Explore hub: Map, Ginger Island, Cave Guide, Calendar, Shops in "Guides"; Pro, More in "App"), `:459-466` (`makeMapScreen`, with or without a focus), `:474-477` (`makeCaveGuideScreen`), `:519-522` (`makeGingerIslandScreen`), `:579-582` (`makeCalendarScreen`), `:668-674` (Today's `openFestival` pushes the festival detail on Today's stack), `:881-883` (`makeShopsScreen`), `:1203-1218` (`makeMoreScreen`), `:2161-2167` (a festival search result opens its detail; an id the table no longer holds falls back to the festival list), `:2211-2215` (a shop result opens its stock; an unknown id falls back to Shops). Tests: `Packages/AppShell/Tests/AppShellTests/RootTabBarTests.swift:262` `testEveryRowPushesItsOwnFeatureScreen` (the Explore half), `:311` `testPushedScreensCarryTheirRowTitle` (the Explore rows); `SearchTests.swift:690` `testABlacksmithSearchReturnsTheShopAndOpensItsStock`, `:706` `testAShopNoLongerInTheTableFallsBackToShops`, `:776` `testALuauSearchOpensTheFestivalsDetail`, `:807` `testAFestivalNoLongerInTheTablesFallsBackToTheFestivalList` (route halves only: the screens that draw there are ASV-508 and ASV-513/514, which port the rendered halves).

## Scope

The sprint-6a ASV-400 pattern for the Explore tab (`ui/farm/FarmNavGraph.kt`), so every sprint-7 screen ticket edits only its own route file.

- New `…/ui/explore/ExploreNavGraph.kt`:
  - `ExploreDependencies` (`guideData`, `farmStore`, `feedback`, `push`, `openItem`, `openVillager`, `listDisplayOptions`, `sprite`, `backStackEntry`), `rememberExploreDependencies(tab, navigator)`, `typealias ExploreDependenciesProvider`, as `FarmDependencies`.
  - `enum class ExploreHubRoute { Map, GingerIsland, CaveGuide, Calendar, Shops, Pro, More }` in `ShellHubs.explore` order; `route(tab)` null for **Pro** (Coming soon until S8, MATRIX "Paywall").
  - `exploreHubRowRoute(row)` (the Explore tab's route for row `row`, or null).
  - `NavGraphBuilder.exploreDestinations(tab, deps)`: calls each feature file's `…Destinations(tab, deps)` below; registered on **every** tab (DECISIONS A11, A18; sprint-6a README decision 3): Today pushes a festival, search pushes a festival or a shop on the searched tab, the villager and item pages push the map, the monster page pushes a cave floor, Perfection pushes Ginger Island.
  - `ExploreRoutes.searchRoute(entity, tab)`: FESTIVAL → `CalendarRoutes.festival(tab, id)` with the id parsed as `FestivalSearchProvider` writes it, or `CalendarRoutes.festivals(tab)` when it does not parse; SHOP → `ShopsRoutes.shop(tab, id)`, or `ShopsRoutes.shops(tab)`. (An id that parses but the table no longer holds is drawn as the list in place by ASV-508 / ASV-513, as ASV-471 did.)
  - `internal fun NavGraphBuilder.explorePlaceholder(pattern, row, arguments)`: Coming soon naming the hub row.
- New placeholder route files (each `object <X>Routes` with its builders and `NavGraphBuilder.<x>Destinations(tab, deps)`; each route a Coming soon placeholder until its screen ticket replaces it):
  - `…/ui/map/MapRoutes.kt`: `map(tab)` = `tab/<key>/map`; `mapFocus(tab, pinId, layer)` = `tab/<key>/map?pin={pin}&layer={layer}` (optional arguments, one destination).
  - `…/ui/island/IslandRoutes.kt`: `island(tab)` = `tab/<key>/island`.
  - `…/ui/caveguide/CaveGuideRoutes.kt`: `caveGuide(tab)` = `tab/<key>/caveGuide`; `floor(tab, area, floor)` = `tab/<key>/caveGuide/floor/{area}/{floor}`.
  - `…/ui/calendar/CalendarRoutes.kt`: `calendar(tab)`, `festival(tab, id)` = `tab/<key>/festival/{id}`, `festivals(tab)` = `tab/<key>/festivals`.
  - `…/ui/shops/ShopsRoutes.kt`: `shops(tab)`, `shop(tab, id)` = `tab/<key>/shop/{id}`.
  - `…/ui/more/MoreRoutes.kt`: `more(tab)` = `tab/<key>/more`.
- `…/ui/shell/StardewShell.kt`: one `exploreDestinations(tab, exploreDependencies)` call per tab graph, beside `farmDestinations` (about `:225`).
- `…/ui/shell/ShellHubs.kt`: `hubRowRoute` → `exploreHubRowRoute(row)` for Explore; the KDoc.
- `…/ui/search/SearchRouting.kt`: FESTIVAL and SHOP go through `ExploreRoutes.searchRoute`; `comingSoonFeature` returns null for both (the `when` stays exhaustive).
- `…/ui/today/TodayRoute.kt`: `openFestival = { id -> open { push(CalendarRoutes.festival(tab, id)) } }` (was Coming soon "Calendar", `:169`); `TodayRouteStrings.CALENDAR` removed if nothing else reads it.
- `…/ui/design/ListDisplayOptions.kt`: the KDoc id record gains sprint 7's ids (iOS `static let listID`): `calendar`, `calendar.festivals`, `shops`, `shops.stock`, `island.walnuts`, `island.parrotUnlocks`, `island.fieldOffice`, `island.journalScraps`, `caveGuide.floors`, `caveGuide.treasure`, `caveGuide.prep`, `caveGuide.qiTargets`, `caveGuide.volcano`, `caveGuide.forge`, `caveGuide.secretAreas` (the map saves none, iOS gate G4).
- Tests: new `test/…/ui/explore/SprintSevenRoutesTest.kt`; `test/…/ui/shell/ShellHubsTest.kt` (an Explore-routes case); `test/…/ui/search/SearchRoutingTest.kt` (FESTIVAL and SHOP move off Coming soon: about `:41`, `:49`, `:76-89`, `:126`).

## Out of scope

- Every screen (the feature tickets replace their placeholders). The cross-feature hooks that push these routes from existing screens: the villager and item pages' "Show on map" (ASV-524), the monster page's Mines rows (S7b-ASV-570), Perfection's Golden Walnuts route (S7b-ASV-589). The Pro row (S8).

**Files:** new `…/ui/explore/ExploreNavGraph.kt`, `…/ui/{map/MapRoutes,island/IslandRoutes,caveguide/CaveGuideRoutes,calendar/CalendarRoutes,shops/ShopsRoutes,more/MoreRoutes}.kt`; edit `…/ui/shell/StardewShell.kt`, `…/ui/shell/ShellHubs.kt`, `…/ui/search/SearchRouting.kt`, `…/ui/today/TodayRoute.kt`, `…/ui/design/ListDisplayOptions.kt` (KDoc); tests new `test/…/ui/explore/SprintSevenRoutesTest.kt`, edit `test/…/ui/shell/ShellHubsTest.kt`, `test/…/ui/search/SearchRoutingTest.kt`. About 450 lines.

## Acceptance criteria

- [x] `SprintSevenRoutesTest.everyExploreRowOpensItsRouteOnTheExploreTab`: rows 0–4 and 6 open `tab/Explore/map`, `…/island`, `…/caveGuide`, `…/calendar`, `…/shops`, `…/more` (`ShellNavigator.currentRoute()`). Each case asserts only the route and the hub row's title, as `SprintSixRoutesTest` does, never the placeholder's content, so each screen ticket replaces its placeholder without editing this test (LANES rule 14). **Pro** (row 5) still opens `tab/Explore/soon/5` and shows Coming soon naming "Pro" (ports the Explore half of `RootTabBarTests.swift:262` and `:311` by route and title). **Evidence:** passes (targeted run and the validate run below); killed by M1 (Map row → null) and M6 (Pro → More).
- [x] `SprintSevenRoutesTest.everyExploreRouteIsOnEveryTab`: for each `ShellTab`, `navigator.push` of each builder above (including `mapFocus`, `floor`, `festival`, `festivals`, `shop`) lands on that tab with that route. **Evidence:** passes, 11 builders × 5 tabs, plus Back and reselect; killed by M2 (Explore routes on the Explore graph only) and M7 (`map` registered without its optional `pin` / `layer`).
- [x] `SprintSevenRoutesTest.aFestivalResultOpensItsPageOnTheSearchedTab` (`SearchTests.swift:776`, route half) and `anUnparsableFestivalIdOpensTheFestivalList` (`:807`, route half); `aShopResultOpensItsStockOnTheSearchedTab` (`:690`) and `anUnparsableShopIdOpensShops` (`:706`), each on Explore and Villagers. **Evidence:** all four pass, using the shipped `FestivalSearchProvider` / `ShopsSearchProvider` entities (`festival:luau`, `shop:blacksmith`); killed by M2 (all four), M3 (unparsable festival → Calendar instead of the list) and M4 (shop id not parsed: both shop tests).
- [x] `SprintSevenRoutesTest.todaysFestivalOpensTheFestivalRouteOnToday` (`tab/Today/festival/<id>`, `AppShellCoordinator.swift:668-674`). **Evidence:** passes (`tab/Today/festival/egg-festival`); killed by M5 (`openFestival` back to Coming soon "Calendar") and M2.
- [x] `ShellHubsTest.exploreHub_rowsOpenTheirRoutes_andProStaysComingSoon`: asserts each row's `currentRoute()` and title only; Coming soon is asserted for **Pro** alone; `SearchRoutingTest` updated (FESTIVAL and SHOP no longer Coming soon; `comingSoonFeature` null for both). **Evidence:** passes, killed by M1 and M6. `SearchRoutingTest`: `expected` maps FESTIVAL → `tab/Checklists/festival/1`, SHOP → `tab/Checklists/shop/1`; the bundle test's shop case now asserts `ShopsRoutes.shop(tab, "1")` (renamed `…_andAShopOpensItsStock`); `theRoutedChecklistsKinds_haveNoComingSoon` lists FESTIVAL and SHOP; new `aFestivalAndAShop_openTheirPagesOnTheSearchedTab_andAnUnparsedIdOpensTheList` (every tab). 9/9 pass; M3/M4 fail three of them.
- [x] `ShellActivityTest` passes unchanged (its Explore case taps **Pro**, still Coming soon). **Evidence:** not edited; 21/21 in the validate run below.
- [x] `grep -n "exploreDestinations" …/ui/shell/StardewShell.kt` shows one call in the per-tab graph block. **Evidence:** `234:                    exploreDestinations(tab, exploreDependencies)` (beside `233: farmDestinations(tab, farmDependencies)`); the other two hits are the import (`:71`) and the KDoc (`:130`).
- [x] Validate command green (`.claude/sprint-config.json`). **Evidence:** exit 0, below.

## Decisions taken by agents

| Decision | Why |
|---|---|
| One routing ticket binds the whole Explore hub, creates every sprint-7 route file as a placeholder, and routes the FESTIVAL and SHOP search kinds and Today's festival. | The ASV-240 / ASV-300 / ASV-400 pattern: one writer for the shell, hubs and search routing; screen tickets edit only their own route file. |
| Every Explore route is on every tab. | Sprint-5 lesson (BACKLOG 9.1.1): Today, search, the villager page, the item page, the monster page and Perfection push these from other tabs; iOS pushes on the opener's stack (`:668-674`, `:2161-2215`, `:559-569`, `:2457-2462`, `:2618-2622`). |
| The map's focus is optional query arguments on the one `map` route. | iOS has one screen with an optional `MapFocus` (`:459-466`); two routes would be two destinations for one screen. |
| (Gate review) The routes tests assert the route and the row title, not "Coming soon". | LANES rule 14 gives each placeholder route file to its screen ticket and forbids them editing this ticket's tests; a content assertion would break as each screen lands. |
| (Gate review) Layer stays `ui` with no screenshot. | The change is Compose routing proven by Robolectric Compose tests (the `ui` gate's test half). Every placeholder it draws is replaced by a screen ticket that commits its own golden, so a golden here would be re-recorded by six tickets. Same as 6a's ASV-400. |
| Pro stays Coming soon. | MATRIX "Paywall + Pro benefits" is S8. |
| The saved list ids are written into the KDoc record here, before the screens. | Frozen iOS names, one writer (sprint-6a README decision 4). |
| After this ticket only ASV-547 (BACKLOG 13.1.7, 13.1.8) and then ASV-524 (the item page's `onShowOnMap` argument in `sharedTabDestinations`) edit `StardewShell.kt`, in that order. | The item page is registered by the shell (`StardewShell.kt:477-494`), not by a feature file; one argument there is narrower than moving the item page. |
| (Implementer) `mapFocus` takes the layer as its raw `String` (`focus.layer.raw`), not a type. | `MapLayer` is ASV-521's; ASV-524's ticket already calls `mapFocus(tab, focus.pinId, focus.layer.raw)`. |
| (Implementer) `CaveGuideRoutes.floor(tab, area, floor: Int)`, the `{floor}` argument an `IntType`. | S7b-ASV-570 pushes `floor(tab, "mines", floor)` with the monster row's Int floor and asserts `floor/mines/81`. |
| (Implementer) `ExploreRoutes.searchRoute` returns `String?` (null for any other kind), and `SearchRouting` calls it only for FESTIVAL and SHOP through `checkNotNull`. | Same shape as `ChecklistsRoutes.searchRoute`; the `when` in `comingSoonFeature` stays exhaustive. |
| (Implementer) `TodayRouteStrings` (with its one constant `CALENDAR`) removed. | Nothing else read it (`grep -rn TodayRouteStrings app/src` after the edit: no hits). |
| Ports about 120 iOS lines (coordinator lines above and the route halves of six tests). | Budget rule (about 500). |

## Close-out

**Commands** (worktree on `origin/master` `d0adb3ef`):

- Targeted: `./gradlew :app:testDebugUnitTest --tests '*.SprintSevenRoutesTest' --tests '*.ShellHubsTest' --tests '*.SearchRoutingTest' --tests '*.SprintSixRoutesTest' --tests '*.TodayViewModelTest'` → `BUILD SUCCESSFUL in 2m 1s`; SprintSevenRoutesTest 7/7, ShellHubsTest 12/12, SearchRoutingTest 9/9, SprintSixRoutesTest 6/6, TodayViewModelTest 41/41.
- Validate command: the full command from `.claude/sprint-config.json` (with this machine's `ANDROID_HOME`) → `BUILD SUCCESSFUL in 10m 37s` (3516 unit tests, 0 failures, 0 errors), `Reference data ok.`, `missing 0`, `guidedata check ok: 79 files match MANIFEST.json`, `v4 id map and seed databases up to date`; exit 0.

**Tests added:** `test/…/ui/explore/SprintSevenRoutesTest.kt` (7 cases); `ShellHubsTest.exploreHub_rowsOpenTheirRoutes_andProStaysComingSoon`; `SearchRoutingTest.aFestivalAndAShop_openTheirPagesOnTheSearchedTab_andAnUnparsedIdOpensTheList` (and three cases updated). No screenshot (Decisions: Layer `ui` with no golden, as ASV-400).

**Mutations** (each applied alone or in a group whose tests do not overlap, then reverted): M1 `ExploreHubRoute.Map.route` → null; M2 `exploreDestinations` only on the Explore graph; M3 an unparsable festival → `calendar`; M4 the shop id not parsed (`shop:blacksmith` kept whole); M5 Today's `openFestival` → Coming soon "Calendar"; M6 Pro → `more`; M7 `map` registered without its optional arguments. Every one failed at least one new test (boxes above).

**Notes for the screen tickets** (checked against the code of this PR):

- **Dependencies** (`ui/explore/ExploreNavGraph.kt`): `ExploreDependencies(guideData, farmStore, feedback: FeedbackComposer? = null, push: (String) -> Unit, openItem: (String) -> Unit, openVillager: (String) -> Unit, listDisplayOptions: ListDisplayOptionsStore, sprite: (String?) -> Int, backStackEntry: (String) -> ViewModelStoreOwner? = { null })`; built by `rememberExploreDependencies(tab, navigator)`; each route file's `…Destinations(tab, deps: ExploreDependenciesProvider)` gets one with `deps(tab)` inside a destination (the provider also starts the shell's farm-switch watch). `openItem` / `openVillager` are bound to the destination's tab.
- **Placeholders:** every route is `explorePlaceholder(pattern, ExploreHubRoute.<Row>, arguments)` (Coming soon naming the hub row) in its own route file; a screen ticket replaces its call with `composable(...)` in that file only. `explorePlaceholder` is `internal` to the module.
- **ASV-523 / ASV-524 (Map)** `ui/map/MapRoutes.kt`: `MapRoutes.map(tab)` = `tab/<key>/map`; `MapRoutes.mapFocus(tab, pinId: String, layer: String)` = `tab/<key>/map?pin=<enc>&layer=<enc>`; one destination, pattern `MapRoutes.mapPattern(tab)` (`map?pin={pin}&layer={layer}`, internal), arguments `MapRoutes.PIN` / `MapRoutes.LAYER`, both `StringType`, nullable, default null (read `entry.arguments?.getString(MapRoutes.PIN)`). Placeholder: `mapDestinations`.
- **ASV-506 / 507 / 508 / 509 (Calendar, festivals)** `ui/calendar/CalendarRoutes.kt`: `calendar(tab)` = `tab/<key>/calendar`; `festival(tab, id)` = `tab/<key>/festival/<enc id>` (pattern `festivalPattern(tab)`, argument `CalendarRoutes.ID`, `StringType`); `festivals(tab)` = `tab/<key>/festivals`. Three placeholders in `calendarDestinations`. Today's festival row pushes `festival(ShellTab.Today, id)` (`ui/today/TodayRoute.kt` `openFestival`); a festival search result pushes `festival(tab, id)` or `festivals(tab)` (`ExploreRoutes.searchRoute`). ASV-508 draws the list in place on `festival/{id}` for an id the table lacks (LANES rule 16).
- **ASV-513 / 514 (Shops)** `ui/shops/ShopsRoutes.kt`: `shops(tab)` = `tab/<key>/shops`; `shop(tab, id)` = `tab/<key>/shop/<enc id>` (pattern `shopPattern(tab)`, argument `ShopsRoutes.ID`, `StringType`). Two placeholders in `shopsDestinations`. A shop search result pushes `shop(tab, id)` or `shops(tab)`. ASV-514's optional `?time=` goes on `shopPattern` in this file; the routes test pushes `shop(tab, "blacksmith")` with no query, so a nullable query argument keeps it green.
- **ASV-518 (More)** `ui/more/MoreRoutes.kt`: `more(tab)` = `tab/<key>/more`; one placeholder in `moreDestinations`.
- **ASV-547** `ui/shell/StardewShell.kt`: this PR adds `val exploreDependencies: ExploreDependenciesProvider` beside `farmDependencies` (`:175-176`) and `exploreDestinations(tab, exploreDependencies)` at `:234`, after `farmDestinations` and before `sharedTabDestinations`.
- **S7b-ASV-569 / 570 (Cave Guide)** `ui/caveguide/CaveGuideRoutes.kt`: `caveGuide(tab)` = `tab/<key>/caveGuide`; `floor(tab, area: String, floor: Int)` = `tab/<key>/caveGuide/floor/<enc area>/<floor>` (pattern `floorPattern(tab)`, arguments `CaveGuideRoutes.AREA` `StringType`, `CaveGuideRoutes.FLOOR` `IntType`). Two placeholders in `caveGuideDestinations`. New sub-routes `caveGuide/<name>` do not clash with `caveGuide/floor/{area}/{floor}`.
- **S7b-ASV-586 (Ginger Island)** `ui/island/IslandRoutes.kt`: `island(tab)` = `tab/<key>/island`; one placeholder in `islandDestinations`. Its nested graph must use a sibling route (e.g. `tab/<key>/islandGroup`), never `island` itself.
- **Routes test** (`SprintSevenRoutesTest`) asserts `currentRoute()` and the hub row's title only; the one Coming soon it reads is Pro's. A screen ticket's own route test belongs in its own test file.

**Left:** nothing in Scope. Size: 15 files, 775 insertions / 32 deletions against `origin/master` (KDoc and tests make up most of it; the estimate was about 450).
