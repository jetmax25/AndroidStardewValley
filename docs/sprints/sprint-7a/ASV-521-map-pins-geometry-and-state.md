# ASV-521: Port the map's pin builder, its geometry and its layer and time state

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | logic | ASV-520 (`map/MapTables.kt`: `MapPins`, `MapPin`) |

**Parity row:** `docs/parity/MATRIX.md` → Map + pins (+ "Show on map" on the villager detail …; BACKLOG 5.11)
**iOS reference (at `034ccf35`):**
- `Packages/MapFeature/Sources/MapFeature/MapPinBuilder.swift:4-25` (`MapPinModel`: id, layer, normalized `x`/`y`, the names drawn A–Z, `memberPinIDs`), `:27-30` (`MapLayer`: `villagers`, `forage`), `:32-51` (`villagerPins`: one pin per location with a villager at the time; a nil, off-map or pinless answer is left out; names A–Z; pins by id), `:53-68` (`foragePins` / `group`: one pin per area, at its first pin by id, item names deduplicated A–Z, every member id kept), `:71-80` (`MapVillager`: id and name).
- `Packages/MapFeature/Sources/MapFeature/MapGeometry.swift:6-38` (`aspectFitRect`, `.zero` for an empty image or bounds; `pinPoint`; `zoomed`; `offset(centering:viewport:contentSize:)` clamped to the content).
- `Packages/MapFeature/Sources/MapFeature/MapFeature.swift:7-39` (`MapFeatureDependencies`: pins, season, villagers, `villagerLocation(id, time)`, `itemName`, `timeTitle`; `name(of:)` = item name, else the pin's text, else its id), `:41-51` (`MapFocus`: pin id and layer), `:53-59` (`MapTime`: opens at 900; choices 600…2600 hourly, 21 of them).
- `Packages/MapFeature/Sources/MapFeature/MapFeatureViewController.swift:21-30` (the section keys "Layers" and "Time", never localized; the words "None", "Villagers", "Forage", "Both"), `:51-56` (layers start empty, or the focus's layer), `:116-150` (session state: a layer or time choice redraws; the two sections, Layers' default None, Time's default 9:00 AM), `:152-169` (`pinModels`: forage pins, then villager pins at the time, plus a focused forage pin no layer drew, first).
- Tests ported: `Packages/MapFeature/Tests/MapFeatureTests/MapFeatureTests.swift:16` `testAPinMapsThroughTheImageRectAndScalesWithZoom`, `:23` `testTheAspectFitRectOfTheRotatedMapIsCentredAcross`, `:39` `testCentringOffsetStaysInsideTheContent`, `:77` `testSummerKeepsTheSummerPinAndDropsTheSpringOnlyOne`, `:90` `testVillagersArePlacedByTheResolverAndNilOrOffMapIsOmitted`, `:173` `testAFocusedOutOfSeasonPinIsStillDrawn`, `:207` `testLayerAndTimeChoicesRedrawThePins` (its model half).

## Scope

- `…/map/MapPinBuilder.kt` (new): `MapLayer(raw)` (`VILLAGERS("villagers")`, `FORAGE("forage")`, `fromRaw`: the raw value is the `layer` route argument ASV-500's `MapRoutes.mapFocus` carries), `MapPinModel`, `MapVillager`, `object MapPinBuilder { villagerPins(…); foragePins(…); group(…) }`, iOS's rules and orders exactly (sorted by id with Kotlin's `compareTo`, as Swift's `<` on `String` for these ASCII ids).
- `…/map/MapGeometry.kt` (new): `object MapGeometry` over `androidx.compose.ui.geometry` `Rect` / `Offset` / `Size`: `aspectFitRect`, `pinPoint`, `zoomed`, `offset(centering, viewport, contentSize)`; plain `Float` maths, the same formulas.
- `…/map/MapState.kt` (new): `MapFocus(pinId, layer)`, `object MapTime { DEFAULT = 900; CHOICES = 600..2600 step 100 }`, `MapInputs(pins: MapPins, season: Season, villagers: List<MapVillager>, villagerLocation: (id: String, time: Int) -> String?, itemName: (String) -> String?, timeTitle: (Int) -> String)` (iOS `MapFeatureDependencies` less the image, which the screen draws; `name(pin)` as iOS), and `class MapState(inputs, focus: MapFocus?)`: `layers: Set<MapLayer>` (empty, or the focus's layer), `time` (900), `setLayers`, `setTime`, `sections(): List<ListDisplayOptionsMenu.Section>` (keys "Layers" and "Time"; Layers' choices "None", "Villagers", "Forage", "Both", None the default; Time's 21 choices titled by `timeTitle`, 9:00 AM the default; each choice's `select` sets the state), and `pinModels()` (iOS `:152-169`). Plain state (Compose `mutableStateOf`), saved by nothing: ASV-523 keeps it for one visit only.

## Out of scope

- Where villagers are and the focus for a villager or an item (ASV-522). Drawing, zoom gestures and the route (ASV-523).

**Files:** new `…/map/MapPinBuilder.kt`, `…/map/MapGeometry.kt`, `…/map/MapState.kt`; tests new `test/…/map/MapGeometryTest.kt`, `test/…/map/MapPinBuilderTest.kt`, `test/…/map/MapStateTest.kt` (with `MapFixture`, iOS `MapFeatureTests.swift:49-73`). About 450 lines (main about 200, tests about 250).

## Acceptance criteria

- [ ] `MapGeometryTest.aPinMapsThroughTheImageRectAndScalesWithZoom` (iOS `testAPinMapsThroughTheImageRectAndScalesWithZoom`): in `(0, 100, 1000, 800)`, `(0.5, 0.25)` is `(500, 300)`, and `(1000, 600)` at zoom 2.
- [ ] `MapGeometryTest.theAspectFitRectOfTheRotatedMapIsCentredAcross` (iOS `testTheAspectFitRectOfTheRotatedMapIsCentredAcross`): 538 × 818 in 375 × 500 is 500 tall, `538 × 500 / 818` wide, centred at x 187.5, top 0 (within 0.001); in 375 × 1000 it is 375 wide, centred at y 500; an empty image gives `Rect.Zero`.
- [ ] `MapGeometryTest.centringOffsetStaysInsideTheContent` (iOS `testCentringOffsetStaysInsideTheContent`): `(200, 200)` in 100 × 100 over 400 × 400 → `(150, 150)`; `(10, 395)` → `(0, 300)`.
- [ ] `MapPinBuilderTest.summerKeepsTheSummerPinAndDropsTheSpringOnlyOne` (iOS `testSummerKeepsTheSummerPinAndDropsTheSpringOnlyOne`): summer's backwoods pin reads `["Grape"]` and no pin holds the leek; spring's reads `["Leek"]`, spring has 2 pins, the beach pin reads `["Coral"]` (text, no item id).
- [ ] `MapPinBuilderTest.villagersArePlacedByTheResolverAndNilOrOffMapIsOmitted` (iOS `testVillagersArePlacedByTheResolverAndNilOrOffMapIsOmitted`): all 5 villagers asked at 1300; pins `location:pierres-general-store` (`["Caroline", "Pierre"]`, at 0.5, 0.25) and `location:trailer` (`["Penny"]`); Abigail (nil) and Sandy (off the map) absent.
- [ ] `MapStateTest.aFocusedOutOfSeasonPinIsStillDrawn` (iOS `testAFocusedOutOfSeasonPinIsStillDrawn`): summer, focus `forage:backwoods:leek` / forage: `pinModels()` holds a pin whose members include the leek; the layers are `{FORAGE}`.
- [ ] `MapStateTest.layerAndTimeChoicesRedrawThePins` (the model half of iOS `testLayerAndTimeChoicesRedrawThePins`): sections titled "Layers", "Time"; Layers' choices "None", "Villagers", "Forage", "Both", default "None"; 21 Time choices, on and default `t900`; Forage → two forage pins and the resolver not asked; Both → the villager pin `location:pierres-general-store` asked at 900; `t1300` → asked at 1300, pin `location:trailer`, `t1300` on; None → no pins.
- [ ] `MapStateTest.aNewStateOpensOnNoneAt900`: a state with no focus has no layers and time 900 after another state was set to Both at 1500 (the model half of iOS `testLayersAndTimeAreNotSaved`; ASV-523 ports the rest).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 380 iOS lines: `MapPinBuilder.swift:1-80`, `MapGeometry.swift:1-39`, `MapFeature.swift:1-59`, `MapFeatureViewController.swift:21-30, 51-56, 116-169`, `MapFeatureTests.swift:14-114, 172-177, 206-234`. | Budget (about 500). |
| The state uses `ListDisplayOptionsMenu.Section` / `Choice` (`ui/design/ListDisplayOptionsMenu.kt:192`) but no `ListDisplayOptionsStore`. | iOS builds `ListDisplayOptionsMenu.Section`s for its own pill bar and writes no `listDisplayOptions` key (gate G4, `MapFeatureViewController.swift:9-11`). |
| Geometry in `Float` over Compose's `Rect`, not `Double`. | The screen draws in Compose's float pixels; the iOS tests' tolerances (0.001 on values under 1000) hold in `Float`. |
| `MapLayer.raw` is the route's `layer` argument. | ASV-500's `MapRoutes.mapFocus(tab, pinId, layer)` carries a string; iOS's `MapLayer` raw values are the stable choice. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
