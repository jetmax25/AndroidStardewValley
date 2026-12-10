# ASV-520: Type the MapPins table: its image, location and forage pins, and the places off the map

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | data | — |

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

- [ ] `MapTablesTest.theFixtureDecodesValueByValue` (iOS `testTheFixtureDecodesValueByValue`): image `MapImage("Rotated Map", 538, 818)`; off-map `["calico-desert", "oasis"]`; pin ids `forage:beach:party-shell`, `forage:secret-woods:common-mushroom`, `location:beach`, `location:farm`, `location:stardrop-saloon`; 3 location and 2 forage pins; `pin("farm")` equals `MapPin("location:farm", LOCATION, "farm", null, null, null, 0.6013, 0.4358, [])`; the second pin equals the common mushroom with item `(O)404`, area `secret-woods`, `0.5344, 0.0984`, seasons spring and fall; `pin("oasis")` is null.
- [ ] `MapTablesTest.aSharedWikiNameKeepsItsTextAndNoItem` (iOS `testASharedWikiNameKeepsItsTextAndNoItem`): the party shell has no item id, text "Party Shell", seasons `[SUMMER]`.
- [ ] `MapTablesTest.foragePinsBySeason` (iOS `testForagePinsBySeason`): fall → the mushroom; summer → the party shell; winter → none.
- [ ] `MapTablesTest.aPinOffTheImageOrOfAnUnknownKindOrSeasonIsDropped` (iOS `testAPinOffTheImageOrOfAnUnknownKindOrSeasonIsDropped`): of rows `a` (x 1.2), `b` (kind `pin`), `c` (season `monsoon`), `d` (0, 1) only `d` is kept.
- [ ] `MapTablesTest.aTableWithoutMetaIsUnreadable` (iOS `testATableWithoutMetaIsUnreadable`): `mapPins()` is `MapPins.EMPTY` and does not throw.
- [ ] `MapTablesTest.everyScheduleLocationIsPinnedOrOffTheMapNeverBoth` (iOS `testEveryScheduleLocationIsPinnedOrOffTheMapNeverBoth`): over the bundled tables, the 39 `ScheduleLocations.json` ids are the union of 32 distinct pinned location ids and 7 off-map ids, with no overlap.
- [ ] `MapTablesTest.bundledPinsAreOnTheImageAndForageItemsResolve` (iOS `testBundledPinsAreOnTheImageAndForageItemsResolve`): image 538 × 818; 106 pins, each within 0…1; 74 forage pins, each with an item id the item graph knows and at least one season.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 260 iOS lines: `GDMap.swift:1-85`, `PipelineRows.swift:2176-2223`, `PipelineGuideDataLoader.swift:297-299, 726`, `MapPinsFixtureTests.swift:1-123`. | Budget (about 500). |
| `meta` read through `GuideData.rawJson` beside the typed rows, not by changing `GuideTable`. | `GuideTable` is shared by every table and documents that it ignores `meta` (`GuideTable.kt:6`); one table's need does not justify a change every typed table would carry. Both reads go through `GuideData`'s cache. |
| The typed rows live in `map/`, not `guidedata/Rows.kt`. | Sprint 6's rule: a feature types its tables in its own package (`buildings/BuildingsTables.kt`), so no shared file is edited. |
| No persisted name. | The map saves nothing (iOS gate G4, `MapFeatureViewController.swift:9-11`; ASV-523 ports the test). |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
