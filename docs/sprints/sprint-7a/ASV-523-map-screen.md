# ASV-523: Build the Map screen: the zoomable map, its pins, and the Layers and Time pills

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-500 (`ui/map/MapRoutes.kt` placeholder, `MapRoutes.map` / `mapFocus`, `ExploreDependencies`), ASV-521 (`map/MapState.kt`, `map/MapGeometry.kt`, `map/MapPinBuilder.kt`), ASV-522 (`map/MapPlaces.kt`) |

**Parity row:** `docs/parity/MATRIX.md` → Map + pins (+ "Show on map" on the villager detail …; BACKLOG 5.11)
**iOS reference (at `034ccf35`):**
- `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:192` (Explore hub row "Map"), `:459-466` (`makeMapScreen`: themed, titled "Map", with an optional focus), `:2739-2741` (`pushMap`: a focus pushes a new Map on the current stack).
- `Packages/MapFeature/Sources/MapFeature/MapFeatureViewController.swift:9-11` (gate G4: layers and time are not saved; a new screen opens on None at 9:00 AM), `:31-36` (`focusZoomScale` 3, `map_scroll`, pin text at most 28 pt), `:63-98` (the filter bar above, the map below filling the rest; zoom 1…8; the image aspect-fit), `:100-113` (pins re-placed on every layout and zoom), `:170-208` (pins: one label per pin, its names one per line, the `tile` role, not a control, one TalkBack stop read as the names joined ", ", id `map_pin_<id>`; placed at the zoomed image point, their text not scaled by the zoom), `:191-196` (the image rect from the table's image size), `:210-229` (a focus zooms to 3 and centres its pin, once, on the first layout with a size).
- `Packages/CoreUI/Sources/CoreUI/Components/StardewFilterBar.swift:3-12` (each section one row of pills; a row whose titles do not fit across is one labelled menu button: the Time row's 21 choices).
- Tests ported (`Packages/MapFeature/Tests/MapFeatureTests/MapFeatureTests.swift`): `:8` `testFactoryReturnsController`, `:155` `testMakeWithAFocusOpensZoomedOnThatPin`, `:180` `testVillagerPinsAppearAndStayAnchoredWhileZooming`, `:207` `testLayerAndTimeChoicesRedrawThePins` (its screen half), `:237` `testLayersAndTimeAreNotSaved`; `Packages/AppShell/Tests/AppShellTests/ChecklistHeaderTests.swift:167` `testOtherScreensKeepTheirTitles` (its "Map" half).

## Scope

- **The image.** The map is `res/drawable-nodpi/sv_rotated_map.png` (538 × 818), already exported by sprint 1's `tools/export_ios_sprites.py` from iOS `Assets.xcassets/Rotated Map.imageset` and listed in `app/src/main/assets/sprites/SPRITES.json` as "Rotated Map"; the screen loads it by that iOS name through `SpriteResolver.resolve(context, "Rotated Map")` (`ui/sprites/SpriteResolver.kt:50`), and sizes it by the table's `MapImage` (ASV-520), falling back to the bitmap's size, as iOS does. No new asset.
- `…/ui/map/MapScreen.kt` (new): `MapScreen(state: MapState, imageName: String, focus: MapFocus?)`:
  - Bar `StardewBarTitle("Map")`, no farm line, no Report button (iOS `makeMapScreen` titles it "Map"; the Map is not a `ReportableScreen` and not co-op scoped, so no switcher).
  - Above the map, the filter rows: Layers as one row of `StardewPill`s ("None", "Villagers", "Forage", "Both"); Time as one `StardewMenuButton` labelled "Time" over its 21 choices (the outcome of iOS's fit rule: 21 hours never fit across). Both call ASV-521's `Section` choices.
  - Below, the map filling the rest: the aspect-fit image (`MapGeometry.aspectFitRect`, the rect rounded to whole pixels), zoom 1…8 by pinch and double-tap, pan clamped to the content, tagged `map_scroll`.
  - Pins: for each `state.pinModels()`, a label at `MapGeometry.pinPoint(…, zoomed(imageRect, zoom))` minus the pan, centred, its names one per line in `StardewTextRole.Tile`, the font scale capped at 28 sp (iOS `maximumPinTextSize`), on the Stardew button fill; not clickable; `contentDescription` = names joined ", "; tag `map_pin_<id>`. The text does not scale with the zoom.
  - A focus: on the first layout with a size, zoom 3 and the pan from `MapGeometry.offset(centering = the focus pin's zoomed point, …)`, rounded to whole pixels; applied once (a later recomposition or rotation does not re-centre).
  - **Exact goldens on Linux.** At rest the map is drawn from a bitmap prescaled by `StardewArtScaler.prescaled(image, w, h)` (`ui/design/StardewArtScaler.kt:102`, ASV-452's integer nearest-neighbour scaler) to the rounded fitted size × the zoom, with `FilterQuality.None`, at whole-pixel offsets, so no Skia filtering differs between Mac and Linux. While a gesture runs the last bitmap is drawn through a `graphicsLayer` scale with `FilterQuality.None` and the prescale is redone when the gesture settles (debounced); goldens are taken only at rest, at zoom 1 and at the focus zoom 3.
  - State: the `MapState` is held with `remember` in the destination (one visit), so layers and time are never saved and a new visit opens on None at 9:00 AM (iOS G4); no `ListDisplayOptionsStore` key.
- `…/ui/map/MapRoutes.kt` (ASV-500's file, edit): `map(tab)` and `mapFocus(tab, pinId, layer)` on **every** tab draw `MapScreen` in place of the placeholder: `MapPlaces(deps.guideData, deps.farmStore, ChecklistPlayer(LocalShellEnvironment.current.coop))` (ASV-500's `ExploreDependencies` has no coop: the destination reads the shell environment), `inputs()` loaded once per entry and per farm id (A13); the focus from the route's `pin` and `layer` arguments (`MapLayer.fromRaw`); with no farm or no inputs, the shared empty state ("No farm yet") as the other farm screens.
- `test/…/ui/map/MapScreenTest.kt`, `test/…/ui/map/MapScreenshotTest.kt` (new), with ASV-521's `MapFixture`.

## Out of scope

- "Show on map" on the villager and item pages (ASV-524). The split-shell map (S9). Tapping a pin (iOS pins are labels).

**Files:** new `…/ui/map/MapScreen.kt`; edit `…/ui/map/MapRoutes.kt` (ASV-500); tests new `test/…/ui/map/MapScreenTest.kt`, `test/…/ui/map/MapScreenshotTest.kt`; goldens `map_root_light.png`, `map_root_dark.png`, `map_layers_both_light.png`, `map_focus_forage_light.png`. About 520 lines (main about 260, tests about 260).

## Acceptance criteria

- [ ] `MapScreenTest.theMapHubRowOpensTheMap` (iOS `testFactoryReturnsController` and the "Map" half of `testOtherScreensKeepTheirTitles`): from the Explore hub the "Map" row lands on `tab/Explore/map`, the bar reads "Map" with no farm line, and `map_scroll` is displayed.
- [ ] `MapScreenTest.aFocusOpensZoomedOnThatPin` (iOS `testMakeWithAFocusOpensZoomedOnThatPin`): `mapFocus(Explore, "forage:beach:coral", "forage")` opens at zoom 3 (the screen's test hook), the visible image rect contains the image point (0.2, 0.9) and not (0.8, 0.1), the layers are `{FORAGE}`; `map(Explore)` opens at zoom 1.
- [ ] `MapScreenTest.villagerPinsAppearAndStayAnchoredWhileZooming` (iOS `testVillagerPinsAppearAndStayAnchoredWhileZooming`): no `map_pin_*` on opening; after "Villagers", one pin `map_pin_location:pierres-general-store` with content description "Pierre", not clickable; its centre is the image point (0.5, 0.25) within 0.5 px, and the same image point after zooming to 2.5.
- [ ] `MapScreenTest.layerAndTimeChoicesRedrawThePins` (the screen half of iOS `testLayerAndTimeChoicesRedrawThePins`): tapping "Forage" draws two pins; "Both" adds the Pierre pin; choosing "1:00 PM" in the Time menu draws `map_pin_location:trailer`; "None" draws none.
- [ ] `MapScreenTest.layersAndTimeAreNotSaved` (iOS `testLayersAndTimeAreNotSaved`): after Both at 3:00 PM, leaving and opening the Map again shows "None" selected and 9:00 AM; no preferences file gains a key (the `list_display_options` and `PREFS` key sets are unchanged).
- [ ] `MapScreenTest.theMapOpensOnEveryTab`: `MapRoutes.map(ShellTab.Today)` draws the same screen on the Today tab.
- [ ] `MapScreenTest.theViewedPlayerIsReadOnOpen`: on a co-op farm viewing a farmhand, the villager pins follow that farmhand's hearts (a hearts-gated fixture variant), as ASV-522's rule.
- [ ] Goldens committed, exact on Linux (LANES rule 4): `map_root_light.png` and `map_root_dark.png` (zoom 1, None), `map_layers_both_light.png` (zoom 1, Both at 9:00 AM over the bundled tables on a summer farm), `map_focus_forage_light.png` (the Grape focus at zoom 3).
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Ports about 330 iOS lines: `AppShellCoordinator.swift:192, 459-466, 2739-2741`, `MapFeatureViewController.swift:1-115, 170-230`, `StardewFilterBar.swift:3-12`, `MapFeatureTests.swift:8-14, 155-171, 180-205, 207-251` (screen halves), `ChecklistHeaderTests.swift:167-184` (Map half). | Budget (about 500). |
| The image comes from sprint 1's export (`sv_rotated_map.png`), resolved by its iOS name. | D6: every iOS sprite already ships, listed in `SPRITES.json` by iOS name; a second copy would drift. |
| Prescale with `StardewArtScaler` to whole-pixel sizes at rest; goldens only at rest, at whole zooms. | LANES rule 4 (goldens exact on Mac and Linux): Skia's scaling of a 538 × 818 bitmap at a non-integer ratio may differ by platform; integer nearest-neighbour indices computed in Kotlin do not. |
| Time is a menu button, Layers a pill row. | iOS's `StardewFilterBar` turns a row that does not fit into a labelled menu; 21 hour titles never fit a phone width, 4 layer words do. |
| `ChecklistPlayer` from `LocalShellEnvironment.current.coop`. | ASV-500's contract: `ExploreDependencies` has no coop; a destination that needs it reads the shell environment. |
| No route edits beyond `MapRoutes.kt`. | ASV-500's contract: no feature ticket edits `StardewShell.kt`, `ShellHubs.kt` or `ExploreNavGraph.kt`. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
