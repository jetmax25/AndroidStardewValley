# ASV-522: Place villagers on the map from their schedules and find the pin "Show on map" opens

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-520 (`map/MapTables.kt`), ASV-521 (`map/MapState.kt`: `MapInputs`, `MapFocus`, `MapTime`; `map/MapPinBuilder.kt`: `MapVillager`, `MapLayer`) |

**Parity row:** `docs/parity/MATRIX.md` → Map + pins (+ "Show on map" on the villager detail …; BACKLOG 5.11)
**iOS reference (at `034ccf35`):**
- `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:2647-2658` (`scheduleProgress`: hearts from the stored friendship, nil while none is stored; heart events seen by their decimal id), `:2669-2673` (`scheduleResolver`: one resolver over every schedule), `:2675-2681` (`mapVillagerLocation`: the farm's date read once, the location id of the entry in force), `:2683-2689` (`scheduleEntry(on:)`), `:2691-2702` (`scheduleVariant(on:)`: the Schedule screen's defaults for the farm, dry, with `married` for the farm's spouse), `:2704-2716` (`mapDeps`: the pins, the farm's season, the villagers that have a schedule, their places, item names, `ScheduleTime.display`), `:2718-2719` (`villagerMapLinkTitle` "Show on map (9:00 AM)"), `:2721-2729` (`villagerMapFocus`: the villager's location pin at 9:00 AM on the farm's date; nil with no entry then, off the map, or no pin), `:2731-2737` (`forageMapFocus`: the item's forage pins by id, the first that spawns in the farm's season, else the first; nil with none).
- Tests ported: `Packages/AppShell/Tests/AppShellTests/MapWiringTests.swift:53` `testThePinsComeFromTheTypedLoader`, `:69` `testVillagerPlacesComeFromTheScheduleResolverOnTheFarmsDate`; and the focus halves of `:91` `testShowOnMapIsOfferedOnlyOnTheMapAndOpensItFocused` and `:111` `testForageItemsWithAPinOpenTheMap` (their screen halves: ASV-524).

## Scope

- `…/map/MapPlaces.kt` (new): `class MapPlaces(guideData: GuideData, farmStore: FarmStore, player: ChecklistPlayer)`, read on the current farm:
  - `suspend fun inputs(): MapInputs?` (null with no farm): the pins (`MapTables`, ASV-520), the farm's season (`FarmDate.of(farm.context).season`), the villagers of `guideData.villagers()` that have a schedule (`guideData.schedules()` ids, `guidedata/GuideData.kt:127`; villagers from `guideData.villagers()`, `:108`), in the villagers table's order, and `villagerLocation(id, time)`; `itemName` from `guideData.itemGraph().item(id)?.name` (`guidedata/ItemGraph.kt:83`); `timeTitle = ScheduleTime::display` (`villagers/schedule/ScheduleTime.kt:11`).
  - `villagerLocation` is built once per call, for the farm's date (iOS reads the date once: "the map is opened for one date"): a `ScheduleResolver` (`villagers/schedule/ScheduleResolver.kt:43-46`) over the schedules, with hearts from `FriendshipProgress.storedHearts` (`villagers/FriendshipProgress.kt:72`) for every villager a condition names, heart events seen from `HeartEventProgress.seenIds` (`villagers/HeartEventProgress.kt:29`), and the variant picked on `ScheduleFilters.default(farm.context).context` (`villagers/schedule/ScheduleScreenModel.kt:52`), with `ScheduleFlag.MARRIED` for the farm's spouse (`FriendshipProgress.spouseId`, `:49`); the location id of `ScheduleResolver.entry(variant, time)` (`ScheduleResolver.kt:113`). The per-player facts (hearts, events seen, spouse) are the viewed player's at the read (DECISIONS A20: `player.viewedOn(farmId).first()`), as iOS's tracker reads `farmhandID()` at each read.
  - `suspend fun villagerMapFocus(villagerId: String): MapFocus?` (iOS `:2721-2729`) and `suspend fun forageMapFocus(itemId: String): MapFocus?` (iOS `:2731-2737`); `VILLAGER_MAP_LINK_TITLE = "Show on map (" + ScheduleTime.display(MapTime.DEFAULT) + ")"`, that is "Show on map (9:00 AM)".
  - A failed read gives that answer's empty value (no farm, no pins: null inputs; a failed hearts read: no hearts, as `FarmTodayDataSource.scheduleResolver` does, `today/FarmTodayDataSource.kt:300-311`); cancellation is rethrown.

## Out of scope

- The screen and its route (ASV-523). The villager detail's and item page's links (ASV-524).
- Refactoring Today's resolver into a shared helper (see Decisions).

**Files:** new `…/map/MapPlaces.kt`; tests new `test/…/map/MapPlacesTest.kt`, new `app/src/test/resources/map/Schedules.fixture.json` and `MapPins.wiring.fixture.json` (the two tables of `MapWiringTests.swift:22-42`). About 350 lines (main about 140, tests about 210).

## Acceptance criteria

- [x] `MapPlacesTest.thePinsComeFromTheTypedLoader` (iOS `testThePinsComeFromTheTypedLoader`, `RoomTestDb`): over the bundled tables, 32 location pins, more than 0 forage pins, image width 538, villagers non-empty and holding `MapVillager("Abigail", "Abigail")`; over the fixture tables, pin ids `["forage:beach:grape", "location:trailer"]` and `villagerLocation("Abigail", 900) == "trailer"`.
- [x] `MapPlacesTest.villagerPlacesComeFromTheScheduleResolverOnTheFarmsDate` (iOS `testVillagerPlacesComeFromTheScheduleResolverOnTheFarmsDate`): with the farm on summer 3 (a Wednesday by `FarmDate`), for Abigail, Pierre, Sandy and Linus at 900, 1300 and 2000, `villagerLocation` equals a `ScheduleResolver(schedules).location(id, time, ScheduleFilters.default(farm.context).context)?.locationId`; `inputs().season == SUMMER`.
- [x] `MapPlacesTest.theSpouseIsMarriedOnTheMap`: with the viewed player's spouse set to a candidate whose schedule has a `married` variant, `villagerLocation` follows that variant; with no spouse it does not.
- [x] `MapPlacesTest.theViewedPlayersHeartsPlaceTheVillager`: on a co-op farm, a schedule variant gated on hearts applies when the **viewed** farmhand has those hearts and the host does not, and not after switching the view back to the host (A20, the "write after a switch" rule's read half: no write happens on the map).
- [x] `MapPlacesTest.villagerMapFocusIsOnlyForAPlaceOnTheMap` (the focus half of iOS `testShowOnMapIsOfferedOnlyOnTheMapAndOpensItFocused`): over the fixture tables, Sandy (desert, off the map) and Nobody (no schedule) give null; Abigail gives `MapFocus("location:trailer", VILLAGERS)`; `VILLAGER_MAP_LINK_TITLE == "Show on map (9:00 AM)"`.
- [x] `MapPlacesTest.forageFocusIsTheFirstInSeasonPin` (the focus half of iOS `testForageItemsWithAPinOpenTheMap`): over the bundled tables in summer, Grape `(O)398` gives layer `FORAGE` and pin `forage:backwoods:grape`, a pin of that item that spawns in summer; Parsnip `(O)24` gives null.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 230 iOS lines: `AppShellCoordinator.swift:2647-2737`, `MapWiringTests.swift:1-137`. | Budget (about 500). |
| The map builds its resolver in `MapPlaces` with the same inputs as `FarmTodayDataSource.scheduleResolver` / `scheduledVillagers`, instead of extracting one shared helper from Today now. | iOS shares one (`scheduleVariant(on:)`, SVG-412 G5), but extracting it here would edit `today/FarmTodayDataSource.kt`, a file outside this lane, while the S7 lanes run in parallel. Recorded as BACKLOG 15.1 (S9 catch-up: one schedule-variant helper for Today and the Map). The map's places use no availability filter (iOS `mapDeps` places every villager with a schedule; Today drops the absent ones). |
| Read the viewed player at the read, not a player captured when the screen was built. | DECISIONS A20; iOS's tracker resolves `farmhandID()` at each read. The map is not `coopScoped` in iOS (no `coopScoped(.map…)` in `AppShellCoordinator.swift`), so no switcher: the screen reads the viewed player once per open, as iOS reads the date once. |
| No lock, no race test. | `MapPlaces` only reads; the map writes nothing (LANES rule 2 covers writes). |
| The schedules come from `VillagerTables(guideData).schedules()` (over `guideData.schedules()`), for both the scheduled ids and the resolver. | iOS reads `deps.content.schedules()`, the loader's `cachedSchedules` (unknown-condition variants dropped), for both; `VillagerTables.schedules()` is that port and keeps every row, so the ids are `guideData.schedules()`'s. Today's resolver reads the same. |
| `MapPlaces` takes a fourth parameter, `onReadError: (String) -> Unit` (default: `Log.w`), as `MapTables` takes `onLoadError`. | A test sees a failed read reported (`aFailedVillagersReadKeepsThePlaces`); the three named parameters are unchanged. |
| Each answer (`inputs`, `villagerMapFocus`, `forageMapFocus`) reads the current farm, the viewed player and the per-player facts once, when called. `MapTables` is one per `MapPlaces`, so the pins are read once per instance. | Partly iOS: iOS reads the date and the spouse once per `mapVillagerLocation()` call and the pins once per loader, but its hearts and events-seen are closures over the tracker, read at each resolver question. Android snapshots them per answer, as Today's `scheduleResolver` does; the map is opened for one date, so the answers are the same. |
| No farm also gives a null focus. | iOS always has a farm context; Android may have none (the scope's "no farm: null inputs"). |
| Seven Android-only tests beside the six named: `forageFocusPrefersTheFarmsSeasonThenTheFirstPin`, `aPlaceListedOffTheMapHasNoFocusEvenWithAPin`, `onlyVillagersWithAScheduleAreOnTheMap`, `theViewedPlayersHeartEventsPlaceTheVillager` (the farmhand's spouse and events, then the host's), `villagerMapFocusIsAtNineAm`, `noFarmOrNoPinsGivesNothing`, `aFailedVillagersReadKeepsThePlaces`; and three Android-only lines in `thePinsComeFromTheTypedLoader` (a new farm's season, item name, time words). | Mutation check (and PR #318's review): without them the season preference, the fallback, the off-map guard, the schedule filter, the viewed player's spouse and events, the 9:00 AM focus time, the empty-table read, the season and the item and time words survived. |
| The tests use `RoomTestDb` and `CoopTestPlayers`, not `buildTestShellEnvironment`. | A logic test with no screen: there is no shell to build. |

## Close-out

**Files.** New `app/src/main/java/…/map/MapPlaces.kt`; new `app/src/test/java/…/map/MapPlacesTest.kt` (13 cases: 4 ported from iOS `MapWiringTests` (the two wiring cases and the focus halves of the two "Show on map" cases), 2 Android-authored to the ticket's own criteria (`theSpouseIsMarriedOnTheMap`, `theViewedPlayersHeartsPlaceTheVillager`), and 7 Android-only from the mutation check and the review); new `app/src/test/resources/map/Schedules.fixture.json` and `MapPins.wiring.fixture.json` (iOS `MapWiringTests.swift` `fixtureContent()`'s two tables, identical apart from the Swift interpolation of `condition` and a trailing newline). No other file.

**Commands.** `./gradlew testDebugUnitTest --tests 'com.pickledgames.stardewvalleyguide.map.MapPlacesTest'`: `tests="13" skipped="0" failures="0" errors="0"`. Mutations: 25 (21 + the review's 4), each killed by at least one test (list in the PR). Validate command, split: `assembleDebug lintDebug performanceTest` BUILD SUCCESSFUL; `testDebugUnitTest verifyRoborazziDebug` BUILD SUCCESSFUL (3601 tests, 0 failures, 0 errors); the four Python checks exit 0.

**For ASV-523 (checked against `map/MapPlaces.kt`).**
- `MapPlaces(guideData, farmStore, player: ChecklistPlayer)`; `suspend fun inputs(): MapInputs?` is null with no farm or no `MapPins` table. Note: a null for no pins table would draw the "No farm yet" state, while iOS draws an empty map (its `mapPins()` is `.empty`); tell the two apart (e.g. read the farm yourself) if the screen should match iOS there. It is not a flow: key it on the farm and the viewed player (`ChecklistPlayer.keys(store)`) so a farm or player switch reads again; iOS's map is not `coopScoped` and reads once per open.
- Hold one `MapPlaces` per screen (its `MapTables` reads the pins once per instance). Its calls are main-safe suspends (Room and the table reads switch dispatchers themselves): call them from a `LaunchedEffect` / `produceState` or a model's scope, never `runBlocking`.
- `MapInputs.villagerLocation` answers from what `inputs()` read (no more suspension); `itemName` from the item graph read then; `timeTitle` is `ScheduleTime::display`.

**For ASV-524 (checked against the same file).**
- `suspend fun villagerMapFocus(villagerId): MapFocus?` is null for no entry at 9:00 AM, an off-map place (`MapPins.offMapLocationIds`), no pin, no farm or no table: no link then. Its focus is `MapFocus("location:<id>", MapLayer.VILLAGERS)`.
- `suspend fun forageMapFocus(itemId): MapFocus?` takes the qualified id (`(O)398`), answers `MapFocus(<forage pin id>, MapLayer.FORAGE)`: the first pin by id in the farm's season, else the first; null with no pin (Parsnip `(O)24`), no farm or no table.
- `MapPlaces.VILLAGER_MAP_LINK_TITLE == "Show on map (9:00 AM)"`; the item page's title "Show on map" is not here (ASV-524's).
- `villagerMapFocus` reads the current farm and its viewed player when called (the spouse, hearts and events are that player's); `forageMapFocus` reads the farm's season only, no player. Call them when the page is drawn (or on tap); each builds a fresh resolver.
