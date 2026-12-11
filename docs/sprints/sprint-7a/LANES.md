# Sprint 7a lanes

Routing (ASV-500), Calendar (501–509), Shops (510–514), More (515–519), Map (520–524) and the backlog tickets (530–549, plus ASV-550, added mid-sprint). A ticket starts only when every `Depends on` is merged; two tickets that edit one file never run at once (PROCESS "Parallelism"). Up to **5** implementers at once across sprints 7a and 7b.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; tests `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`; goldens under `app/src/test/screenshots/`. iOS citations are `StardewValleyGuide` at `034ccf35`.

## Rules every sprint-7 ticket follows

Every rule in [sprint 6a's LANES "Rules every sprint-6 ticket follows"](../sprint-6a/LANES.md) binds sprints 7a and 7b (one owner per file per stage; locks with failing two-thread tests on real threads, never `RoomTestDb.io`, deciding from a fresh read; one source per farm id; exact Linux goldens; every-tab routes; header-only loading; the Report button only on iOS `ReportableScreen`s; A19; cite by content; iOS bytes for persisted text; tests never read the iOS repo; the one farm-row write path), with rule 12 as superseded there: **models read `coop.viewedPlayer(farmId)` and writes look up `CoopPlayers.viewedPlayerId(farmId)` at write time, through `ChecklistPlayer` (DECISIONS A20)**. Added for sprint 7:

14. **A screen's own route file is its lane's.** After ASV-500 no ticket edits `ui/explore/ExploreNavGraph.kt`, `ui/shell/ShellHubs.kt`, `ui/search/SearchRouting.kt`, `ui/design/ListDisplayOptions.kt` or `test/…/ui/explore/SprintSevenRoutesTest.kt`; a feature's extra routes live in its own `ui/<feature>/<Feature>Routes.kt`, edited by its screen tickets in the chain below.
15. **Co-op chrome comes from the domains** (`CoopScreen.chrome`, README decision 4): a root asks `rememberCoopChrome(CoopScreen.X)`; pushed pages draw none (iOS mounts on roots only).
16. **An unknown id draws the list in place** on its page route (festival, shop), as ASV-471 did, so a search result for an id the tables no longer hold lands on the list (iOS `AppShellCoordinator.swift:2161-2215`).
17. **No check-off hook until S8.** Where iOS counts a check-off through its wrapper (ads, review prompt, sound), a test asserts the completion flag written; where iOS writes an edit past the wrapper, a test asserts the value written. Each such write carries a one-line comment naming which it is, so S8 wires the hook without re-reading iOS.

## Tickets

| Ticket | Title | Layer | Depends on |
|---|---|---|---|
| ASV-500 | Bind the Explore hub rows, every-tab Explore routes, the festival and shop search kinds, and Today's festival | ui | — |
| ASV-501 | Add the Calendar's to-do kind, kind filters and words to the engine (BACKLOG 5.8) | logic | — |
| ASV-502 | Port the festival words, the next occurrence and the Festivals list model | logic | ASV-501 |
| ASV-503 | Port the festival detail model, its "Bring this" checks and the prize shop model | logic | ASV-502 |
| ASV-504 | Port the Calendar model: the grid, paging, Upcoming, the kind filters and the Festivals row | logic | ASV-501, ASV-502 |
| ASV-505 | Port the Calendar's day sheet and its to-do marks | logic | ASV-504 |
| ASV-506 | Build the Calendar screen: grid, paging, Upcoming, the Festivals row and the Shared badge | ui | ASV-505, ASV-500 |
| ASV-507 | Draw the Calendar's day sheet: its rows, one card of facts and Done | ui | ASV-506, ASV-500 |
| ASV-508 | Build the Festivals list and the festival page with its "Bring this" checklist | ui | ASV-507, ASV-503, ASV-500 |
| ASV-509 | Draw the festival page's prize shop: "I have N", its stepper and the marked rows | ui | ASV-508, ASV-503, ASV-500 |
| ASV-510 | Type the Shops table and port "Open now?": the clock, the statuses and the hours rules | logic | ASV-502 |
| ASV-511 | Port the shops catalog, a shop's stock model and the Center reads Shops needs | logic | ASV-510 |
| ASV-512 | Port the Shops list model, the time picker and the Traveling Cart alert | logic | ASV-511 |
| ASV-513 | Build the Shops list with its day, time picker and cart alert, and the cart's items page | ui | ASV-512, ASV-500 |
| ASV-514 | Build a shop's page: its facts card and its stock | ui | ASV-513, ASV-511, ASV-500 |
| ASV-515 | Save the sound and font choices under iOS's keys and apply the font live | logic | ASV-544 |
| ASV-516 | Port the More screen's sections, rows and actions as a model | logic | — |
| ASV-517 | Send the feedback address once and draw "Email Not Available" as iOS does (BACKLOG 8.3.1, 8.3.2) | ui | — |
| ASV-518 | Build the More screen: contact, sound, text and About with the pack attributions | ui | ASV-500, ASV-515, ASV-516 |
| ASV-519 | Add More's Privacy section behind a consent hook that S8's UMP fills | ui | ASV-516, ASV-518 |
| ASV-520 | Type the MapPins table: its image, location and forage pins, and the places off the map | data | — |
| ASV-521 | Port the map's pin builder, its geometry and its layer and time state | logic | ASV-520 |
| ASV-522 | Place villagers on the map from their schedules and find the pin "Show on map" opens | logic | ASV-520, ASV-521 |
| ASV-523 | Build the Map screen: the zoomable map, its pins, and the Layers and Time pills | ui | ASV-500, ASV-521, ASV-522 |
| ASV-524 | Add "Show on map" to the villager page and to forage items' pages (BACKLOG 5.11) | ui | ASV-500, ASV-522, ASV-523, ASV-540, ASV-531, ASV-547 |
| ASV-525 | Fail a test that leaves a process-wide lock held: the teardown lock check, with a declared allow-list (BACKLOG 13.8.2) | infra | ASV-531, ASV-530, ASV-536, ASV-545 |
| ASV-530 | Fix the known CI flakes: Farms list, Equipment, Fish ponds, Community Center, Machines and the search timing test (BACKLOG 13.8.1, 14.8.1, 13.8.4) | infra | — |
| ASV-531 | Make a hung test fail fast: a per-test watchdog, Gradle task timeouts, bounded co-op test waits and one test-shell helper (BACKLOG 13.8.3, 14.8.2, 13.8.6, 13.8.7) | infra | — |
| ASV-532 | Port iOS's host-record rules, tell the old screens about new and deleted farms, and use one season name (BACKLOG 13.1.6, 13.1.1, 13.1.5) | logic | — |
| ASV-533 | Decide the spouse-only heart event from the write player, and put the friendship writes under a process-wide lock (BACKLOG 13.3.1, 13.3.2, 12.1 part) | logic | — |
| ASV-534 | Make the villager write player required, with a read-only form for readers (BACKLOG 13.3.4) | logic | ASV-533, ASV-525, ASV-535, ASV-536, ASV-546, ASV-549, ASV-505, ASV-522, ASV-524, ASV-523 |
| ASV-535 | Move the Quests, Secret Notes, Raccoon and Fish Ponds write locks onto process-wide maps, and drop the Books lock (BACKLOG 12.1, 14.3.4) | logic | ASV-525 |
| ASV-536 | Perfection follow-ups: the Villagers grid's farm line, one stardrop status rule, dead code, and the Perfection tests (BACKLOG 13.3.3, 13.4.4, 14.3.5, 13.4.3 part) | logic | — |
| ASV-537 | Co-op source follow-ups: one root model per player, writes that never wait on a cancelled source, failure rows instead of crashes (BACKLOG 13.4.1, 13.4.2, 13.4.3, 13.4.7) | logic | — |
| ASV-538 | Checklist page follow-ups: the quest page's "Add to to-do" never throws, the to-do link leaves the item page's ViewModel, and two routing KDocs (BACKLOG 13.4.5, 13.4.6) | logic | — |
| ASV-539 | Harvest calculator: two quick taps step twice, the switches flip the current value, and the route tests run off the Farm tab (BACKLOG 13.5.1, 13.5.5, 14.3.3 in part) | logic | — |
| ASV-540 | Crops parity: a fruit tree row opens the fruit's item page with the tree as its "Crops details", and the table rules iOS's loader applies (BACKLOG 13.5.3, 13.5.4) | logic | ASV-538 |
| ASV-541 | My plantings drops the swipe iOS lacks, the long-press menu and the removable row move into the design system, and the editors keep their scroll on rotation (BACKLOG 13.5.2, 14.2.2) | logic | — |
| ASV-542 | One iOS JSON writer for the roster and plantings, and the to-do list pairs each farm's to-dos with that farm's day (BACKLOG 13.1.9, 13.6.1) | logic | — |
| ASV-543 | Go back once per visit from the farm editor's Cancel and Import from Save's Cancel and Done, and drop the primary farm row's dead long-press (BACKLOG 13.1.3, 14.2.1) | logic | — |
| ASV-544 | Content-pack follow-ups: a slow pack apply never drops the first frame's farm line, one ordered applier, Today loads once on a pack change, the initials avatar under intrinsic measurement, and three stale comments (BACKLOG 13.2.1, 13.2.2, 13.2.3, 13.9.2, 13.9.3) | logic | — |
| ASV-545 | Animals and buildings follow-ups: stale KDocs, the A12 caller list, the upgrade planner's screen rules and the animals screen checks (BACKLOG 14.3.2, 14.3.3, 14.3.5, 14.3.6, 14.3.8, 14.9.1) | logic | — |
| ASV-546 | Drop the golden thresholds that predate exact sprite scaling, pin the pre-scaled draw's colour filter, and fix the design kit's empty-list and sprite notes (BACKLOG 13.8.5, 13.7.2, 13.7.1, 13.7.3) | ui | — |
| ASV-547 | Key the shell's switch pop on the farm's own viewed player, read routes back right when a value holds `&`, and pin a write after the shell is rebuilt (BACKLOG 13.1.7, 13.1.8, 14.8.3) | logic | ASV-500 |
| ASV-548 | Bound a picked save's size and items, bound Expat's large-token re-parse, and share the 10 MB generator (BACKLOG 14.1.1, 14.1.2, 14.1.10) | logic | — |
| ASV-549 | Read save numbers and whitespace as Swift does, pin the unpinned import rules, and close the import's two write races (BACKLOG 14.1.7, 14.1.8, 14.1.9, 14.1.13, 14.1.14, 14.1.3, 14.1.4) | logic | ASV-532, ASV-548 |
| ASV-550 | Fix the FarmRepositoryRefreshTest ConcurrentModificationException flake (added mid-sprint) | logic | — |

Lanes: R = ASV-500; CAL = 501–509; SH = 510–514; MO = 515–519; MP = 520–524; backlog lanes T (test infrastructure: 530, 531, 525, 550), CO (co-op and villagers: 532, 533, 534, 535), CK (Checklists: 536, 537, 538), FM (Farm: 539, 540, 541, 542, 543, 545), SHL (shell and packs: 544, 546, 547), SI (save import: 548, 549).

## Dependency graph

```
R:   500 ─► 506, 507, 508, 509, 513, 514, 518, 523, 524, 547 ; S7b: 569–579 (cave routes), 586, 589
CAL: 501 ─► 502 ─► 503 ; 501 + 502 ─► 504 ─► 505 ─► 506 ─► 507 ─► 508 (+503) ─► 509
SH:  502 ─► 510 ─► 511 ─► 512 ─► 513 ─► 514 (+511)
MO:  544 ─► 515 ; 516 ; 500 + 515 + 516 ─► 518 ─► 519 ; 517 (alone)
MP:  520 ─► 521 ─► 522 ─► 523 ─► 524 ◄─ 538 ─► 540 ; 531 ; 547 ◄─ 500
T:   531 + 530 + 536 + 545 ─► 525
CO:  525 ─► 535 ─► 534 ◄─ 533, 536, 546, 549, 505, 522, 524 ; 532 + 548 ─► 549 ; 534 ─► S7b: 590
start alone: 530, 531, 532, 533, 536, 537, 538, 539, 541, 542, 543, 544, 545, 546, 548 ; 501, 516, 517, 520 ; 500
```

**Critical path:** the Calendar lane, 501 → 502 → 504 → 505 → 506 → 507 → 508 → 509 (eight in a row), with Shops hanging off 502 (510 → 514, five). The Map lane is five long but 524 also waits on 538 → 540, 531 and 500 → 547. **Start set** (5 slots): 500, 501, 530, 520, 516; then 531, 532, 533, 536, 537 (7b's ASV-570 and 589 wait on 534, 536, 537), then 538, 544, 547 as slots free; 517, 539, 541, 542, 543, 545, 546, 548 fill idle slots; 525 follows 530, 531, 536 and 545; 534 goes last in its lane (it waits on nine tickets, the Map lane's 522 and 524 among them).

## Lanes (no two lanes edit one file)

| Lane | Order | Files it owns |
|---|---|---|
| R routing | 500 | new `ui/explore/ExploreNavGraph.kt`, the placeholder route files `ui/map/MapRoutes.kt`, `ui/island/IslandRoutes.kt`, `ui/caveguide/CaveGuideRoutes.kt`, `ui/calendar/CalendarRoutes.kt`, `ui/shops/ShopsRoutes.kt`, `ui/more/MoreRoutes.kt` (each then its lane's); `ui/shell/StardewShell.kt` (one call per tab graph), `ui/shell/ShellHubs.kt`, `ui/search/SearchRouting.kt`, `ui/today/TodayRoute.kt` (`openFestival`), `ui/design/ListDisplayOptions.kt` (KDoc id record); tests new `test/…/ui/explore/SprintSevenRoutesTest.kt`, `ShellHubsTest.kt`, `SearchRoutingTest.kt` |
| CAL calendar | 501 → 502 → 503; 504 → 505 → 506 → 507 → 508 → 509 | `calendar/**` (501: `CalendarEntry.kt`, `CalendarEngine.kt`, new filters and words, `guidedata/Rows.kt` `FestivalRow.endTime` KDoc only (BACKLOG 5.8), `CalendarEngineTest`; 502: new `FestivalTables.kt`, festival words and list model; 503: festival detail and prize shop models; 504: `CalendarModel.kt`, `CalendarTestBed.kt`; 505: `CalendarModel.kt`, `CalendarEntry.kt`, new `CalendarTodos.kt`, `today/FarmTodayDataSource.kt` (one `when` branch, before ASV-534)), `ui/calendar/**` (`CalendarRoutes.kt` 506 → 508), `calendar_*`, `festival*_*` goldens |
| SH shops | 510 → 511 → 512 → 513 → 514 | new `shops/**` (510 tables and hours; 511 catalog, stock model, Center reads over `CommunityCenterRooms` read-only; 512 list model, time picker, cart alert), `ui/shops/**` (`ShopsRoutes.kt` 513 → 514, which add `cartItems` and an optional `?time=` on `shop/{id}`), `shops_*`, `shop_*` goldens |
| MO more | 515, 516 → 518 → 519; 517 | 515: new `settings/AppSettings.kt`, `app/src/debug/…/ui/shell/ShellActivity.kt` (the `ShellTheme` wrapper, after ASV-544); 516: new `more/**`; 517: `feedback/FeedbackComposer.kt`, its test and dialog; 518 → 519: `ui/more/**` (`MoreRoutes.kt`, `MoreScreen.kt`), `more_*` goldens |
| MP map | 520 → 521 → 522 → 523 → 524 | new `map/**` (520 MapPins rows; 521 pin builder, geometry, state; 522 places and focus), `ui/map/**` (`MapRoutes.kt` 523 → 524), `map_*` goldens; 524: `ui/villagers/VillagersNavGraph.kt`, `ui/villagers/VillagerDetailScreen.kt`, `ui/itemdetail/ItemDetailScreen.kt` (after ASV-540), `ui/shell/StardewShell.kt` (one argument, after ASV-547), `VillagersNavGraphTest`, `VillagerDetailScreenTest`, `ItemDetailScreenTest` (after ASV-531), new `ShowOnMapScreenshotTest`. ASV-534 (CO lane) later edits `map/MapPlaces.kt` and `VillagerDetailScreenTest` (after 524) |
| Backlog | per the graph | each ticket's Files line; the shared ones are in the hotspots below |

## Single-writer hotspots

| File | Edited by | Edit |
|---|---|---|
| `ui/shell/StardewShell.kt` | **ASV-500** → ASV-547 → ASV-524 | 500: `exploreDestinations` per tab; 547: the switch pop on the farm's own viewed player, the route read-back (BACKLOG 13.1.7, 13.1.8); 524: the item page's `onShowOnMap` |
| `ui/shell/ShellHubs.kt`, `ui/search/SearchRouting.kt`, `ui/design/ListDisplayOptions.kt`, `ui/explore/ExploreNavGraph.kt` | **ASV-500 only** | |
| `ui/today/TodayRoute.kt` | **ASV-500 only** | `openFestival` |
| `today/FarmTodayDataSource.kt` | ASV-505 → ASV-534 | 505: `CalendarEntry.Todo` branch; 534: the read-only villager form |
| `app/src/debug/…/ui/shell/ShellActivity.kt` | ASV-544 → ASV-515 | 544: the pack applier out of the start bound; 515: the font theme wrapper |
| `itemdetail/ItemDetailViewModel.kt`, `ui/itemdetail/ItemDetailScreen.kt` | ASV-538 → ASV-540 → ASV-524 | 538: the to-do link out of the ViewModel; 540: the fruit-tree "Crops details"; 524: "Show on map" |
| `ui/villagers/VillagersNavGraph.kt` | ASV-524 only | `showOnMap` (`ui/perfection/PerfectionRoutes.kt:112` keeps `showOnMap = null`: Perfection's grid pushes no map, as before) |
| `perfection/PerfectionCalculator.kt`, `ui/perfection/PerfectionScreen.kt`, `PerfectionScreenTest` | ASV-536 → S7b-ASV-589 | follow-ups, then Golden Walnuts |
| `perfection/PerfectionTrackers.kt` | ASV-534 → S7b-ASV-589 | 534: the read-only villager form; 589: KDoc (ASV-536 edits only `PerfectionTrackersTest`, before 534) |
| `ui/perfection/PerfectionRoutes.kt` | ASV-536 only | BACKLOG 13.3.3, 13.4.4 |
| `monsters/MonstersSource.kt`, `ui/monsters/MonstersRoutes.kt`, `ui/monsters/MonstersRootScreen.kt` | ASV-537 → S7b-ASV-570 | 537: holders and writes; 570: the Mines rows open a floor |
| `farm/FarmStore.kt`, `farm/CoopPlayers.kt` | ASV-532 → ASV-549 | host-record rules; the import's two races |
| `saveimport/SaveProgressCollector.kt` | ASV-548 → ASV-549 | |
| `test/…/testing/RoomTestDb.kt`, `test/…/testing/RoomTestDbTest.kt` | ASV-531 → ASV-525 → ASV-535 → ASV-534 → S7b-ASV-590 | 531: the watchdog (creates the test class); 525: the teardown lock check and its allow-list; then each ticket's locks and held-lock cases |
| `test/…/ui/villagers/VillagerDetailScreenTest.kt` | ASV-524 → ASV-534 | 524: the "Show on map" row; 534: one call site to the read-only form |
| `map/MapPlaces.kt` | ASV-522 → ASV-534 | 522: new; 534: the read-only villager form |
| `docs/sprints/BACKLOG.md` (section 15) | ASV-531 → ASV-525 → S7b-ASV-590 | 531: a row per watchdog failure; 525: a row per allow-list entry; 590: a row per entry it adds (only tests of 7b tickets already merged, named in its PR) |
| `app/build.gradle` | ASV-531 only | the Gradle `Test.timeout` |
| `docs/parity/PROCESS.md` | ASV-530 only (the "Known CI flakes" rows it fixes) | |
| `docs/parity/DECISIONS.md` | ASV-545 only (A12's caller list, BACKLOG 14.9.1) | |
| `guidedata/Rows.kt` | ASV-501 only (the `FestivalRow.endTime` KDoc) | new tables are typed in their feature packages |
| `farm/ProgressScope.kt`, `ui/shell/CoopScreens.kt` | **none** except ASV-532 (one line in `CoopScreens.kt`) | every S7 domain is already classified and every S7 `CoopScreen` exists |
| `AndroidManifest.xml`, `StardewDatabase.kt`, `gradle/libs.versions.toml` | **none** | every S7 domain is a `tracker_progress` row; settings are `PREFS` keys |

## Persisted names (identical to iOS; never change)

| Where | Entity id / key | Slot / format | Scope | iOS source | Ticket |
|---|---|---|---|---|---|
| `festivalBring` | `<festivalId>.<year>.<purpose>` (`luau.1.luauSoup`; purposes `eggHunt`, `luauSoup`, `grangeDisplay`, `other`) | completed | shared | `Packages/CalendarFeature/Sources/CalendarFeature/FestivalViewModels.swift:9-14, 198-200`; `Packages/FarmStorage/Sources/FarmStorage/ProgressScope.swift:91` | 503 |
| `SharedPreferences` `PREFS` | `muted` | Boolean; absent = false | device | `StardewValleyGuide/StardewValleyGuide/PropertyManager.swift:63-70` | 515 |
| `SharedPreferences` `PREFS` | `fontStyle` | String `pixel` / `system`; absent or unknown = pixel | device | `PropertyManager.swift:52-61` | 515 |
| list `calendar` | extras `filter.<kind>` | `off` when hidden, absent when shown (kinds incl. `todo`) | device | `CalendarFilters.swift:11-47`, `CalendarViewModel.swift:69` | 501, 504 |
| list `calendar.festivals` | extra `hidePast` | `on` / absent | device | `FestivalViewModels.swift:34-39` | 502 |
| list `shops`, `shops.stock` | sort; `shops.stock` also `relevantNow` | `ListDisplayOptions` JSON | device | `ShopsViewModels.swift:24, 123` | 511, 512 |

The Map, the Shops time picker and the prize shop's "I have N" save nothing, as iOS (gate G4). Backlog tickets add no persisted name (ASV-542 keeps the stored bytes identical).
