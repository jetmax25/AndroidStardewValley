# ASV-521: Port the map's pin builder, its geometry and its layer and time state

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | logic | ASV-520 (`map/MapTables.kt`: `MapPins`, `MapPin`) |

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
- `…/map/MapState.kt` (new): `MapFocus(pinId, layer)`, `object MapTime { DEFAULT = 900; CHOICES = 600..2600 step 100 }`, `MapInputs(pins: MapPins, season: Season, villagers: List<MapVillager>, villagerLocation: (id: String, time: Int) -> String?, itemName: (String) -> String?, timeTitle: (Int) -> String)` (iOS `MapFeatureDependencies` less the image, which the screen draws; `name(pin)` as iOS), and `class MapState(inputs, focus: MapFocus?)`: `layers: Set<MapLayer>` (empty, or the focus's layer), `time` (900), `setLayers`, `setTime`, `sections(): List<ListDisplayOptionsMenu.Section>` (keys "Layers" and "Time"; Layers' choices "None", "Villagers", "Forage", "Both", None the default; Time's 21 choices titled by `timeTitle`, 9:00 AM the default; each choice's `select` sets the state), and `pinModels()` (iOS `:152-169`). Plain state (Compose `mutableStateOf`), stored nowhere (no store key); the screen keeps it across a tab switch and rotation (A13).

## Out of scope

- Where villagers are and the focus for a villager or an item (ASV-522). Drawing, zoom gestures and the route (ASV-523).

**Files:** new `…/map/MapPinBuilder.kt`, `…/map/MapGeometry.kt`, `…/map/MapState.kt`; tests new `test/…/map/MapGeometryTest.kt`, `test/…/map/MapPinBuilderTest.kt`, `test/…/map/MapStateTest.kt` (with `MapFixture`, iOS `MapFeatureTests.swift:49-73`). About 450 lines (main about 200, tests about 250).

## Acceptance criteria

- [x] `MapGeometryTest.aPinMapsThroughTheImageRectAndScalesWithZoom` (iOS `testAPinMapsThroughTheImageRectAndScalesWithZoom`): in `(0, 100, 1000, 800)`, `(0.5, 0.25)` is `(500, 300)`, and `(1000, 600)` at zoom 2. Evidence: passes (`Rect(0, 100, 1000, 900)` in left/top/right/bottom, exact `Offset` equality as iOS's `XCTAssertEqual` on `CGPoint`); mutations G4, G5 fail it.
- [x] `MapGeometryTest.theAspectFitRectOfTheRotatedMapIsCentredAcross` (iOS `testTheAspectFitRectOfTheRotatedMapIsCentredAcross`): 538 × 818 in 375 × 500 is 500 tall, `538 × 500 / 818` wide, centred at x 187.5, top 0 (within 0.001); in 375 × 1000 it is 375 wide, centred at y 500; an empty image gives `Rect.Zero`. Evidence: passes; mutations G1, G2, G3 fail it.
- [x] `MapGeometryTest.centringOffsetStaysInsideTheContent` (iOS `testCentringOffsetStaysInsideTheContent`): `(200, 200)` in 100 × 100 over 400 × 400 → `(150, 150)`; `(10, 395)` → `(0, 300)`. Evidence: passes; mutations G6, G7 fail it.
- [x] `MapPinBuilderTest.summerKeepsTheSummerPinAndDropsTheSpringOnlyOne` (iOS `testSummerKeepsTheSummerPinAndDropsTheSpringOnlyOne`): summer's backwoods pin reads `["Grape"]` and no pin holds the leek; spring's reads `["Leek"]`, spring has 2 pins, the beach pin reads `["Coral"]` (text, no item id). Evidence: passes over `MapFixture` (iOS `MapFeatureTests.swift:49-73`, in `MapStateTest.kt`); mutation B7 fails it.
- [x] `MapPinBuilderTest.villagersArePlacedByTheResolverAndNilOrOffMapIsOmitted` (iOS `testVillagersArePlacedByTheResolverAndNilOrOffMapIsOmitted`): all 5 villagers asked at 1300; pins `location:pierres-general-store` (`["Caroline", "Pierre"]`, at 0.5, 0.25) and `location:trailer` (`["Penny"]`); Abigail (nil) and Sandy (off the map) absent. Evidence: passes; mutations B1, B3 fail it.
- [x] `MapStateTest.aFocusedOutOfSeasonPinIsStillDrawn` (iOS `testAFocusedOutOfSeasonPinIsStillDrawn`): summer, focus `forage:backwoods:leek` / forage: `pinModels()` holds a pin whose members include the leek; the layers are `{FORAGE}`. Evidence: passes; mutations S1, S2 fail it.
- [x] `MapStateTest.layerAndTimeChoicesRedrawThePins` (the model half of iOS `testLayerAndTimeChoicesRedrawThePins`): sections titled "Layers", "Time"; Layers' choices "None", "Villagers", "Forage", "Both", default "None"; 21 Time choices, on and default `t900`; Forage → two forage pins and the resolver not asked; Both → the villager pin `location:pierres-general-store` asked at 900; `t1300` → asked at 1300, pin `location:trailer`, `t1300` on; None → no pins. Evidence: passes (also asserts the section keys "Layers", "Time"); mutations B3, S3, S4, S5, S6, S7, S8, S9, S12 fail it.
- [x] `MapStateTest.aNewStateOpensOnNoneAt900`: a state with no focus has no layers and time 900 after another state was set to Both at 1500 (the model half of iOS `testLayersAndTimeAreNotSaved`; ASV-523 ports the rest). Evidence: passes; mutations S7, S9 (the time held in a companion, shared across states) fail it.
- [x] Validate command green (`.claude/sprint-config.json`). Evidence: the PR body (run in parts, each in the foreground).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 380 iOS lines: `MapPinBuilder.swift:1-80`, `MapGeometry.swift:1-39`, `MapFeature.swift:1-59`, `MapFeatureViewController.swift:21-30, 51-56, 116-169`, `MapFeatureTests.swift:14-114, 172-177, 206-234`. | Budget (about 500). |
| The state uses `ListDisplayOptionsMenu.Section` / `Choice` (`ui/design/ListDisplayOptionsMenu.kt:192`) but no `ListDisplayOptionsStore`. | iOS builds `ListDisplayOptionsMenu.Section`s for its own pill bar and writes no `listDisplayOptions` key (gate G4, `MapFeatureViewController.swift:9-11`). |
| Geometry in `Float` over Compose's `Rect`, not `Double`. | The screen draws in Compose's float pixels; the iOS tests' tolerances (0.001 on values under 1000) hold in `Float`. |
| `MapLayer.raw` is the route's `layer` argument. | ASV-500's `MapRoutes.mapFocus(tab, pinId, layer)` carries a string; iOS's `MapLayer` raw values are the stable choice. |
| Five Android-only tests: `MapPinBuilderTest.villagerPinsAreByIdWhateverTheVillagersOrder`, `anAreaIsOnePinAtItsFirstIdWithItsNamesOnceAToZ`, `aLayerReadsFromItsRouteWord`; `MapStateTest.aFocusedPinNoLayerDrewComesFirstAndOnce`, `aForagePinIsNamedByItsItemThenItsTextThenItsId`. | Mutations B2, B4, B5, B6, B8, B9, S10, S11, S13, S14 survived the iOS cases: iOS's fixture has one item per area and season, its villagers come in id order, and no iOS case reads a pin's name through the inputs, the focused pin's place in the list, or `MapLayer.fromRaw`. |
| Review of #302: one more Android-only test, `MapGeometryTest.boundsOffTheOriginAndANonSquareContentKeepTheirOwnAxes`; a two-items-in-one-area focus case added to `aFocusedPinNoLayerDrewComesFirstAndOnce` (a local `MapPins`, `MapFixture` unchanged); the Layers choice that is on asserted after each select in `layerAndTimeChoicesRedrawThePins`; the "saved by nothing" wording replaced (A13: the screen keeps layers and time across a tab switch and rotation, in no store key). | Mutations N1 (focus dedup by pin id, not member), N3a (aspect-fit ignores the bounds' origin), N3b (offset x clamped to the y bound) and N2 (None always on) survived; each now fails a test. The old wording told ASV-523 to break A13. |
| `MapLayer.fromRaw(raw: String?)` takes a nullable word. | The route's `layer` argument is nullable (`MapRoutes.mapDestinations`); ASV-523 passes it straight through. |
| `MapState.layers` / `time` are read-only properties over private Compose state, set through `setLayers` / `setTime`. | A `var` with a private setter named `layers` clashes on the JVM with `fun setLayers(...)`; the ticket names both functions. |
| `MapState.focus` is public (`val`). | ASV-523 needs it to apply the zoom-on-focus once; iOS's `focus` is internal to the module and read by the same controller. |
| `MapGeometry.pinPoint(normalized: Offset, …)` takes the pin's `x`/`y` as a `Float` `Offset`. | iOS takes a `CGPoint`; ASV-523 builds it from `MapPinModel.x`/`y` (`Double`, 0…1 inclusive, so no clamp). |

## Close-out

**Files.** New `app/src/main/java/…/map/MapPinBuilder.kt`, `…/map/MapGeometry.kt`, `…/map/MapState.kt`; new `app/src/test/java/…/map/MapGeometryTest.kt` (3 iOS cases + 1 Android-only), `…/map/MapPinBuilderTest.kt` (2 iOS cases + 3 Android-only), `…/map/MapStateTest.kt` (`MapFixture`, 2 iOS model halves + `aNewStateOpensOnNoneAt900` + 2 Android-only). No other file.

**Commands.** `./gradlew testDebugUnitTest --tests 'com.pickledgames.stardewvalleyguide.map.*'`: `MapGeometryTest tests="4"`, `MapPinBuilderTest tests="5"`, `MapStateTest tests="5"`, `MapTablesTest tests="10"`, all `failures="0" errors="0"`. Mutations: 34 (30 + the review's N1, N2, N3a, N3b), each killed by at least one test (list in the PR). Validate command: the PR body.

**For ASV-522 (checked against `map/MapState.kt`, `map/MapPinBuilder.kt`).**
- Package `com.pickledgames.stardewvalleyguide.map`. `MapInputs(pins: MapPins = EMPTY, season: farm.Season = SPRING, villagers: List<MapVillager> = [], villagerLocation: (villagerId: String, time: Int) -> String? = null-answering, itemName: (itemId: String) -> String? = null-answering, timeTitle: (Int) -> String = toString)`: a plain class (lambdas, no equality); every default is iOS's.
- `villagerLocation` is called once per villager per `pinModels()` with the Villagers layer on (never with it off), at `MapState.time`; it answers a `ScheduleLocations` id; `MapPins.pin(id)` turns it into a pin, so an off-map id needs no special case.
- `itemName` gets `MapPin.itemId` (`(O)404`); null falls back to `MapPin.text`, then the pin id (`MapInputs.name`).
- `MapFocus(pinId: String, layer: MapLayer)` is a data class; `MapTime.DEFAULT` is `const val 900` (the time "Show on map" resolves at); `MapTime.CHOICES` is 600…2600 step 100.
- `MapVillager(id, name)`: `id` is what `villagerLocation` is asked with; `name` is drawn and sorted A–Z.

**For ASV-523 (checked against the same files and `map/MapGeometry.kt`).**
- `MapState(inputs, focus: MapFocus? = null)`: `layers` and `time` are Compose state (read in composition, they recompose); `sections()` and `pinModels()` are plain functions recomputed per call. `MapState` itself is not saveable: keep `layers` (as `MapLayer.raw` words) and `time` in `rememberSaveable` (A13; tab switches use `popUpTo { saveState }` / `restoreState` in `StardewShell.kt`, and rotation recreates `ShellActivity`, while iOS's controller keeps both across either), and restore them with `setLayers` / `setTime` after building the `MapState`; keep the focus-applied flag in `rememberSaveable` the same way. Nothing goes to a store key (iOS G4). Compute the pins as `remember(state.layers, state.time) { state.pinModels() }` (iOS rebuilds pins only on a layer or time change), not on every composition.
- `sections()`: keys `MapState.LAYERS_SECTION_KEY` / `TIME_SECTION_KEY` ("Layers", "Time"), titles equal; each `Choice.select` sets the state. Time choice titles are `inputs.timeTitle(time)`.
- `pinModels()`: forage pins, then villager pins (draw villagers last, on top, as iOS); a focused forage pin no layer drew comes first; a focus on a location pin adds nothing if the Villagers layer did not draw it.
- `MapPinModel.id` is unique per list (a location pin id or an area's first forage id): usable as the `map_pin_<id>` tag; `lines` are the names, A–Z.
- `MapGeometry`: `aspectFitRect(imageSize: Size, bounds: Rect): Rect` (`Rect.Zero` for an empty image or bounds), `pinPoint(normalized: Offset, imageRect: Rect): Offset`, `zoomed(rect, zoomScale: Float)`, `offset(centering: Offset, viewport: Size, contentSize: Size): Offset` (clamped to 0…content − viewport). No rounding inside: whole-pixel rounding is the screen's (its ticket).
- The focus's layer comes from the route through `MapLayer.fromRaw(layerArg)` (null for an unknown word: then no focus).
