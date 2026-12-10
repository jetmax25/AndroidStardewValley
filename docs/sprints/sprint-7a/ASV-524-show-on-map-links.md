# ASV-524: Add "Show on map" to the villager page and to forage items' pages (BACKLOG 5.11)

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-500 (`MapRoutes.mapFocus`, the item route in `ui/shell/StardewShell.kt` `sharedTabDestinations`), ASV-522 (`map/MapPlaces.kt`: `villagerMapFocus`, `forageMapFocus`, `VILLAGER_MAP_LINK_TITLE`), ASV-523 (`ui/map/MapRoutes.kt`: the focused Map drawn), ASV-540 (`ui/itemdetail/ItemDetailScreen.kt`: its route overload at `:62-74`, edited by both), ASV-531 (`test/…/ui/itemdetail/ItemDetailScreenTest.kt`, edited by both), ASV-547 (`ui/shell/StardewShell.kt`, edited by both) |

**Parity row:** `docs/parity/MATRIX.md` → Map + pins (+ "Show on map" on the villager detail …; BACKLOG 5.11, `docs/sprints/BACKLOG.md:71`)
**iOS reference (at `034ccf35`):**
- `Packages/VillagersFeature/Sources/VillagersFeature/VillagersFeature.swift:94-95` (`showOnMap: (Villager) -> VillagerMapLink?`: nil hides the row), `:135-146` (`VillagerMapLink`: the host's title naming the time, and `open`).
- `Packages/VillagersFeature/Sources/VillagersFeature/VillagerDetailViewController.swift:109-117` (its own row under the Schedule and Events buttons, the link's title as its words and its spoken label, id `villager_show_on_map`).
- `Packages/ItemDetailFeature/Sources/ItemDetailFeature/ItemDetailFeature.swift:47-48` (`showOnMap: (() -> Void)?`: nil hides the button), `ItemDetailViewModel.swift:255-263` ("Show on map"), `ItemDetailView.swift:149-180` (with a domain button, "Show on map" is alone on a line above the "Add to to-do" + domain pair; with none, it pairs with "Add to to-do").
- `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:2456-2462` (the item page: `forageMapFocus(itemID:)` → push the focused Map), `:2616-2622` (the villager page: `villagerMapFocus(villagerID:)` → "Show on map (9:00 AM)" → push the focused Map).
- Tests ported: `Packages/VillagersFeature/Tests/VillagersFeatureTests/VillagersFeatureTests.swift:180` `testShowOnMapIsShownOnlyWithALinkAndNamesItsTime`; `Packages/ItemDetailFeature/Tests/ItemDetailFeatureTests/ItemDetailViewModelTests.swift:319` `testShowOnMapAppearsOnlyWithALinkAndRunsIt`; the screen halves of `Packages/AppShell/Tests/AppShellTests/MapWiringTests.swift:91` `testShowOnMapIsOfferedOnlyOnTheMapAndOpensItFocused` and `:111` `testForageItemsWithAPinOpenTheMap`.

## Scope

- **Villager page (BACKLOG 5.11).**
  - `…/ui/villagers/VillagersNavGraph.kt` (edit): `VillagersDependencies.showOnMap` (line 78) becomes `(suspend (villagerName: String) -> VillagerMapLink?)?` with `class VillagerMapLink(val title: String, val open: () -> Unit)`; the outer type stays nullable with default null, so `ui/perfection/PerfectionRoutes.kt:112` (`showOnMap = null`) compiles unchanged and is not edited. `rememberVillagersDependencies` (line 139; `showOnMap = null` at line 149) wires it on every tab: `MapPlaces(environment.guideData, environment.farmStore, ChecklistPlayer(environment.coop)).villagerMapFocus(name)` → `VillagerMapLink(VILLAGER_MAP_LINK_TITLE) { navigator.push(MapRoutes.mapFocus(tab, focus.pinId, focus.layer.raw)) }`, or null. The KDoc at lines 54-56 ("null until Sprint 7's Map") is updated.
  - `…/ui/villagers/VillagerDetailScreen.kt` (edit): under the Schedule / Events links (`item(key = "villager.links")`, about line 275), its own full-width `StardewButton` row with the link's title, tagged `villager_show_on_map`, drawn only when the hook returns a link (asked once per villager and farm id, A13; nothing drawn while it loads).
- **Item page.**
  - `…/ui/itemdetail/ItemDetailScreen.kt` (edit): the shell overload (lines 62-74) takes `onShowOnMap: ((MapFocus) -> Unit)? = null` and reads `MapPlaces(…).forageMapFocus(itemId)` once per item and farm id; with a focus, the inner screen draws "Show on map" (`ItemDetailStrings.SHOW_ON_MAP`) laid out as iOS: with a domain button, alone on its own line above `PairedWithTodo`; with none, in the domain button's place inside `PairedWithTodo` (about line 164). The KDoc's "Android has no 'Show on map'" (line 176) is replaced by the rule.
  - `…/ui/shell/StardewShell.kt` (edit, **one argument**, see Decisions): the item route in `sharedTabDestinations` (line 483) passes `onShowOnMap = { focus -> navigator.push(MapRoutes.mapFocus(tab, focus.pinId, focus.layer.raw)) }`.
- Tests: `test/…/ui/villagers/VillagersNavGraphTest.kt` (edit: `dependencies_comeFromTheShell_withItemsOnTheOpenersTab_andNoMapYet`, line 425, whose `assertNull(deps.showOnMap)` at line 439 becomes a non-null hook, renamed `…_andTheMapLink`), `test/…/ui/villagers/VillagerDetailScreenTest.kt` (edit), `test/…/ui/itemdetail/ItemDetailScreenTest.kt` (edit), new `test/…/map/ShowOnMapWiringTest.kt`, new `test/…/ui/map/ShowOnMapScreenshotTest.kt`.

## Out of scope

- "Show on map" from Perfection's villager grid (`PerfectionRoutes.kt` keeps `showOnMap = null` for its grid; the Perfection lane owns that file). The split-shell map (S9).

**Files:** edit `…/ui/villagers/VillagersNavGraph.kt`, `…/ui/villagers/VillagerDetailScreen.kt`, `…/ui/itemdetail/ItemDetailScreen.kt`, `…/ui/shell/StardewShell.kt` (one argument); tests edit `test/…/ui/villagers/VillagersNavGraphTest.kt`, `test/…/ui/villagers/VillagerDetailScreenTest.kt`, `test/…/ui/itemdetail/ItemDetailScreenTest.kt`, new `test/…/map/ShowOnMapWiringTest.kt`, new `test/…/ui/map/ShowOnMapScreenshotTest.kt` (the two goldens; the existing `VillagerDetailScreenshotTest.kt` is ASV-546's); goldens `villagers_detail_show_on_map_light.png`, `itemdetail_show_on_map_light.png`. About 380 lines (main about 120, tests about 260).

## Acceptance criteria

- [ ] `VillagerDetailScreenTest.showOnMapIsShownOnlyWithALinkAndNamesItsTime` (iOS `testShowOnMapIsShownOnlyWithALinkAndNamesItsTime`): a hook returning "Show on map (9:00 AM)" is asked for `["Abigail"]`; `villager_show_on_map` reads and is spoken "Show on map (9:00 AM)", is at least 44 dp tall, and its top is below the Events button's bottom; one tap calls `open` once; a null hook or a null link draws no `villager_show_on_map`.
- [ ] `ItemDetailScreenTest.showOnMapAppearsOnlyWithALinkAndRunsIt` (iOS `testShowOnMapAppearsOnlyWithALinkAndRunsIt`): with no focus, no "Show on map"; with one, "Show on map" shows and one tap calls `onShowOnMap` once with that focus.
- [ ] `ItemDetailScreenTest.showOnMapSitsAsIOSDoes`: with a domain button, "Show on map" is on its own line above "Add to to-do" and the domain button; with none, it shares "Add to to-do"'s line.
- [ ] `ShowOnMapWiringTest.aVillagerLinkOpensTheMapFocused` (the screen half of iOS `testShowOnMapIsOfferedOnlyOnTheMapAndOpensItFocused`): over the fixture tables (ASV-522), on the Villagers tab, Sandy's and Nobody's pages draw no `villager_show_on_map`; Abigail's draws it, and a tap lands on `tab/Villagers/map?pin=location:trailer&layer=villagers`, the bar "Map", the Villagers pill selected.
- [ ] `ShowOnMapWiringTest.aForageItemOpensTheMapFocused` (the screen half of iOS `testForageItemsWithAPinOpenTheMap`): on a summer farm, Parsnip `(O)24`'s page has no "Show on map"; Grape `(O)398`'s has it, and a tap lands on `tab/Explore/map?pin=forage:backwoods:grape&layer=forage` with the Forage pill selected.
- [ ] `VillagersNavGraphTest.dependencies_comeFromTheShell_withItemsOnTheOpenersTab_andTheMapLink`: `deps.showOnMap` is non-null on every tab.
- [ ] Goldens `villagers_detail_show_on_map_light.png` (Abigail with the row) and `itemdetail_show_on_map_light.png` (Grape, no domain button: "Show on map" beside "Add to to-do") committed, exact on Linux.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 170 iOS lines: `VillagersFeature.swift:94-95, 135-146`, `VillagerDetailViewController.swift:109-117`, `ItemDetailFeature.swift:47-48`, `ItemDetailViewModel.swift:255-263`, `ItemDetailView.swift:149-180`, `AppShellCoordinator.swift:2456-2462, 2616-2622`, `VillagersFeatureTests.swift:180-200`, `ItemDetailViewModelTests.swift:319-328`, `MapWiringTests.swift:91-136` (screen halves). | Budget. |
| The hook keeps a nullable outer type. | `PerfectionRoutes.kt` passes `showOnMap = null`; keeping that legal means the Perfection / Island lane's file is not touched (LANES rule 1). |
| The villager hook is `suspend` and keyed by name. | Android's villager routes and `showOnMap` already carry the villager's name (`ShellNavigator.openVillager(tab, name)`), which is the villagers table id; the focus reads the farm and tables, so it suspends. |
| One argument in `StardewShell.kt`'s item route. | The item page is drawn by `sharedTabDestinations` in `StardewShell.kt`, which the ASV-500 contract closes to feature tickets; the Map lane owns the cross-feature "Show on map" hooks. The edit is one named argument after ASV-500 lands (ordered by `Depends on`); recorded in the planning report for the orchestrator, who may instead have ASV-500 add `onShowOnMap` to that call. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
