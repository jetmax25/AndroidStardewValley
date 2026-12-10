# ASV-520: Type the MapPins table: its image, location and forage pins, and the places off the map

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | data | — |

**Parity row:** `docs/parity/MATRIX.md` → Map + pins (+ "Show on map" on the villager detail …; BACKLOG 5.11)
**iOS reference (at `034ccf35`):**
- `Packages/GuideData/Sources/GuideData/GDMap.swift:1-85` (`GDMapImage` name / width / height; `GDMapPin` id, kind `location` | `forage`, `locationID`, `itemID`, `text`, `area`, `x`, `y` normalized 0…1, `seasons`; `GDMapPins` image, pins by id, `offMapLocationIDs`; `empty`; `pin(locationID:)` the location pin for a schedule location, nil when off the map or unknown; `foragePins(in:)` the forage pins whose item spawns in a season).
- `Packages/GuideData/Sources/GuideData/PipelineRows.swift:2176-2223` (`MapPinsTable`: the envelope plus `meta.image` and `meta.offMap`; `dto` sorts pins and off-map ids; `MapPinRow.dto` drops a row of an unknown kind or season, or with `x` / `y` outside 0…1).
- `Packages/GuideData/Sources/GuideData/PipelineGuideDataLoader.swift:297-299` (`mapPins()`), `:726` (`cachedMapPins`: an unreadable table, a missing `meta` included, is `.empty`).
- Tests ported: `Packages/GuideData/Tests/GuideDataTests/MapPinsFixtureTests.swift:39` `testTheFixtureDecodesValueByValue`, `:56` `testASharedWikiNameKeepsItsTextAndNoItem`, `:63` `testForagePinsBySeason`, `:70` `testAPinOffTheImageOrOfAnUnknownKindOrSeasonIsDropped`, `:84` `testATableWithoutMetaIsUnreadable`, `:92` `testEveryScheduleLocationIsPinnedOrOffTheMapNeverBoth`, `:107` `testBundledPinsAreOnTheImageAndForageItemsResolve`.

## Scope

- `…/map/MapTables.kt` (new), typed in the feature package as sprint 6 typed its tables (`buildings/BuildingsTables.kt`):
  - `MapImage(name, width, height)`, `MapPinKind` (`LOCATION("location")`, `FORAGE("forage")`, `fromRaw`), `MapPin(id, kind, locationId, itemId, text, area, x, y, seasons: List<Season>)`, `MapPins(image: MapImage?, pins: List<MapPin>, offMapLocationIds: List<String>)` with `EMPTY`, `pin(locationId)` and `foragePins(season)`, exactly iOS's rules.
  - `class MapTables(guideData: GuideData)`: `suspend fun mapPins(): MapPins`. Rows through `guideData.typedTable("MapPins", MapPinRowJson::class.java)` (`guidedata/GuideData.kt:248-249`); `meta` through `guideData.rawJson("MapPins.json")["meta"]` (`:242`), because `GuideTable` ignores `meta` (`guidedata/GuideTable.kt:6`). Pins sorted by id, off-map ids sorted; a row dropped as iOS drops it (unknown kind, a season `Season` does not know, `x` or `y` outside 0…1, inclusive bounds); a table with no `meta` (or no `meta.image`) is `MapPins.EMPTY`, logged, never thrown, as iOS's loader records a load error and returns `.empty`. Read once per `MapTables` (the `GuideData` cache already parses once per path).
- `app/src/test/resources/map/` (new): the iOS fixture rows and meta of `MapPinsFixtureTests.swift:10-25` as a `MapPins.json` envelope (LANES rule 11: tests never read the iOS repo), written to a temporary `FileGuideDataSource` directory by the test, as iOS writes it to a temporary directory.

## Out of scope

- Grouping pins for drawing, villager places, the screen (ASV-521 to ASV-523). Editing `app/src/main/assets/guidedata/MapPins.json` (synced from iOS, A1: never hand-edited).

**Files:** new `…/map/MapTables.kt`; tests new `test/…/map/MapTablesTest.kt`, new `app/src/test/resources/map/MapPins.fixture.json`. About 250 lines (main about 110, tests about 140).

## Acceptance criteria

- [x] `MapTablesTest.theFixtureDecodesValueByValue` (iOS `testTheFixtureDecodesValueByValue`): image `MapImage("Rotated Map", 538, 818)`; off-map `["calico-desert", "oasis"]`; pin ids `forage:beach:party-shell`, `forage:secret-woods:common-mushroom`, `location:beach`, `location:farm`, `location:stardrop-saloon`; 3 location and 2 forage pins; `pin("farm")` equals `MapPin("location:farm", LOCATION, "farm", null, null, null, 0.6013, 0.4358, [])`; the second pin equals the common mushroom with item `(O)404`, area `secret-woods`, `0.5344, 0.0984`, seasons spring and fall; `pin("oasis")` is null. Evidence: passes over `test/resources/map/MapPins.fixture.json` written to a `TemporaryFolder` as `MapPins.json`; also asserts no load error; mutations 1, 2, 10, 11 fail it.
- [x] `MapTablesTest.aSharedWikiNameKeepsItsTextAndNoItem` (iOS `testASharedWikiNameKeepsItsTextAndNoItem`): the party shell has no item id, text "Party Shell", seasons `[SUMMER]`. Evidence: passes; mutation 11 fails it.
- [x] `MapTablesTest.foragePinsBySeason` (iOS `testForagePinsBySeason`): fall → the mushroom; summer → the party shell; winter → none. Evidence: passes; mutations 9, 11 fail it.
- [x] `MapTablesTest.aPinOffTheImageOrOfAnUnknownKindOrSeasonIsDropped` (iOS `testAPinOffTheImageOrOfAnUnknownKindOrSeasonIsDropped`): of rows `a` (x 1.2), `b` (kind `pin`), `c` (season `monsoon`), `d` (0, 1) only `d` is kept. Evidence: passes (the fixture with iOS's four rows in place of its own); mutations 3, 4, 5, 6 each fail it.
- [x] `MapTablesTest.aTableWithoutMetaIsUnreadable` (iOS `testATableWithoutMetaIsUnreadable`): `mapPins()` is `MapPins.EMPTY` and does not throw. Evidence: passes (`assertSame(MapPins.EMPTY, …)`, one `MapPins:` error through `onLoadError`, a second call answers the cached `EMPTY` with no new error); mutations 7, 8 fail it.
- [x] `MapTablesTest.everyScheduleLocationIsPinnedOrOffTheMapNeverBoth` (iOS `testEveryScheduleLocationIsPinnedOrOffTheMapNeverBoth`): over the bundled tables, the 39 `ScheduleLocations.json` ids are the union of 32 distinct pinned location ids and 7 off-map ids, with no overlap. Evidence: passes over `GuideDataTestFiles.guideData()` (39 = 32 + 7, no overlap, no load error).
- [x] `MapTablesTest.bundledPinsAreOnTheImageAndForageItemsResolve` (iOS `testBundledPinsAreOnTheImageAndForageItemsResolve`): image 538 × 818; 106 pins, each within 0…1; 74 forage pins, each with an item id the item graph knows and at least one season. Evidence: passes (106 pins, 74 forage, each item in `itemGraph()`); mutations 10, 11 fail it.
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: the PR body.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 260 iOS lines: `GDMap.swift:1-85`, `PipelineRows.swift:2176-2223`, `PipelineGuideDataLoader.swift:297-299, 726`, `MapPinsFixtureTests.swift:1-123`. | Budget (about 500). |
| `meta` read through `GuideData.rawJson` beside the typed rows, not by changing `GuideTable`. | `GuideTable` is shared by every table and documents that it ignores `meta` (`GuideTable.kt:6`); one table's need does not justify a change every typed table would carry. Both reads go through `GuideData`'s cache. |
| The typed rows live in `map/`, not `guidedata/Rows.kt`. | Sprint 6's rule: a feature types its tables in its own package (`buildings/BuildingsTables.kt`), so no shared file is edited. |
| Any failure to read `MapPins.json` (missing file, a row or `meta` that does not decode, no `meta`) is `MapPins.EMPTY` plus one `MapPins: <reason>` error, never thrown; cancellation is rethrown. | iOS `cachedMapPins` is `envelope(...)?.dto ?? .empty` for a missing or unreadable table, and its loader records the error (`testATableWithoutMetaIsUnreadable` checks the `MapPins:` prefix). Differs on purpose from `BuildingsTables.of`, which throws. |
| `MapTables(guideData, onLoadError: (String) -> Unit = Log.w)`. | iOS's test reads `loader.loadErrors`; the callback ports that check without a shared error list. `Log.w` is wrapped as in `FarmTodayDataSource` (plain JVM tests have no `android.util.Log`). |
| Seasons are matched strictly (`Season.entries` by `raw`), not with `farm.Season.fromRaw`. | `fromRaw` reads an unknown season as spring; iOS drops the row. |
| Three Android-only tests: `aForagePinIsNeverTheLocationPin`, `aCancelledFirstReadIsNotCachedAsEmpty`, `aPinBelowTheImageIsDropped`. | Mutation 12 (`pin()` ignoring the kind) survived the seven iOS cases (no fixture forage pin carries a `locationId`); the review of #294 found two more survivors, cancellation swallowed (13) and the `y` bound unchecked (14), and supplied the probe tests. |
| No persisted name. | The map saves nothing (iOS gate G4, `MapFeatureViewController.swift:9-11`; ASV-523 ports the test). |

## Close-out

**Files.** New `app/src/main/java/…/map/MapTables.kt`; new `app/src/test/java/…/map/MapTablesTest.kt` (7 iOS cases by name + 3 Android-only); new `app/src/test/resources/map/MapPins.fixture.json` (iOS `MapPinsFixtureTests.swift:10-25` rows and meta, ids out of order as on iOS). No other file.

**Commands.** `./gradlew testDebugUnitTest --tests '…map.MapTablesTest'`: `tests="10" failures="0" errors="0"`. Mutation runs: 14 mutations, each fails at least one case (list in the PR). Full validate command: see the PR body.

**For ASV-521, ASV-522, ASV-523 (checked against `map/MapTables.kt`).**
- Package `com.pickledgames.stardewvalleyguide.map`. Types: `MapImage(name: String, width: Int, height: Int)`; `enum MapPinKind(raw)` `LOCATION("location")`, `FORAGE("forage")`, `fromRaw(raw): MapPinKind?`; `data class MapPin(id, kind, locationId: String? = null, itemId: String? = null, text: String? = null, area: String? = null, x: Double, y: Double, seasons: List<farm.Season> = emptyList())` (defaults match iOS's init, so fixtures name only what they set); `data class MapPins(image: MapImage?, pins: List<MapPin>, offMapLocationIds: List<String>)` with `MapPins.EMPTY`, `pin(locationId): MapPin?` (location kind only), `foragePins(season: Season): List<MapPin>` (by id, the order of `pins`).
- `Season` is `com.pickledgames.stardewvalleyguide.farm.Season` (iOS `GDSeason`), not `enums.Season`.
- Reading: `MapTables(guideData).mapPins()` is `suspend`, reads once per `MapTables` instance (a `Mutex`-guarded cache, `EMPTY` cached too) and never throws except cancellation. ASV-522's `MapPlaces` can hold one `MapTables` or build one per `inputs()` call; `GuideData` caches both parses either way. `pins` are sorted by `id` (`String.compareTo`), `offMapLocationIds` sorted.
- A failed read is not an exception: `MapTables` never throws (except cancellation, which is not cached). ASV-522 detects it with `mapPins() === MapPins.EMPTY` (or `image == null`) and answers null `inputs()`.
- `itemId` is a plain `String` (`(O)404`), the `ItemGraph.item(id)` key; null on a forage pin means a shared wiki name and `text` carries it. Bundled: 106 pins (32 location, 74 forage, every forage pin has an `itemId` and a season), 7 off-map ids, image `Rotated Map` 538 × 818.
- `x`, `y` are 0…1 against the image, inclusive, x right, y down; rows outside are already dropped, so `MapGeometry.pinPoint` needs no clamp.
