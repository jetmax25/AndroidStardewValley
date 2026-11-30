# ASV-200: Add the Checklists tab's navigation graph and route its hub rows, item domains and search results

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | — (S2 ASV-131, ASV-143 and S3 ASV-167 are merged) |

**Parity row:** `docs/parity/MATRIX.md` → Checklists (S4–S5) rows (routing seam for all of them)
**iOS reference (at `034ccf35`):** `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift`: Checklists hub rows `217-242`; `makeCommunityCenterScreen` `~1228-1233`, `communityCenterDeps` `1241-1262`, `cookingDeps` `1094-1106`, Fishing `1108`, Museum `1112-1125`; `openSearchResult` `.bundle` / `.museum` `2137-2160`; `makeBundleScreen` `2236-2244`; `makeMuseumRecordScreen` `2246-2254`; `domainDetail(for:on:)` `2380-2400`; `fishingDeps` `2524-2540`.

**Hotspot:** the **only** Sprint 4 ticket that edits `ui/shell/StardewShell.kt` and `ui/shell/ShellHubs.kt`, and the only part-A ticket that edits `ui/search/SearchRouting.kt` (that file and `SearchRoutingTest.kt` are shared with S3 ASV-173 and S4 ASV-240: LANES "Files both sprints edit"). Claim them in `file-claims.md` at dispatch (PROCESS "Parallelism"). Part B's Checklists tickets (ASV-240+) need no shell edit after this one: they edit `ui/checklists/ChecklistsNavGraph.kt` only (LANES "Shared with part B").

## Scope

Same pattern as S3 ASV-167 (`ui/villagers/VillagersNavGraph.kt`). Paths shorten `app/src/main/java/com/pickledgames/stardewvalleyguide/` to `…/`.

- `…/ui/checklists/ChecklistsNavGraph.kt` (new):
  - `ChecklistsDependencies` (`FarmStore`, `GuideData`, `ListDisplayOptionsStore`, `sprite: (iosName) -> Int`, `openItem(id)` bound to the opener's tab, `push(route)`), built by `rememberChecklistsDependencies(tab, navigator)` inside a destination, as `rememberVillagersDependencies`.
  - `checklistsHubRowRoute(row)`: every one of the 14 Checklists rows (`ShellHubs.checklists`, iOS order) gets a route `tab/Checklists/<slug>`, slugs in row order `communityCenter`, `museum`, `quests`, `secretNotes`, `raccoon`, `fishing`, `cooking`, `monsters`, `crafting`, `books`, `perfection`, `skills`, `achievements`, `equipment` (pinned by `ChecklistsNavGraphTest`; part B's ASV-240 uses the same five); `checklistsTabDestinations(...)` registers them. The four rows of this plan call their feature's route function (below); the other ten render `ComingSoonScreen(row.title)` until part B binds them.
  - `checklistDestinations(tab, ...)`, called for **every** tab: the four features' every-tab functions `communityCenterDestinations(tab, deps)`, `museumDestinations(tab, deps)`, `fishingDestinations(tab, deps)`, `cookingDestinations(tab, deps)` (one per route file below; ASV-217 adds `tab/<key>/fishing` inside `fishingDestinations`) with the detail routes, each registered once per graph, and a placeholder `tab/<key>/fishPonds` (Coming soon "Fish Ponds") so the Farm hub row below has a destination; ASV-240 moves that route into `ui/extras/FishPondsRoutes.kt` and ASV-261 puts the screen on it.
  - `ChecklistsRoutes.domainRoute(tab, title, itemId)`: the item screen's "<Domain> details" button (iOS `domainDetail`, `2380-2400`): `Fishing` → `fish/{itemId}` (a `Fish.json` id equals its item id), `Cooking` → `dish/{itemId}` (a `Recipes.json` id equals its item id), `Museum` → `museum/{itemId}` (the museum detail resolves an item id to the first `Museum.json` row whose name maps to it, iOS `2397`); any other title → null (Coming soon, as today).
  - `ChecklistsRoutes.searchRoute(entity, tab)`: `BUNDLE` → `bundle/{title}` (iOS opens by name, `2150-2152`); `MUSEUM` with no item id → `museum/{rowId}` from the entity id `museum:<rowId>` (`2153-2154`); null for every other kind (part B fills its own kinds here).
- Feature route stubs (new; each later ticket edits only its own feature's file, so the four features can build in parallel): `…/ui/checklists/communitycenter/CommunityCenterRoutes.kt` (`tab/Checklists/communityCenter`, `tab/Checklists/communityCenter/shopping`, `tab/<key>/bundle/{name}`), `…/ui/checklists/museum/MuseumRoutes.kt` (`tab/Checklists/museum`, `tab/<key>/museum/{id}`), `…/ui/checklists/fishing/FishingRoutes.kt` (`tab/Checklists/fishing`, `tab/<key>/fish/{id}`), `…/ui/checklists/cooking/CookingRoutes.kt` (`tab/Checklists/cooking`, `tab/<key>/dish/{id}`). Each renders `ComingSoonScreen` naming its feature until its screen ticket lands. Arguments `Uri.encode`d.
- `…/ui/shell/ShellHubs.kt`: `ShellTab.hubRowRoute` sends Checklists rows to `checklistsHubRowRoute`, and the Farm hub's "Fish Ponds" row (row 7, iOS `AppShellCoordinator.swift:264`) to `tab/Farm/fishPonds` (orchestrator ruling: ASV-200 is the only S4 ticket that edits `ShellHubs.kt`).
- `…/ui/shell/StardewShell.kt`: the Checklists graph calls `checklistsTabDestinations`; every graph calls `checklistDestinations`; `sharedTabDestinations`' `onOpenDomain` tries `ChecklistsRoutes.domainRoute` first, else Coming soon; `ShellNavigator.push(route)` (one generic push, so no later ticket edits the shell).
- `…/ui/search/SearchRouting.kt`: a `SearchDestination.Route(route)` case; `destination` asks `ChecklistsRoutes.searchRoute` before the Coming soon fallback.

Files: new `…/ui/checklists/ChecklistsNavGraph.kt`, `…/ui/checklists/communitycenter/CommunityCenterRoutes.kt`, `…/ui/checklists/museum/MuseumRoutes.kt`, `…/ui/checklists/fishing/FishingRoutes.kt`, `…/ui/checklists/cooking/CookingRoutes.kt`; `…/ui/shell/StardewShell.kt`, `…/ui/shell/ShellHubs.kt`, `…/ui/search/SearchRouting.kt`; tests new `app/src/test/…/ui/checklists/ChecklistsNavGraphTest.kt`, updated `app/src/test/…/ui/search/SearchRoutingTest.kt`, `app/src/test/…/ui/itemdetail/ItemDetailScreenTest.kt`, `app/src/testDebug/…/ui/shell/ShellActivityTest.kt`.

## Out of scope

- Any real screen (ASV-211…220). Part B's rows beyond Coming soon. The co-op player chip iOS wraps these screens in (`coopScoped`, S6). The iPad "beside" routing (`routeDetail`, S9).

## Acceptance criteria

- [x] `ChecklistsNavGraphTest` (Robolectric): each of the 14 Checklists hub rows opens its route `tab/Checklists/<slug>` (asserted with `ShellNavigator.currentRoute()`, the back-stack route with its arguments filled in, **never** the screen's text, so a screen ticket that replaces a stub never edits this test); back returns to the hub.
- [x] Same test: `bundle/Spring Crops Bundle`, `museum/lostbook:1`, `fish/(O)128`, `dish/(O)194` opened from Today and Explore are the top route of that tab (`tab/Today/bundle/Spring Crops Bundle`, …); names with spaces, apostrophes and parentheses round-trip (`Chef's Bundle`, `(O)128`).
- [x] Same test: the Farm hub's "Fish Ponds" row opens `tab/Farm/fishPonds`; back returns to the Farm hub.
- [x] Item detail of Pufferfish `(O)128` → "Fishing details" opens `tab/<key>/fish/(O)128`; Fried Egg `(O)194` → `dish/(O)194`; an item whose domain is Crops still opens Coming soon (ids checked against `Fish.json`, `Recipes.json`, `Crops.json`).
- [x] `SearchRoutingTest`: a `bundle:spring-crops-bundle` result routes to `bundle/Spring Crops Bundle`; `museum:lostbook:1` (no item id) to `museum/lostbook:1`; a monster result still to Coming soon "Monsters".
- [x] `ShellHubsTest`, `ShellScreenshotTest` and every `shell_*` golden unchanged and green. `SearchRoutingTest` (BUNDLE, MUSEUM rows of the kind table) updated only where the routing changes; every other case unchanged. The two existing cases that pinned Coming soon for these routes assert the **route only** (no Coming soon or screen text, so ASV-212 and ASV-218 never touch them) and are renamed to say so:
  - `ShellActivityTest.kt:441-452` `aResultWithoutItsScreenOpensComingSoonNamingItsHubRow_onTheSearchedTab` → `aBundleResult_opensItsBundleRoute_onTheSearchedTab`: search `cc`, tap the first bundle (the shortest title first, `SearchEngine.kt:57-81`, so "Dye Bundle"), assert `tab/Checklists/bundle/Dye Bundle`; the `comingSoon("Community Center")` line goes.
  - `ItemDetailScreenTest.kt:300-321` `aStatusRow_togglesItsCheckOff_andTheDomainButton_opensComingSoonNamingIt` → `aStatusRow_togglesItsCheckOff_andTheDomainButton_opensItsDomainRoute`: after "Fishing details", wait for the back-stack route (not the Coming soon text) and assert `tab/Explore/fish/{id}` with `id` = `(O)128`.
- [x] Validate command green (`docs/parity/PROCESS.md`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| One Checklists graph for all 14 rows, with a route file per feature. | Keeps the shell to one Sprint 4 edit (as ASV-167 did for Villagers) and lets the four features build in parallel without sharing a file. |
| `ShellNavigator.push(route)` rather than one method per destination. | Any further method would be another shell edit; route builders live in the feature files. |
| The museum detail route accepts a `Museum.json` row id or an item id. | The item screen's button knows only the item id; the two id forms never collide (`artifact:`/`mineral:`/`lostbook:` vs `(O)`). |
| Implementer: `SearchRouting.destination(entity, tab = ShellTab.Checklists)` gained a tab parameter with a default. | A `Route` names its tab; the default keeps every existing `SearchRoutingTest` call unchanged, and `open` always passes the searched tab. |
| Implementer: `ChecklistsRoutes.domainRoute` accepts the domain name (`Fishing`) or the button title (`Fishing details`). | `ItemDetailScreen.onOpenDomain` hands over the button title; matching both keeps the screen untouched. |
| Implementer: each feature file has a Checklists-tab function (`communityCenterTabDestinations(deps)`, …) beside its every-tab function. | The hub row route (and the shopping list) live in the feature's own file, so a screen ticket edits only that file. |
| Implementer: `SearchRoutingTest` now runs under Robolectric. | Routes are built with `Uri.encode` (ticket Scope), which a plain JVM test cannot call. |
| Implementer: the Fish Ponds row index is `ShellHubs.FARM_FISH_PONDS_ROW = 7`, pinned by a title assertion in `ChecklistsNavGraphTest`. | Avoids matching on the row's English title in routing code. |

## Close-out

- New `ui/checklists/ChecklistsNavGraph.kt` (dependencies, 14 hub routes, every-tab detail routes, `fishPonds` placeholder, `ChecklistsRoutes.domainRoute` / `searchRoute`) and four feature route stubs (`communitycenter/`, `museum/`, `fishing/`, `cooking/`), each rendering Coming soon.
- Shell: `ShellNavigator.push(route)`; Checklists graph calls `checklistsTabDestinations`, every graph `checklistDestinations`; the item screen's domain button tries `ChecklistsRoutes.domainRoute` first. `ShellTab.hubRowRoute` routes Checklists rows and Farm's Fish Ponds row.
- Search: `SearchDestination.Route`; BUNDLE and MUSEUM (no item id) route through `ChecklistsRoutes.searchRoute`.
- Tests: new `ChecklistsNavGraphTest` (8 cases); `SearchRoutingTest` BUNDLE/MUSEUM rows + one new case; the two renamed cases in `ItemDetailScreenTest` and `ShellActivityTest` assert the route only. Validate command green (see PR).
- Follow-up for ASV-217: adding `tab/<key>/fishing` inside `fishingDestinations` collides with the Checklists hub row `tab/Checklists/fishing` on the Checklists graph (Navigation keeps the last registration); that ticket needs a distinct route or to skip the Checklists tab.
