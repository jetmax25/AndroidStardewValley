# ASV-524: Add "Show on map" to the villager page and to forage items' pages (BACKLOG 5.11)

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-500 (`MapRoutes.mapFocus`, the item route in `ui/shell/StardewShell.kt` `sharedTabDestinations`), ASV-522 (`map/MapPlaces.kt`: `villagerMapFocus`, `forageMapFocus`, `VILLAGER_MAP_LINK_TITLE`), ASV-523 (`ui/map/MapRoutes.kt`: the focused Map drawn), ASV-540 (`ui/itemdetail/ItemDetailScreen.kt`: its route overload at `:62-74`, edited by both), ASV-531 (`test/…/ui/itemdetail/ItemDetailScreenTest.kt`, edited by both), ASV-547 (`ui/shell/StardewShell.kt`, edited by both) |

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

- [x] `VillagerDetailScreenTest.showOnMapIsShownOnlyWithALinkAndNamesItsTime` (iOS `testShowOnMapIsShownOnlyWithALinkAndNamesItsTime`): a hook returning "Show on map (9:00 AM)" is asked for `["Abigail"]`; `villager_show_on_map` reads and is spoken "Show on map (9:00 AM)", is at least 44 dp tall, and its top is below the Events button's bottom; one tap calls `open` once; a null hook or a null link draws no `villager_show_on_map`. *Evidence: the test; mutations M1, M2, M3.*
- [x] `ItemDetailScreenTest.showOnMapAppearsOnlyWithALinkAndRunsIt` (iOS `testShowOnMapAppearsOnlyWithALinkAndRunsIt`): with no focus, no "Show on map"; with one, "Show on map" shows and one tap calls `onShowOnMap` once with that focus. *Evidence: the test; mutation M4.*
- [x] `ItemDetailScreenTest.showOnMapSitsAsIOSDoes`: with a domain button, "Show on map" is on its own line above "Add to to-do" and the domain button; with none, it shares "Add to to-do"'s line. *Evidence: the test; mutation M5.*
- [x] `ShowOnMapWiringTest.aVillagerLinkOpensTheMapFocused` (the screen half of iOS `testShowOnMapIsOfferedOnlyOnTheMapAndOpensItFocused`): over the fixture tables (ASV-522), on the Villagers tab, Sandy's and Pierre's pages draw no `villager_show_on_map` (review round 1: Pierre, in the villagers table with no fixture schedule, replaces "Nobody", who has no page at all); Abigail's draws it, and a tap lands on `tab/Villagers/map?pin=location:trailer&layer=villagers`, the bar "Map", the Villagers pill selected. *Evidence: the test (plus `aVillagerLinkPushesOnFarmAndToday`); mutations M1, M3, M7.*
- [x] `ShowOnMapWiringTest.aForageItemOpensTheMapFocused` (the screen half of iOS `testForageItemsWithAPinOpenTheMap`): on a summer farm, Parsnip `(O)24`'s page has no "Show on map"; Grape `(O)398`'s has it, and a tap lands on `tab/Explore/map?pin=forage:backwoods:grape&layer=forage` with the Forage pill selected. *Evidence: the test (plus `aForageItemPushesOnFarmAndToday`); mutations M4, M6, M8.*
- [x] `VillagersNavGraphTest.dependencies_comeFromTheShell_withItemsOnTheOpenersTab_andTheMapLink`: `deps.showOnMap` is non-null on every tab. *Evidence: the test; mutation M7.*
- [x] Goldens `villagers_detail_show_on_map_light.png` (Abigail with the row) and `itemdetail_show_on_map_light.png` (Grape, no domain button: "Show on map" beside "Add to to-do") committed, exact on Linux. *Evidence: `ShowOnMapScreenshotTest` recorded both and they were looked at; `villagers_detail_show_on_map_light` is Abigail with the row under Schedule and Events; `itemdetail_show_on_map_light` is Grape as the app draws it, **with** "Crops details", so "Show on map" is alone above "Add to to-do" + "Crops details" (not beside "Add to to-do": see Decisions; the beside layout is checked by `showOnMapSitsAsIOSDoes`, no golden); CI's `verifyRoborazziDebug` on Linux compares both exactly.*
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 170 iOS lines: `VillagersFeature.swift:94-95, 135-146`, `VillagerDetailViewController.swift:109-117`, `ItemDetailFeature.swift:47-48`, `ItemDetailViewModel.swift:255-263`, `ItemDetailView.swift:149-180`, `AppShellCoordinator.swift:2456-2462, 2616-2622`, `VillagersFeatureTests.swift:180-200`, `ItemDetailViewModelTests.swift:319-328`, `MapWiringTests.swift:91-136` (screen halves). | Budget. |
| The hook keeps a nullable outer type. | `PerfectionRoutes.kt` passes `showOnMap = null`; keeping that legal means the Perfection / Island lane's file is not touched (LANES rule 1). |
| The villager hook is `suspend` and is asked with the villager's table **id** (`row.id`), not the name (review round 1). | iOS fidelity: iOS passes the `Villager` and `villagerMapFocus` reads its id. In practice the two are the same string: `GuideData`'s merged view sets a pack villager's id to its name (`GuideData.kt:220-222`, iOS `GDVillager.id` is the name), so "Pack Fixture"'s row id is `Pack Fixture`, not `test:Pack Fixture`. The mutation `hook(row.name)` is therefore equivalent and no test can kill it; the delta review's pack-fixture test was tried and dropped (it failed on `row.id == "Pack Fixture"`). The focus reads the farm and tables, so it suspends. |
| One argument in `StardewShell.kt`'s item route (plus its `MapRoutes` import). | The item page is drawn by `sharedTabDestinations` in `StardewShell.kt`, which the ASV-500 contract closes to feature tickets; the Map lane owns the cross-feature "Show on map" hooks. The edit is one named argument after ASV-500 lands (ordered by `Depends on`); recorded in the planning report for the orchestrator, who may instead have ASV-500 add `onShowOnMap` to that call. |

| `itemdetail_show_on_map_light` shows Grape with its "Crops details" domain button, so "Show on map" is alone on its own line above "Add to to-do" + "Crops details", not beside "Add to to-do" as the criterion's parenthesis says. | Grape `(O)398` is in `Crops.json`, so `ItemDomain` gives it the Crops domain button (iOS's `ItemDomain` reads the same tables); the golden draws what the app draws. The other placement (beside "Add to to-do") is pinned by `ItemDetailScreenTest.showOnMapSitsAsIOSDoes` (mutation M5). |
| Out-of-ticket edit: `ui/crops/CropsRoutes.kt` (`FruitItemScreen`, 1 argument + import) passes `onShowOnMap` too. | iOS gives "Show on map" to every item screen (`makeItemScreen`); ASV-540's fruit item page is a second route-level `ItemDetailScreen` caller. Moot today: no fruit id is in `MapPins.json`. |
| Out-of-ticket edit: `itemdetail/ItemDetailStrings.kt` gains `SHOW_ON_MAP = "Show on map"`. | The Scope names `ItemDetailStrings.SHOW_ON_MAP`, which did not exist. |
| The item page reads its focus in the route overload into a per-entry `ForageFocusHolder` (`ItemDetailScreen.kt`, its `viewModelScope`, keyed `<page key>/mapFocus`; DECISIONS A22), once per current farm id, and passes it to the view-model overload as `mapFocus`, rather than in `ItemDetailViewModel`. | `ItemDetailViewModel.kt` is not in the ticket's Files. Review round 1: a composition-held read (`produceState`) was re-run each time the page came back from the Map, so a season change was picked up on return, unlike iOS (read once in `makeItemScreen`); the holder keeps it per entry and farm id. Pinned by `ShowOnMapWiringTest.theItemFocusIsReadOncePerFarmId` (mutations R2, R3, and, after the delta review, A, B, D). The holder calls nothing into the UI, so A22's `DisposableEffect` rule has nothing to set: both open handlers are plain click lambdas in composition. |
| The villager link is asked once per (villager id, farm read, farm id) per visit, on the page's `rememberVillagersProgressKey`; nothing is drawn until the farm is read. | A13; the hook reads the current farm. Pinned by `VillagerDetailScreenTest.showOnMapIsAskedOncePerFarmId` (mutation R1). |
| `ForageFocusHolder` is fetched with `viewModel(key = "<page key>/mapFocus")` on each recomposition, from the page's own back-stack entry's store. | Navigation hands each destination its entry as `LocalViewModelStoreOwner`, so the holder lives and dies with that entry; the A14 risk (reading a destroyed entry from another screen's composition) does not arise, because the page never reaches for another entry. |
| Follow-up, not done here: the villager link is still read in the page's composition, so it is asked again on each visit (coming back from the Map or another tab), unlike the item page's per-entry holder. | Not a behaviour iOS tests; the answer is the same unless the farm changed between visits; a follow-up can move it into a per-entry holder like `ForageFocusHolder`. |
| `ItemDetailTags.SHOW_ON_MAP = "item_show_on_map"` added for tests. | iOS gives the item button no identifier; a tag keeps the tests off the words. |
| `VillagerDetailScreenTest`'s null-link and null-hook halves compose the page again (`remount`) after changing the hook. | A new visit is how the app meets a different hook; it keeps the test off a recomposition detail of the test host. |
| Extra tests beyond the boxes: `ShowOnMapWiringTest.aVillagerLinkPushesOnFarmAndToday`, `aForageItemPushesOnFarmAndToday`. | Sprint-6a LANES rule 5 (every-tab pushes on Farm and Today) and the orchestrator's carry note; mutation M8. |

## Close-out

**Changes**
- `ui/villagers/VillagersNavGraph.kt`: `VillagersDependencies.showOnMap` is `(suspend (villagerId: String) -> VillagerMapLink?)?` (`:82`, KDoc `:54-58`); new `class VillagerMapLink(title, open)` (`:104-109`); `rememberVillagersDependencies` wires it on every tab (`:163-172`): `MapPlaces(…).villagerMapFocus(villagerId)` → `VillagerMapLink(VILLAGER_MAP_LINK_TITLE) { navigator.push(MapRoutes.mapFocus(tab, focus.pinId, focus.layer.raw)) }`. `PerfectionRoutes.kt` unchanged (`showOnMap = null`).
- `ui/villagers/VillagerDetailScreen.kt`: the link read (`:224-231`); the full-width `StardewButton` row `villager_show_on_map` under `villager.links` (`:297-310`); `VillagerDetailMetric.SHOW_ON_MAP_TAG` (`:461`).
- `ui/itemdetail/ItemDetailScreen.kt`: route overload takes `onShowOnMap: ((MapFocus) -> Unit)? = null` (`:86`), reads `rememberForageMapFocus` (`:99`; the function and its `ForageFocusHolder` `:118-139`); view-model overload takes `mapFocus` + `onShowOnMap` (`:142-143`); `ItemDetailContent` takes `onShowOnMap: (() -> Unit)?` (`:193`) and lays it out as iOS (`:219-238`); `PairedWithTodo` takes any partner (`:244-276`); `ItemDetailTags.SHOW_ON_MAP`.
- `ui/shell/StardewShell.kt`: the item route passes `onShowOnMap` (one argument) + `MapRoutes` import.
- Out of ticket (Decisions): `ui/crops/CropsRoutes.kt` `FruitItemScreen` passes `onShowOnMap`; `itemdetail/ItemDetailStrings.kt` `SHOW_ON_MAP`.

**Tests added**
- Review round 1: `VillagerDetailScreenTest.showOnMapIsAskedOncePerFarmId` (a day change asks nothing, a farm switch asks again); `ShowOnMapWiringTest.theItemFocusIsReadOncePerFarmId` (Common Mushroom `(O)404`: a season change to spring on the same farm still pushes `forage:backwoods:common-mushroom`, a switch to a spring farm pushes `forage:secret-woods:common-mushroom`). Delta review: it now also checks that coming back from the Map keeps the page's pin, that a new page reads again, and that a farm switch (spring → summer) on the shown page reads again.
- `VillagerDetailScreenTest.showOnMapIsShownOnlyWithALinkAndNamesItsTime`.
- `ItemDetailScreenTest.showOnMapAppearsOnlyWithALinkAndRunsIt`, `showOnMapSitsAsIOSDoes`.
- `VillagersNavGraphTest.dependencies_comeFromTheShell_withItemsOnTheOpenersTab_andTheMapLink` (renamed from `…_andNoMapYet`, every tab).
- New `map/ShowOnMapWiringTest`: `aVillagerLinkOpensTheMapFocused`, `aForageItemOpensTheMapFocused`, `aVillagerLinkPushesOnFarmAndToday`, `aForageItemPushesOnFarmAndToday`.
- New `ui/map/ShowOnMapScreenshotTest`: goldens `villagers_detail_show_on_map_light.png`, `itemdetail_show_on_map_light.png` (recorded with `recordRoborazziDebug` and looked at).

**Mutations** (applied in three builds, each mutation on code no other mutation of its build touches, run against the four classes above, then restored from a copy)
- M1 the hook asked with `row.name.lowercase()`: `showOnMapIsShownOnly…` fails `expected:<[Abigail]> but was:<[abigail]>`; `aVillagerLinkOpensTheMapFocused` times out waiting for Abigail's link.
- M2 the row drawn above Schedule / Events: `showOnMapIsShownOnly…` fails "the row is under the Events button".
- M3 the row's tap does nothing: `showOnMapIsShownOnly…` fails `expected:<1> but was:<0>`; `aVillagerLinkOpensTheMapFocused` times out waiting for the Map.
- M4 the item button drawn with no focus: `showOnMapAppearsOnly…` fails "Did not expect any node … item_show_on_map"; `aForageItemOpensTheMapFocused` fails "Parsnip has no forage pin expected:<0> but was:<1>".
- M5 with a domain button, "Show on map" put beside "Add to to-do": `showOnMapSitsAsIOSDoes` fails "the to-do and domain buttons share a line expected:<1023.0> but was:<1094.0>".
- M6 the shell pushes the unfocused Map: `aForageItemOpensTheMapFocused` and `…PushesOnFarmAndToday` fail `expected:<tab/Explore/map[?pin=forage:backwoods:grape&layer=forage]> but was:<tab/Explore/map[]>`.
- M7 `showOnMap = null` in `rememberVillagersDependencies`: `dependencies_…_andTheMapLink` fails (`assertNotNull`); both villager wiring cases time out waiting for the link.
- M8 the item route pushes on `ShellTab.Explore` always: `aForageItemPushesOnFarmAndToday` fails `expected:<tab/[Farm]/map?pin=…> but was:<tab/[Explore]/map?pin=…>`.

Round-1 and delta-review mutations, proposed by the reviewers and run by the implementer:
- R1 (review round 1) `key?.farmId` dropped from the villager link's keys: `showOnMapIsAskedOncePerFarmId` fails (not asked again after the farm switch).
- R2 (round 1) the item focus read once with no farm collection: `theItemFocusIsReadOncePerFarmId` fails at the farm switch, `expected:<…[back]woods…> but was:<…[secret-]woods…>` (re-run on the delta test).
- R3 (round 1) the item focus keyed on the whole farm: `theItemFocusIsReadOncePerFarmId` fails at the first tap after the season change, `expected:<…[back]woods…> but was:<…[secret-]woods…>` (re-run on the delta test).
- A (delta) the pre-round-1 `produceState` read: fails "coming back from the Map keeps the focus", `[back]woods` expected, `[secret-]woods` got.
- B (delta) the holder owned by the activity (`viewModelStoreOwner = ComponentActivity`): fails "a new page reads again", `[secret-]woods` expected, `[back]woods` got.
- D (delta) `SharingStarted.WhileSubscribed()`: fails "coming back from the Map keeps the focus", `[back]woods` expected, `[secret-]woods` got.

**Commands**
- `assembleDebug lintDebug performanceTest`: BUILD SUCCESSFUL in 1m 55s.
- `testDebugUnitTest verifyRoborazziDebug`: BUILD SUCCESSFUL in 8m 32s (3853 tests, 0 failures).
- `check_reference_data.py` "Reference data ok.", `check_item_images.py` "missing 0", `sync_ios_content.py --check` "guidedata check ok: 79 files match MANIFEST.json", `build_v4_id_map.py --check` "v4 id map and seed databases up to date".

**Notes for ASV-534** (also edits `map/MapPlaces.kt`)
- This ticket does not edit `MapPlaces.kt`; it calls `villagerMapFocus(villagerId)` with the villager's table id (`row.id`) and `forageMapFocus(itemId)`, and reads `VILLAGER_MAP_LINK_TITLE`. Keep those signatures, or update the two callers (`VillagersNavGraph.kt:163-172`, `ItemDetailScreen.kt` `ForageFocusHolder`).
- `ShowOnMapWiringTest` relies on the fixture tables `test/resources/map/Schedules.fixture.json` and `MapPins.wiring.fixture.json`, and on Grape's first summer pin being `forage:backwoods:grape` in the bundled pins.
