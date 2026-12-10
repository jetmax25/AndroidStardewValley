# ASV-500: Bind the Explore hub rows, every-tab Explore routes, the festival and shop search kinds, and Today's festival

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | — |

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

- [ ] `SprintSevenRoutesTest.everyExploreRowOpensItsRouteOnTheExploreTab`: rows 0–4 and 6 open `tab/Explore/map`, `…/island`, `…/caveGuide`, `…/calendar`, `…/shops`, `…/more` (`ShellNavigator.currentRoute()`). Each case asserts only the route and the hub row's title, as `SprintSixRoutesTest` does, never the placeholder's content, so each screen ticket replaces its placeholder without editing this test (LANES rule 14). **Pro** (row 5) still opens `tab/Explore/soon/5` and shows Coming soon naming "Pro" (ports the Explore half of `RootTabBarTests.swift:262` and `:311` by route and title).
- [ ] `SprintSevenRoutesTest.everyExploreRouteIsOnEveryTab`: for each `ShellTab`, `navigator.push` of each builder above (including `mapFocus`, `floor`, `festival`, `festivals`, `shop`) lands on that tab with that route.
- [ ] `SprintSevenRoutesTest.aFestivalResultOpensItsPageOnTheSearchedTab` (`SearchTests.swift:776`, route half) and `anUnparsableFestivalIdOpensTheFestivalList` (`:807`, route half); `aShopResultOpensItsStockOnTheSearchedTab` (`:690`) and `anUnparsableShopIdOpensShops` (`:706`), each on Explore and Villagers.
- [ ] `SprintSevenRoutesTest.todaysFestivalOpensTheFestivalRouteOnToday` (`tab/Today/festival/<id>`, `AppShellCoordinator.swift:668-674`).
- [ ] `ShellHubsTest.exploreHub_rowsOpenTheirRoutes_andProStaysComingSoon`: asserts each row's `currentRoute()` and title only; Coming soon is asserted for **Pro** alone; `SearchRoutingTest` updated (FESTIVAL and SHOP no longer Coming soon; `comingSoonFeature` null for both).
- [ ] `ShellActivityTest` passes unchanged (its Explore case taps **Pro**, still Coming soon).
- [ ] `grep -n "exploreDestinations" …/ui/shell/StardewShell.kt` shows one call in the per-tab graph block.
- [ ] Validate command green (`.claude/sprint-config.json`).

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
| Ports about 120 iOS lines (coordinator lines above and the route halves of six tests). | Budget rule (about 500). |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
