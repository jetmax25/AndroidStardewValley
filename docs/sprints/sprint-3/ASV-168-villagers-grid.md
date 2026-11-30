# ASV-168: Build the Villagers grid

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-164, ASV-166, ASV-167, ASV-177 |

**Parity row:** `docs/parity/MATRIX.md` → Villagers grid + detail
**iOS reference (at `034ccf35`):** `Packages/VillagersFeature/Sources/VillagersFeature/VillagersListViewController.swift`;  tests `VillagersDisplayOptionsTests.swift`, `VillagersFeatureTests.swift`

## Scope

- `…/ui/villagers/VillagersGridScreen.kt`: the List pattern header ("Search villagers", Sort & filter), Romance as the one inline pill row and Sort in the sheet (list id `villagers`, extra `romance`; Romance "All" is the default; iOS `VillagersListViewController.swift` `pillSections = [romanceSectionTitle]`), framed tiles of `Villager_<Name>` art (portrait with gifts, iOS `VillagerQuickInfo` set) with the name as caption, three per row; the no-matches row clears the search, then sets Romance back to All.
- Tap a tile → `villager/{name}` (detail is ASV-169; until then the route's placeholder).
- `VillagersNavGraph.kt`: the `villagers` route renders this screen.
- Goldens light/dark, Compose UI tests.

## Out of scope

- The detail (ASV-169). Tablet two-pane (`openDetailBeside`, Sprint 9).

## Acceptance criteria

- [x] `VillagersGridScreenTest`: 34 tiles; Romanceable shows 12; the Romance choice survives recreating the screen (store); search "abi" shows Abigail only; a search with no match shows the no-matches row and tapping it clears the search.
- [x] Goldens: `villagers_grid_{light,dark}`, `villagers_grid_romanceable_light`.
- [x] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Tiles draw the `Villager_<Name>` art as iOS's list does (the UIKit `StardewTileView` `.villager` case with no gifts, SVG-170): the composite at its own aspect (300 × 152), filling the tile's width, name above, **no tile frame around it**; drawn by a private `VillagerQuickInfoTile` in `VillagersGridScreen.kt`. The column rule (`rememberStardewTileColumns`, `StardewTileColumns.rows`, villager form, text inset 0) and the row metrics are ASV-166's. | ASV-166's `StardewTile` villager form draws iOS's SwiftUI tile (frame, square portrait ≤ 72 dp) on the premise that "the exported sprites are portraits, not legacy composites". `Villager_<Name>` is the legacy composite (its own frame and two gifts): drawn there it would be framed twice at 72 × 37 dp, which iOS SVG-170 rejected. `StardewTileGrid.kt` is not claimed by this ticket, so the composite case lives in the screen (follow-up below). |
| The art's aspect is the constant `QUICK_INFO_ASPECT` = 300/152, checked by a test against every villager's drawable. | Lays the tile out before the art decodes, so the grid never jumps; every exported `Villager_*` imageset at `034ccf35` is 300 × 152. |
| Columns are counted over the tiles shown (after Romance and the search). | iOS counts over `tileSections` (`StardewTileTableViewController.swift:131-135`); changed in review round 1. |
| Goldens and the screen test run at `w410dp-…-xhdpi`. | Every composite is drawn 252 × 128 px from its full 300 × 152 decode: 252/300 = 21/25, 128/152 = 16/19, both odd denominators, so no nearest-neighbour ties on Linux CI. 360, 411 and 420 dp give fractional tiles; 386, 434, 458 dp also work. `everyTilesArt_isDrawnAtATieFreeSize` asserts it per tile. |
| The bar title is "Villagers" with the farm's display name under it (`farmDisplayName` of `FarmStore.currentFarm()`, "Unnamed Farm" with none; no farm line before the store's first emission); the screen draws `stardewBackground()` and its own `StardewBarTitle`, as Today does. | iOS `installBarTitle` (`AppShellCoordinator.swift:2280-2281`, `2762-2779`); GUIDELINES: "A list's bar: the screen name, with the farm display name underneath" (D3). Corrected in review round 1. |
| One hairline between a tile's name and its art; a taller row's slack goes above the art. | iOS `StardewTiles.swift:531` (`frameView.top = nameLabel.bottom + hairline`); review round 1. |
| Romance "All" pill saves `"all"`; the no-matches way out removes the extra. | iOS: the pill writes `filter.rawValue`; `takeTheWayOut` sets `extras["romance"] = nil`. Both read back as All. |
| The search is `rememberSaveable` and never saved to the store. | iOS keeps the search on the controller only. |
| `StardewShell.kt`'s KDoc ("Navigation keeps only the first destination of a route") is wrong but left alone; `VillagersNavGraph.kt`'s `villagerDestinations` KDoc now states that Navigation 2.10.2 keeps the **last** registration of a duplicate route. | `ui/shell/**` belongs to Sprint 2; the shell's line is a follow-up. |

## Follow-ups

- Add the "composite, no gifts" villager case (UIKit `StardewTileView` `.villager` with empty gifts) to `StardewTileForm` / `StardewTile` in `ui/design/StardewTileGrid.kt`, then move this screen to `stardewTileItems`; ASV-166's premise that the exported sprites are portraits does not hold for `Villager_<Name>`.
- `ui/shell/StardewShell.kt:205` (`sharedTabDestinations` KDoc) says Navigation keeps the first destination of a duplicate route; in Navigation 2.10.2 the last registration wins. Sprint 2 owns `ui/shell/**`.
- `docs/design-system/ANDROID.md` has no ASV-168 line in its screenshot-test list (file not claimed by this ticket).

## Close-out

- `ui/villagers/VillagersGridScreen.kt`: `VillagersGridScreen(deps, onOpenVillager)` (loads `Villagers.json`), `VillagersGrid(rows, store, onOpenVillager)`, `VillagersGridMetric`, `VillagersGridStrings`. List `villagers` via `ListDisplayOptionsMenu.saved` (no Completed section; Romance extra section, "All" default); `StardewListScreen` header ("Search villagers", Romance pill row, "Sort & filter" opening `StardewFilterSheet` with Sort); `ListEmptyState.NoMatches` row whose tap clears the search, then sets Romance back to All.
- `ui/villagers/VillagersNavGraph.kt`: the Villagers hub row renders the grid; a tile calls `navigator.openVillager(Villagers, name)` (detail still Coming soon until ASV-169). KDoc on duplicate routes corrected.
- `VillagersGridScreenTest` (9 tests): 34 tiles in-game order (Kent first) with Romance "All" selected; Romanceable shows 12, saves `romance=romanceable`, survives recreating the screen; a pre-saved entry shows as its pill; "abi" → Abigail only; "zzzz" → no-matches row, its tap clears the search (34 tiles back); with an empty field and no spouses its tap removes the Romance extra; Sort A–Z in the sheet → Abigail first, badge "1", no Romance in the sheet; a tile is one button and a tap opens that villager; every villager has its `Villager_<Name>` drawable.
- `VillagersGridScreenshotTest` (5 tests): goldens `app/src/test/screenshots/villagers_grid_light.png`, `villagers_grid_dark.png`, `villagers_grid_romanceable_light.png` (exact, no threshold); every composite is 300 × 152; every tile's art is drawn 252 × 128 (tie-free).
- `VillagersNavGraphTest`: new test hub → grid (bar heading "Villagers, Unnamed Farm") → tap Kent → `tab/Villagers/villager/{name}` Coming soon "Villagers, Kent" → back to the grid; the other four hub rows still Coming soon.
- Validate command: Gradle `BUILD SUCCESSFUL`; the four Python checks ok.
